package com.example.domain.omr

import android.graphics.Bitmap
import android.graphics.Color
import com.example.domain.model.OmrQuestionDetection
import com.example.domain.model.OmrScanResult
import kotlin.math.max
import kotlin.math.min

/**
 * Optical Mark Recognition (OMR) processor for A/B/C/D paper answer sheets.
 * Supports corner fiducial alignment and relative contrast bubble scoring,
 * flagging blank or double-marked questions as uncertain for teacher verification.
 */
object OmrProcessor {

    private val OPTIONS = listOf("A", "B", "C", "D")

    fun processBitmap(bitmap: Bitmap, questionCount: Int): OmrScanResult {
        val safeQuestions = questionCount.coerceIn(1, 50)
        val scaledWidth = 640
        val scaledHeight = ((bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1)) * scaledWidth)
            .toInt().coerceIn(480, 1200)
        val working = Bitmap.createScaledBitmap(bitmap, scaledWidth, scaledHeight, true)

        val pixels = IntArray(scaledWidth * scaledHeight)
        working.getPixels(pixels, 0, scaledWidth, 0, 0, scaledWidth, scaledHeight)

        // Convert to grayscale luminance [0..255]
        val gray = FloatArray(pixels.size) { idx ->
            val c = pixels[idx]
            0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)
        }

        return processLuminance(gray, scaledWidth, scaledHeight, safeQuestions)
    }

    internal fun processLuminance(
        gray: FloatArray,
        scaledWidth: Int,
        scaledHeight: Int,
        questionCount: Int
    ): OmrScanResult {
        val safeQuestions = questionCount.coerceIn(1, 50)
        // Detect bounding box via dark corner fiducial markers (top-left, top-right, bottom-left, bottom-right)
        val bounds = detectSheetBounds(gray, scaledWidth, scaledHeight)

        // Grid layout matching our PDF OMR generator:
        // Two columns if > 25 questions, single column if <= 25 questions
        val twoColumns = safeQuestions > 25
        val rowsPerColumn = if (twoColumns) (safeQuestions + 1) / 2 else safeQuestions

        val detections = mutableListOf<OmrQuestionDetection>()

        for (qIdx in 0 until safeQuestions) {
            val col = if (twoColumns && qIdx >= rowsPerColumn) 1 else 0
            val row = if (twoColumns && qIdx >= rowsPerColumn) qIdx - rowsPerColumn else qIdx

            val colStartX = if (!twoColumns) {
                bounds.left + bounds.width * 0.24f
            } else if (col == 0) {
                bounds.left + bounds.width * 0.13f
            } else {
                bounds.left + bounds.width * 0.58f
            }
            val colSpanX = if (!twoColumns) bounds.width * 0.56f else bounds.width * 0.32f

            val gridTopY = bounds.top + bounds.height * 0.22f
            val gridHeight = bounds.height * 0.70f
            val rowStep = gridHeight / max(rowsPerColumn, 1)
            val centerY = (gridTopY + (row + 0.5f) * rowStep).toInt()
            val radius = max(5, (min(colSpanX / 12f, rowStep * 0.34f)).toInt())

            // Measure local white background reference just left of the option bubbles
            val bgX = (colStartX - radius * 2).toInt().coerceIn(2, scaledWidth - 3)
            val bgLuma = sampleRegionMean(gray, scaledWidth, scaledHeight, bgX, centerY, radius)
                .coerceAtLeast(80f)

            val scores = mutableMapOf<String, Float>()
            OPTIONS.forEachIndexed { optIdx, label ->
                val bx = (colStartX + (optIdx + 0.5f) * (colSpanX / 4f)).toInt()
                val bubbleLuma = sampleRegionMean(gray, scaledWidth, scaledHeight, bx, centerY, radius)
                // Normalized darkness score: 0.0 = blank paper, ~0.4..0.85 = shaded bubble
                val darkness = ((bgLuma - bubbleLuma) / bgLuma).coerceIn(0f, 1f)
                scores[label] = darkness
            }

            val sorted = scores.entries.sortedByDescending { it.value }
            val top1 = sorted[0]
            val top2 = sorted[1]

            val fillThreshold = 0.18f
            val ambiguityMargin = 0.07f

            val (detected, uncertain, reason) = when {
                top1.value < fillThreshold -> Triple(
                    null,
                    true,
                    "Belgi aniqlanmadi (bo'sh yoki xira)"
                )
                top2.value >= fillThreshold && (top1.value - top2.value) < ambiguityMargin -> Triple(
                    top1.key,
                    true,
                    "Ikki variant belgilangan yoki noaniq (${top1.key}/${top2.key})"
                )
                else -> Triple(
                    top1.key,
                    false,
                    "Aniq belgilangan (${(top1.value * 100).toInt()}%)"
                )
            }

            detections += OmrQuestionDetection(
                questionIndex = qIdx + 1,
                detectedOption = detected,
                optionConfidences = scores,
                uncertain = uncertain,
                reasonUz = reason
            )
        }

        val uncertainCount = detections.count { it.uncertain }
        val summary = if (uncertainCount == 0) {
            "Barcha $safeQuestions ta savol muvaffaqiyatli aniqlandi."
        } else {
            "$safeQuestions ta savoldan $uncertainCount tasida noaniq belgi topildi. Tasdiqlang."
        }

        return OmrScanResult(
            detections = detections,
            uncertainCount = uncertainCount,
            previewSummaryUz = summary
        )
    }

    private data class SheetBounds(
        val left: Float,
        val top: Float,
        val width: Float,
        val height: Float
    )

    private fun detectSheetBounds(gray: FloatArray, w: Int, h: Int): SheetBounds {
        // Search 4 corner quadrants for darkest fiducial square centroid
        val qW = (w * 0.25f).toInt()
        val qH = (h * 0.22f).toInt()
        val tl = findDarkestCentroid(gray, w, h, 0, 0, qW, qH)
        val tr = findDarkestCentroid(gray, w, h, w - qW, 0, w, qH)
        val bl = findDarkestCentroid(gray, w, h, 0, h - qH, qW, h)
        val br = findDarkestCentroid(gray, w, h, w - qW, h - qH, w, h)

        val left = min(tl.first, bl.first).coerceIn(0f, w * 0.25f)
        val right = max(tr.first, br.first).coerceIn(w * 0.75f, w.toFloat())
        val top = min(tl.second, tr.second).coerceIn(0f, h * 0.22f)
        val bottom = max(bl.second, br.second).coerceIn(h * 0.78f, h.toFloat())

        val width = (right - left).coerceAtLeast(w * 0.6f)
        val height = (bottom - top).coerceAtLeast(h * 0.6f)
        return SheetBounds(left, top, width, height)
    }

    private fun findDarkestCentroid(
        gray: FloatArray,
        w: Int,
        h: Int,
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int
    ): Pair<Float, Float> {
        var sumX = 0L
        var sumY = 0L
        var count = 0
        val step = 2
        for (y in y0.coerceIn(0, h - 1) until y1.coerceIn(0, h) step step) {
            for (x in x0.coerceIn(0, w - 1) until x1.coerceIn(0, w) step step) {
                if (gray[y * w + x] < 90f) {
                    sumX += x
                    sumY += y
                    count++
                }
            }
        }
        return if (count >= 12) {
            (sumX.toFloat() / count) to (sumY.toFloat() / count)
        } else {
            ((x0 + x1) / 2f) to ((y0 + y1) / 2f)
        }
    }

    private fun sampleRegionMean(
        gray: FloatArray,
        w: Int,
        h: Int,
        cx: Int,
        cy: Int,
        r: Int
    ): Float {
        var sum = 0f
        var count = 0
        val rSq = r * r
        val minY = (cy - r).coerceIn(0, h - 1)
        val maxY = (cy + r).coerceIn(0, h - 1)
        val minX = (cx - r).coerceIn(0, w - 1)
        val maxX = (cx + r).coerceIn(0, w - 1)

        for (y in minY..maxY) {
            val dy = y - cy
            for (x in minX..maxX) {
                val dx = x - cx
                if (dx * dx + dy * dy <= rSq) {
                    sum += gray[y * w + x]
                    count++
                }
            }
        }
        return if (count > 0) sum / count else 255f
    }
}
