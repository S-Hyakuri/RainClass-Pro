package com.rainclass.pro.core.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.rainclass.pro.core.model.SlideItem
import com.rainclass.pro.core.model.SlideVisualKind

/**
 * Renders crisp 1280x720 zero-margin widescreen bitmaps for offline demo slides or text-only
 * fallback slides (where [SlideItem.imageUrl] is null), so offline PDF export produces genuine
 * multi-page zero-margin PDFs indistinguishable from native slide decks.
 */
object OfflineSlideBitmapRenderer {

    const val WIDTH_PX = 1280
    const val HEIGHT_PX = 720

    fun render(
        slide: SlideItem,
        deckTitle: String,
        courseName: String,
        totalPages: Int,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH_PX, HEIGHT_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val accent = slide.accentHex.toInt()
        val accentSoft = Color.argb(32, Color.red(accent), Color.green(accent), Color.blue(accent))
        val accentMid = Color.argb(72, Color.red(accent), Color.green(accent), Color.blue(accent))

        // Clean academic canvas background (zero white border, edge-to-edge content)
        canvas.drawColor(Color.parseColor("#F8FAFD"))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Top accent header band
        paint.color = accentSoft
        canvas.drawRect(0f, 0f, WIDTH_PX.toFloat(), 112f, paint)

        // Left vertical accent pill
        paint.color = accent
        canvas.drawRoundRect(RectF(48f, 30f, 58f, 82f), 5f, 5f, paint)

        // Header title
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        drawWrappedText(
            canvas = canvas,
            text = slide.title.ifBlank { deckTitle },
            paint = titlePaint,
            x = 76f,
            y = 32f,
            maxWidth = 930,
            maxLines = 1,
        )

        // Top-right page pill
        val pageBadgeText = "P${slide.pageIndex} / ${totalPages.coerceAtLeast(slide.pageIndex)}"
        paint.color = accent
        canvas.drawRoundRect(RectF(1070f, 32f, 1232f, 80f), 24f, 24f, paint)
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(pageBadgeText, 1151f, 64f, badgeTextPaint)

        // Subtle divider line
        paint.color = Color.argb(30, 15, 23, 42)
        canvas.drawRect(0f, 112f, WIDTH_PX.toFloat(), 114f, paint)

        // Left column: subtitle & bullet points
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitleHeight = drawWrappedText(
            canvas = canvas,
            text = slide.subtitle.ifBlank { courseName },
            paint = subtitlePaint,
            x = 56f,
            y = 152f,
            maxWidth = 620,
            maxLines = 3,
        )

        val bulletPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 24f
        }
        var curY = 178f + subtitleHeight
        val bullets = slide.bulletPoints.ifEmpty {
            listOf(
                "课程：$courseName",
                "课件：$deckTitle",
                "RainClass Pro 原生零白边横屏 PDF 导出",
            )
        }
        bullets.take(5).forEach { pt ->
            paint.color = accent
            canvas.drawCircle(68f, curY + 15f, 6f, paint)
            val usedH = drawWrappedText(
                canvas = canvas,
                text = pt,
                paint = bulletPaint,
                x = 90f,
                y = curY,
                maxWidth = 580,
                maxLines = 3,
            )
            curY += usedH + 22f
        }

        if (slide.hasProblem) {
            paint.color = Color.parseColor("#FEF3C7")
            canvas.drawRoundRect(RectF(56f, 560f, 290f, 612f), 26f, 26f, paint)
            val quizPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B45309")
                textSize = 22f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("随堂测验题目页", 96f, 594f, quizPaint)
        }

        // Right column: schematic visual panel
        val panelRect = RectF(716f, 152f, 1228f, 618f)
        paint.color = Color.WHITE
        canvas.drawRoundRect(panelRect, 24f, 24f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.5f
        paint.color = Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent))
        canvas.drawRoundRect(panelRect, 24f, 24f, paint)
        paint.style = Paint.Style.FILL

        drawSchematicDiagram(canvas, panelRect, slide.visualKind, accent, accentSoft, accentMid)

        // Bottom metadata bar
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 18f
        }
        canvas.drawText("$courseName · $deckTitle", 56f, 682f, footerPaint)
        val rightFooter = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("RainClass Pro Native PDF", 1228f, 682f, rightFooter)

        return bitmap
    }

    private fun drawSchematicDiagram(
        canvas: Canvas,
        panel: RectF,
        kind: SlideVisualKind,
        accent: Int,
        accentSoft: Int,
        accentMid: Int,
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val left = panel.left + 38f
        val top = panel.top + 48f
        val w = panel.width() - 76f
        val h = panel.height() - 96f

        when (kind) {
            SlideVisualKind.SUMMARY_BARS -> {
                val heights = floatArrayOf(0.42f, 0.70f, 0.92f, 0.56f)
                val barW = w * 0.16f
                val gap = w * 0.08f
                heights.forEachIndexed { i, frac ->
                    val bx = left + i * (barW + gap) + 18f
                    val bh = h * frac
                    p.color = if (i == 2) accent else accentMid
                    canvas.drawRoundRect(RectF(bx, top + h - bh, bx + barW, top + h), 12f, 12f, p)
                }
            }
            SlideVisualKind.COMPLEXITY_TABLE -> {
                p.color = accentSoft
                canvas.drawRoundRect(RectF(left, top, left + w, top + h * 0.28f), 14f, 14f, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 3f
                p.color = accentMid
                canvas.drawRoundRect(RectF(left, top, left + w, top + h), 14f, 14f, p)
                canvas.drawLine(left, top + h * 0.34f, left + w, top + h * 0.34f, p)
                canvas.drawLine(left, top + h * 0.67f, left + w, top + h * 0.67f, p)
                canvas.drawLine(left + w * 0.44f, top, left + w * 0.44f, top + h, p)
                p.style = Paint.Style.FILL
                p.color = accent
                canvas.drawRoundRect(RectF(left + w * 0.50f, top + h * 0.46f, left + w * 0.90f, top + h * 0.57f), 8f, 8f, p)
            }
            SlideVisualKind.GRAPH_QUIZ, SlideVisualKind.NEGATIVE_CYCLE -> {
                val pts = listOf(
                    left + w * 0.14f to top + h * 0.50f,
                    left + w * 0.50f to top + h * 0.20f,
                    left + w * 0.50f to top + h * 0.80f,
                    left + w * 0.86f to top + h * 0.50f,
                )
                p.color = accent
                p.strokeWidth = 6f
                canvas.drawLine(pts[0].first, pts[0].second, pts[1].first, pts[1].second, p)
                canvas.drawLine(pts[1].first, pts[1].second, pts[3].first, pts[3].second, p)
                p.color = accentMid
                canvas.drawLine(pts[0].first, pts[0].second, pts[2].first, pts[2].second, p)
                canvas.drawLine(pts[2].first, pts[2].second, pts[3].first, pts[3].second, p)
                pts.forEachIndexed { i, (cx, cy) ->
                    p.style = Paint.Style.FILL
                    p.color = if (i == 0) accent else Color.WHITE
                    canvas.drawCircle(cx, cy, 26f, p)
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = 5f
                    p.color = accent
                    canvas.drawCircle(cx, cy, 26f, p)
                }
            }
            else -> {
                val boxW = w * 0.26f
                val boxH = h * 0.46f
                val cy = top + (h - boxH) / 2f
                val xs = floatArrayOf(left, left + w * 0.37f, left + w * 0.74f)
                xs.forEachIndexed { idx, x ->
                    p.style = Paint.Style.FILL
                    p.color = if (idx == 1) accentMid else accentSoft
                    canvas.drawRoundRect(RectF(x, cy, x + boxW, cy + boxH), 16f, 16f, p)
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = 4f
                    p.color = accent
                    canvas.drawRoundRect(RectF(x, cy, x + boxW, cy + boxH), 16f, 16f, p)
                    if (idx < 2) {
                        canvas.drawLine(x + boxW + 6f, cy + boxH / 2f, xs[idx + 1] - 6f, cy + boxH / 2f, p)
                    }
                }
            }
        }
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        maxWidth: Int,
        maxLines: Int,
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth.coerceAtLeast(40))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(maxLines)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }
}
