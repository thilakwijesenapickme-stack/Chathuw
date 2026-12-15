package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.ActionStep
import com.example.model.ActionStepType
import com.example.model.ConditionNode
import com.example.model.ConditionType
import com.example.model.EngineSettings
import com.example.model.EvaluationVerdict
import com.example.model.ExecutionLogEntry
import com.example.model.LogicOperator
import com.example.model.MatchingRule
import com.example.model.NormalizedRegion
import com.example.model.SampleImagePreset
import com.example.model.TextMatchMode
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "matching_rules")
data class MatchingRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String,
    val isActive: Boolean,
    val conditionsJson: String,
    val actionsJson: String,
    val updatedAt: Long
)

@Entity(tableName = "execution_logs")
data class ExecutionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ruleId: Long,
    val ruleName: String,
    val timestamp: Long,
    val verdict: String,
    val compositeConfidence: Float,
    val expressionSummary: String,
    val reason: String,
    val conditionBreakdownJson: String,
    val safetyBreakdownJson: String,
    val executedActionsSummary: String
)

@Entity(tableName = "engine_settings")
data class EngineSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val minConfidenceThreshold: Float = 85f,
    val cooldownSeconds: Int = 15,
    val duplicateWindowSeconds: Int = 60,
    val defaultCurrency: String = "LKR",
    val hapticOnMatch: Boolean = true,
    val explicitAuthRequired: Boolean = true,
    val themePreference: String = ThemePreference.DARK.name
)

@Dao
interface ChatuwDao {
    @Query("SELECT * FROM matching_rules ORDER BY updatedAt DESC")
    fun observeRules(): Flow<List<MatchingRuleEntity>>

    @Query("SELECT COUNT(*) FROM matching_rules")
    suspend fun getRuleCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: MatchingRuleEntity): Long

    @Query("DELETE FROM matching_rules WHERE id = :ruleId")
    suspend fun deleteRuleById(ruleId: Long)

    @Query("SELECT * FROM execution_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeLogs(): Flow<List<ExecutionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ExecutionLogEntity): Long

    @Query("DELETE FROM execution_logs")
    suspend fun clearLogs()

    @Query("SELECT * FROM engine_settings WHERE id = 1")
    fun observeSettings(): Flow<EngineSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: EngineSettingsEntity)
}

@Database(
    entities = [MatchingRuleEntity::class, ExecutionLogEntity::class, EngineSettingsEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ChatuwDatabase : RoomDatabase() {
    abstract fun chatuwDao(): ChatuwDao

    companion object {
        @Volatile
        private var INSTANCE: ChatuwDatabase? = null

        fun getInstance(context: Context): ChatuwDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChatuwDatabase::class.java,
                    "chatuw_engine.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class ChatuwRepository(private val dao: ChatuwDao) {

    val rules: Flow<List<MatchingRule>> = dao.observeRules().map { list ->
        list.map { it.toDomain() }
    }

    val logs: Flow<List<ExecutionLogEntry>> = dao.observeLogs().map { list ->
        list.map { it.toDomain() }
    }

    val settings: Flow<EngineSettings> = dao.observeSettings().map { entity ->
        entity?.toDomain() ?: EngineSettings()
    }

    suspend fun ensureDefaultSeeded() {
        if (dao.getRuleCount() == 0) {
            saveRule(createDefaultAirportRule())
            saveRule(createDefaultCityFlashRule())
            saveSettings(EngineSettings())
        }
    }

    suspend fun saveRule(rule: MatchingRule): Long {
        return dao.upsertRule(rule.toEntity())
    }

    suspend fun deleteRule(ruleId: Long) {
        dao.deleteRuleById(ruleId)
    }

    suspend fun appendLog(entry: ExecutionLogEntry): Long {
        return dao.insertLog(entry.toEntity())
    }

    suspend fun clearAllLogs() {
        dao.clearLogs()
    }

    suspend fun saveSettings(settings: EngineSettings) {
        // Explicit user authorization is strictly enforced by policy
        dao.upsertSettings(settings.copy(explicitAuthRequired = true).toEntity())
    }

    fun createDefaultAirportRule(): MatchingRule {
        return MatchingRule(
            name = "Priority Express Filter",
            description = "Matches airport/express dispatches within LKR 1,200–4,500, reference map card, screen zone, and active shift hours.",
            isActive = true,
            conditions = listOf(
                ConditionNode(
                    type = ConditionType.EXACT_TEXT,
                    label = "Target Dispatch Keyword",
                    enabled = true,
                    required = true,
                    joinOperator = LogicOperator.AND,
                    targetText = "Airport Express",
                    caseSensitive = false,
                    textMatchMode = TextMatchMode.EXACT_PHRASE
                ),
                ConditionNode(
                    type = ConditionType.PRICE_RANGE,
                    label = "Target Fare Range",
                    enabled = true,
                    required = true,
                    joinOperator = LogicOperator.AND,
                    minPrice = 1200.0,
                    maxPrice = 4500.0,
                    currencySymbol = "LKR"
                ),
                ConditionNode(
                    type = ConditionType.IMAGE_SIMILARITY,
                    label = "Dispatch Card Visual Match",
                    enabled = true,
                    required = true,
                    joinOperator = LogicOperator.AND,
                    referencePreset = SampleImagePreset.DISPATCH_ROUTE,
                    similarityThreshold = 80f,
                    cropImageToRegion = true
                ),
                ConditionNode(
                    type = ConditionType.SCREEN_REGION,
                    label = "Active Card Screen Region",
                    enabled = true,
                    required = true,
                    joinOperator = LogicOperator.AND,
                    targetRegion = NormalizedRegion(0.10f, 0.20f, 0.90f, 0.64f),
                    minRegionOverlapPercent = 55f
                ),
                ConditionNode(
                    type = ConditionType.SCHEDULED_TIME,
                    label = "Active Shift Window",
                    enabled = true,
                    required = true,
                    joinOperator = LogicOperator.AND,
                    startHour = 6,
                    startMinute = 0,
                    endHour = 23,
                    endMinute = 59,
                    activeDays = setOf(1, 2, 3, 4, 5, 6, 7)
                )
            ),
            actions = listOf(
                ActionStep(
                    type = ActionStepType.HAPTIC_ALERT,
                    label = "Alert & Request User Authorization",
                    durationMs = 250
                ),
                ActionStep(
                    type = ActionStepType.WAIT_DELAY,
                    label = "Stabilize Target Viewport",
                    durationMs = 300
                ),
                ActionStep(
                    type = ActionStepType.CUSTOM_SWIPE,
                    label = "Custom Preview Swipe (L → R)",
                    startX = 0.18f,
                    startY = 0.80f,
                    endX = 0.84f,
                    endY = 0.80f,
                    durationMs = 420
                ),
                ActionStep(
                    type = ActionStepType.CUSTOM_TAP,
                    label = "Inspect Job Details Tap",
                    startX = 0.50f,
                    startY = 0.45f,
                    endX = 0.50f,
                    endY = 0.45f,
                    durationMs = 120
                )
            )
        )
    }

    private fun createDefaultCityFlashRule(): MatchingRule {
        return MatchingRule(
            name = "Peak City OR-Boost Rule",
            description = "Demonstrates mixed AND/OR logic: matches Priority Pickup OR high-value fare above LKR 3,000 during peak hours.",
            isActive = false,
            conditions = listOf(
                ConditionNode(
                    type = ConditionType.EXACT_TEXT,
                    label = "Priority Keyword",
                    enabled = true,
                    required = false,
                    joinOperator = LogicOperator.AND,
                    targetText = "Priority Pickup",
                    caseSensitive = false,
                    textMatchMode = TextMatchMode.EXACT_PHRASE
                ),
                ConditionNode(
                    type = ConditionType.PRICE_RANGE,
                    label = "High-Value Surge Fare",
                    enabled = true,
                    required = false,
                    joinOperator = LogicOperator.OR,
                    minPrice = 3000.0,
                    maxPrice = 9500.0,
                    currencySymbol = "LKR"
                ),
                ConditionNode(
                    type = ConditionType.SCHEDULED_TIME,
                    label = "Peak Rush Window",
                    enabled = true,
                    required = true,
                    joinOperator = LogicOperator.AND,
                    startHour = 7,
                    startMinute = 0,
                    endHour = 22,
                    endMinute = 0,
                    activeDays = setOf(1, 2, 3, 4, 5, 6, 7)
                )
            ),
            actions = listOf(
                ActionStep(
                    type = ActionStepType.HAPTIC_ALERT,
                    label = "Notify & Show Action Preview",
                    durationMs = 200
                ),
                ActionStep(
                    type = ActionStepType.CUSTOM_SWIPE,
                    label = "Upward Card Reveal Swipe",
                    startX = 0.50f,
                    startY = 0.76f,
                    endX = 0.50f,
                    endY = 0.36f,
                    durationMs = 360
                )
            )
        )
    }
}

private fun MatchingRuleEntity.toDomain() = MatchingRule(
    id = id,
    name = name,
    description = description,
    isActive = isActive,
    conditions = ChatuwJsonCodec.decodeConditions(conditionsJson),
    actions = ChatuwJsonCodec.decodeActions(actionsJson),
    updatedAt = updatedAt
)

private fun MatchingRule.toEntity() = MatchingRuleEntity(
    id = id,
    name = name,
    description = description,
    isActive = isActive,
    conditionsJson = ChatuwJsonCodec.encodeConditions(conditions),
    actionsJson = ChatuwJsonCodec.encodeActions(actions),
    updatedAt = System.currentTimeMillis()
)

private fun ExecutionLogEntity.toDomain() = ExecutionLogEntry(
    id = id,
    ruleId = ruleId,
    ruleName = ruleName,
    timestamp = timestamp,
    verdict = runCatching { EvaluationVerdict.valueOf(verdict) }.getOrDefault(EvaluationVerdict.CONDITION_FAILED),
    compositeConfidence = compositeConfidence,
    expressionSummary = expressionSummary,
    reason = reason,
    conditionBreakdown = ChatuwJsonCodec.decodeConditionResults(conditionBreakdownJson),
    safetyBreakdown = ChatuwJsonCodec.decodeSafetyResults(safetyBreakdownJson),
    executedActionsSummary = executedActionsSummary
)

private fun ExecutionLogEntry.toEntity() = ExecutionLogEntity(
    id = id,
    ruleId = ruleId,
    ruleName = ruleName,
    timestamp = timestamp,
    verdict = verdict.name,
    compositeConfidence = compositeConfidence,
    expressionSummary = expressionSummary,
    reason = reason,
    conditionBreakdownJson = ChatuwJsonCodec.encodeConditionResults(conditionBreakdown),
    safetyBreakdownJson = ChatuwJsonCodec.encodeSafetyResults(safetyBreakdown),
    executedActionsSummary = executedActionsSummary
)

private fun EngineSettingsEntity.toDomain() = EngineSettings(
    id = id,
    minConfidenceThreshold = minConfidenceThreshold,
    cooldownSeconds = cooldownSeconds,
    duplicateWindowSeconds = duplicateWindowSeconds,
    defaultCurrency = defaultCurrency,
    hapticOnMatch = hapticOnMatch,
    explicitAuthRequired = true,
    themePreference = runCatching { ThemePreference.valueOf(themePreference) }.getOrDefault(ThemePreference.DARK)
)

private fun EngineSettings.toEntity() = EngineSettingsEntity(
    id = id,
    minConfidenceThreshold = minConfidenceThreshold,
    cooldownSeconds = cooldownSeconds,
    duplicateWindowSeconds = duplicateWindowSeconds,
    defaultCurrency = defaultCurrency,
    hapticOnMatch = hapticOnMatch,
    explicitAuthRequired = true,
    themePreference = themePreference.name
)
