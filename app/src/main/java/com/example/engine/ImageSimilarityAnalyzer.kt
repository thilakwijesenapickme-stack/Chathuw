package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.example.R
import com.example.model.NormalizedRegion
import com.example.model.SampleImagePreset
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ImageComparisonResult(
    val similarityPercent: Float,
    val dHashScore: Float,
    val histogramScore: Float,
    val structureScore: Float,
    val candidateFingerprint: String,
    val detail: String
)

interface ImageComparator {
    fun compare(
        referenceUri: String?,
        referencePreset: SampleImagePreset,
        candidateUri: String?,
        candidatePreset: SampleImagePreset,
        cropRegion: NormalizedRegion?
    ): ImageComparisonResult
}

class AndroidImageSimilarityAnalyzer(private val context: Context) : ImageComparator {

    override fun compare(
        referenceUri: String?,
        referencePreset: SampleImagePreset,
        candidateUri: String?,
        candidatePreset: SampleImagePreset,
        cropRegion: NormalizedRegion?
    ): ImageComparisonResult {
        val refBitmap = loadBitmap(referenceUri, referencePreset)
        val candBitmap = loadBitmap(candidateUri, candidatePreset)

        if (refBitmap == null || candBitmap == null) {
            return ImageComparisonResult(
                similarityPercent = 0f,
                dHashScore = 0f,
                histogramScore = 0f,
                structureScore = 0f,
                candidateFingerprint = "unreadable",
                detail = "Unable to decode reference or candidate image"
            )
        }

        val refCropped = if (cropRegion != null) cropNormalized(refBitmap, cropRegion) else refBitmap
        val candCropped = if (cropRegion != null) cropNormalized(candBitmap, cropRegion) else candBitmap

        val refHash = computeDHash(refCropped)
        val candHash = computeDHash(candCropped)
        val hamming = java.lang.Long.bitCount(refHash xor candHash)
        val dHashSimilarity = ((64 - hamming) / 64f) * 100f

        val histSimilarity = computeColorHistogramSimilarity(refCropped, candCropped) * 100f
        val structSimilarity = computeStructuralSimilarity(refCropped, candCropped) * 100f

        val composite = (dHashSimilarity * 0.40f + histSimilarity * 0.35f + structSimilarity * 0.25f)
            .coerceIn(0f, 100f)

        if (refCropped !== refBitmap) refCropped.recycle()
        if (candCropped !== candBitmap) candCropped.recycle()
        refBitmap.recycle()
        candBitmap.recycle()

        val regionNote = if (cropRegion != null) " [Region-cropped]" else ""
        return ImageComparisonResult(
            similarityPercent = composite,
            dHashScore = dHashSimilarity,
            histogramScore = histSimilarity,
            structureScore = structSimilarity,
            candidateFingerprint = java.lang.Long.toHexString(candHash),
            detail = String.format(
                "Match %.1f%% (dHash %.0f%%, Color %.0f%%, Struct %.0f%%)%s",
                composite, dHashSimilarity, histSimilarity, structSimilarity, regionNote
            )
        )
    }

    private fun loadBitmap(uriString: String?, preset: SampleImagePreset): Bitmap? {
        if (!uriString.isNullOrBlank()) {
            val fromUri = runCatching {
                val uri = Uri.parse(uriString)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 256, 256)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }.getOrNull()
            if (fromUri != null) return fromUri
        }

        val resId = when (preset) {
            SampleImagePreset.DISPATCH_ROUTE -> R.drawable.img_sample_dispatch_card_1797299221526
            SampleImagePreset.RECEIPT_ALT -> R.drawable.img_sample_dispatch_alt_1797299238586
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = 2
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeResource(context.resources, resId, opts)
    }

    private fun cropNormalized(src: Bitmap, region: NormalizedRegion): Bitmap {
        val clamped = region.clamped()
        val x = (clamped.left * src.width).toInt().coerceIn(0, max(0, src.width - 2))
        val y = (clamped.top * src.height).toInt().coerceIn(0, max(0, src.height - 2))
        val w = (clamped.width * src.width).toInt().coerceIn(2, src.width - x)
        val h = (clamped.height * src.height).toInt().coerceIn(2, src.height - y)
        return Bitmap.createBitmap(src, x, y, w, h)
    }

    private fun computeDHash(src: Bitmap): Long {
        val scaled = Bitmap.createScaledBitmap(src, 9, 8, true)
        var hash = 0L
        var bit = 0
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val leftLuma = luminance(scaled.getPixel(x, y))
                val rightLuma = luminance(scaled.getPixel(x + 1, y))
                if (leftLuma > rightLuma) {
                    hash = hash or (1L shl bit)
                }
                bit++
            }
        }
        scaled.recycle()
        return hash
    }

    private fun computeColorHistogramSimilarity(a: Bitmap, b: Bitmap): Float {
        val histA = extractRgbHistogram(a)
        val histB = extractRgbHistogram(b)
        var intersection = 0f
        for (i in histA.indices) {
            intersection += min(histA[i], histB[i])
        }
        return (intersection / 3f).coerceIn(0f, 1f)
    }

    private fun extractRgbHistogram(src: Bitmap): FloatArray {
        val scaled = Bitmap.createScaledBitmap(src, 32, 32, true)
        val bins = 16
        val hist = FloatArray(bins * 3)
        val total = (32 * 32).toFloat()
        for (y in 0 until 32) {
            for (x in 0 until 32) {
                val px = scaled.getPixel(x, y)
                val rBin = (Color.red(px) * bins / 256).coerceIn(0, bins - 1)
                val gBin = (Color.green(px) * bins / 256).coerceIn(0, bins - 1)
                val bBin = (Color.blue(px) * bins / 256).coerceIn(0, bins - 1)
                hist[rBin] += 1f / total
                hist[bins + gBin] += 1f / total
                hist[bins * 2 + bBin] += 1f / total
            }
        }
        scaled.recycle()
        return hist
    }

    private fun computeStructuralSimilarity(a: Bitmap, b: Bitmap): Float {
        val sa = Bitmap.createScaledBitmap(a, 16, 16, true)
        val sb = Bitmap.createScaledBitmap(b, 16, 16, true)
        val n = 256
        val la = FloatArray(n)
        val lb = FloatArray(n)
        var sumA = 0f
        var sumB = 0f
        var idx = 0
        for (y in 0 until 16) {
            for (x in 0 until 16) {
                val va = luminance(sa.getPixel(x, y))
                val vb = luminance(sb.getPixel(x, y))
                la[idx] = va
                lb[idx] = vb
                sumA += va
                sumB += vb
                idx++
            }
        }
        sa.recycle()
        sb.recycle()

        val meanA = sumA / n
        val meanB = sumB / n
        var num = 0f
        var denA = 0f
        var denB = 0f
        var diffSum = 0f
        for (i in 0 until n) {
            val da = la[i] - meanA
            val db = lb[i] - meanB
            num += da * db
            denA += da * da
            denB += db * db
            diffSum += abs(la[i] - lb[i])
        }
        val madSim = (1f - (diffSum / (n * 255f))).coerceIn(0f, 1f)
        val denom = sqrt(denA * denB)
        if (denom < 1e-4f) return madSim
        val ncc = ((num / denom) + 1f) / 2f
        return ((ncc * 0.6f) + (madSim * 0.4f)).coerceIn(0f, 1f)
    }

    private fun luminance(pixel: Int): Float {
        return 0.299f * Color.red(pixel) + 0.587f * Color.green(pixel) + 0.114f * Color.blue(pixel)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return max(1, inSampleSize)
    }
}
