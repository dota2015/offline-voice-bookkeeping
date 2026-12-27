package com.yimi.ledger.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Top decorative backdrop for HomeScreen tailored to each of the 3 visual themes:
 * - WARM: layered pastel hills, ceramic vase with branches, leaves, and blooming daisies
 * - PROFESSIONAL: deep navy banner with subtle geometric accent arcs
 * - LIGHTWEIGHT: crisp white-to-mint top band with clean bottom hairline
 */
@Composable
fun HomeHeaderBackdrop(
    style: AppThemeStyle,
    modifier: Modifier = Modifier,
) {
    when (style) {
        AppThemeStyle.WARM -> WarmHillsAndFlowersBackdrop(modifier.fillMaxWidth().height(152.dp))
        AppThemeStyle.PROFESSIONAL -> ProfessionalNavyBackdrop(modifier.fillMaxWidth().height(126.dp))
        AppThemeStyle.LIGHTWEIGHT -> LightweightCleanBackdrop(modifier.fillMaxWidth().height(114.dp))
    }
}

@Composable
private fun WarmHillsAndFlowersBackdrop(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height

        // 1. Soft warm sky wash
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFEFE0), Color(0xFFFFF5EB), Color(0xFFFFF8F0)),
                startY = 0f,
                endY = h,
            ),
            size = size,
        )

        // 2. Soft warm sun glow behind the hills
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x66FFD9B3), Color(0x00FFD9B3)),
                center = Offset(w * 0.62f, h * 0.32f),
                radius = w * 0.28f,
            ),
            radius = w * 0.28f,
            center = Offset(w * 0.62f, h * 0.32f),
        )

        // 3. Distant layered hill (peach)
        val backHill = Path().apply {
            moveTo(0f, h * 0.72f)
            cubicTo(w * 0.22f, h * 0.38f, w * 0.44f, h * 0.56f, w * 0.66f, h * 0.44f)
            cubicTo(w * 0.82f, h * 0.36f, w * 0.92f, h * 0.48f, w, h * 0.54f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(backHill, color = Color(0x88F9D4B8))

        // 4. Midground hill (warm apricot)
        val midHill = Path().apply {
            moveTo(0f, h * 0.84f)
            cubicTo(w * 0.18f, h * 0.62f, w * 0.38f, h * 0.78f, w * 0.58f, h * 0.68f)
            cubicTo(w * 0.76f, h * 0.58f, w * 0.90f, h * 0.66f, w, h * 0.74f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(midHill, color = Color(0x99F6C3A0))

        // 5. Foreground gentle cream wave fading into page Bg
        val frontHill = Path().apply {
            moveTo(0f, h * 0.92f)
            cubicTo(w * 0.30f, h * 0.78f, w * 0.70f, h * 0.84f, w, h * 0.88f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(frontHill, color = Color(0xFFFFF8F0))

        // 6. Ceramic vase with flower branches on center-right (matching C mockup)
        val vaseCx = w * 0.68f
        val vaseBottom = h * 0.80f
        val vaseH = 26.dp.toPx()
        val vaseW = 20.dp.toPx()

        // Stems rising out of vase
        val stemColor = Color(0xFF7B9B42)
        val mainStemTop = Offset(vaseCx - 2.dp.toPx(), vaseBottom - vaseH - 22.dp.toPx())
        val leftStemTop = Offset(vaseCx - 16.dp.toPx(), vaseBottom - vaseH - 13.dp.toPx())
        val rightStemTop = Offset(vaseCx + 15.dp.toPx(), vaseBottom - vaseH - 16.dp.toPx())

        drawLine(stemColor, Offset(vaseCx, vaseBottom - vaseH * 0.75f), mainStemTop, 2.2.dp.toPx(), StrokeCap.Round)
        drawLine(stemColor, Offset(vaseCx - 2.dp.toPx(), vaseBottom - vaseH * 0.75f), leftStemTop, 1.8.dp.toPx(), StrokeCap.Round)
        drawLine(stemColor, Offset(vaseCx + 2.dp.toPx(), vaseBottom - vaseH * 0.75f), rightStemTop, 1.8.dp.toPx(), StrokeCap.Round)

        // Leaves along stems
        drawLeaf(Offset(vaseCx - 9.dp.toPx(), vaseBottom - vaseH - 5.dp.toPx()), 7.dp.toPx(), 3.6.dp.toPx(), -38f, Color(0xFF8CAE4B))
        drawLeaf(Offset(vaseCx + 9.dp.toPx(), vaseBottom - vaseH - 6.dp.toPx()), 7.dp.toPx(), 3.6.dp.toPx(), 36f, Color(0xFF7B9B42))

        // Ceramic vase body
        val vaseBody = Path().apply {
            moveTo(vaseCx - vaseW * 0.30f, vaseBottom - vaseH)
            lineTo(vaseCx + vaseW * 0.30f, vaseBottom - vaseH)
            cubicTo(
                vaseCx + vaseW * 0.30f, vaseBottom - vaseH * 0.62f,
                vaseCx + vaseW * 0.66f, vaseBottom - vaseH * 0.42f,
                vaseCx + vaseW * 0.44f, vaseBottom,
            )
            lineTo(vaseCx - vaseW * 0.44f, vaseBottom)
            cubicTo(
                vaseCx - vaseW * 0.66f, vaseBottom - vaseH * 0.42f,
                vaseCx - vaseW * 0.30f, vaseBottom - vaseH * 0.62f,
                vaseCx - vaseW * 0.30f, vaseBottom - vaseH,
            )
            close()
        }
        drawPath(
            vaseBody,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFE7A97C), Color(0xFFD28258)),
                start = Offset(vaseCx - vaseW * 0.5f, vaseBottom - vaseH),
                end = Offset(vaseCx + vaseW * 0.5f, vaseBottom),
            ),
        )
        // Vase rim & highlight
        drawRoundRect(
            color = Color(0xFFC5744B),
            topLeft = Offset(vaseCx - vaseW * 0.36f, vaseBottom - vaseH - 2.dp.toPx()),
            size = Size(vaseW * 0.72f, 3.5.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
        drawLine(
            color = Color(0x66FFF4E8),
            start = Offset(vaseCx - vaseW * 0.22f, vaseBottom - vaseH * 0.48f),
            end = Offset(vaseCx - vaseW * 0.16f, vaseBottom - vaseH * 0.16f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Blooming daisies at stem tips
        drawDaisy(mainStemTop, 6.2.dp.toPx(), Color(0xFFF6B24C), Color(0xFFE95C47))
        drawDaisy(leftStemTop, 4.8.dp.toPx(), Color(0xFFFFD479), Color(0xFFF06B57))
        drawDaisy(rightStemTop, 5.2.dp.toPx(), Color(0xFFF48A6C), Color(0xFFFFE599))

        // Small scattered meadow flower on left-center slope
        val meadowX = w * 0.53f
        val meadowY = h * 0.64f
        drawLine(stemColor, Offset(meadowX, meadowY + 13.dp.toPx()), Offset(meadowX, meadowY), 1.6.dp.toPx(), StrokeCap.Round)
        drawLeaf(Offset(meadowX - 4.dp.toPx(), meadowY + 7.dp.toPx()), 4.5.dp.toPx(), 2.4.dp.toPx(), -35f, Color(0xFF8CAE4B))
        drawDaisy(Offset(meadowX, meadowY), 4.2.dp.toPx(), Color(0xFFFFD87D), Color(0xFFF06B57))
    }
}

@Composable
private fun ProfessionalNavyBackdrop(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.84f)
            quadraticTo(w * 0.5f, h * 1.02f, 0f, h * 0.84f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF1A2942), Color(0xFF263E66)),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )
        drawCircle(
            color = Color(0x14FFFFFF),
            radius = h * 0.85f,
            center = Offset(w * 0.88f, h * 0.12f),
            style = Stroke(width = 18.dp.toPx()),
        )
        drawCircle(
            color = Color(0x0DFFFFFF),
            radius = h * 0.55f,
            center = Offset(w * 0.14f, h * 0.72f),
        )
    }
}

@Composable
private fun LightweightCleanBackdrop(modifier: Modifier) {
    Canvas(modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFF1F8F5), Color(0xFFF6F8F7)),
                startY = 0f,
                endY = size.height,
            ),
            size = size,
        )
        drawLine(
            color = Color(0xFFE3ECE8),
            start = Offset(0f, size.height - 1f),
            end = Offset(size.width, size.height - 1f),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

/**
 * Decorative artwork inside AssetsScreen's Net Worth card:
 * - WARM: terracotta flower pot with slender stems, layered green leaves, and tiny bud
 * - PROFESSIONAL: subtle translucent business concentric arcs
 * - LIGHTWEIGHT: minimal emerald accent wave
 */
@Composable
fun AssetsHeroDecoration(
    style: AppThemeStyle,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        when (style) {
            AppThemeStyle.WARM -> {
                val cx = w * 0.54f
                val potTopY = h * 0.62f
                val potBottomY = h * 0.95f
                val potTopW = w * 0.44f
                val potBottomW = w * 0.30f

                // Plant stems
                val stem = Color(0xFF5D7F2E)
                drawLine(stem, Offset(cx, potTopY), Offset(cx - w * 0.04f, h * 0.16f), 2.4.dp.toPx(), StrokeCap.Round)
                drawLine(stem, Offset(cx, potTopY - h * 0.08f), Offset(cx - w * 0.24f, h * 0.34f), 2.dp.toPx(), StrokeCap.Round)
                drawLine(stem, Offset(cx, potTopY - h * 0.10f), Offset(cx + w * 0.24f, h * 0.30f), 2.dp.toPx(), StrokeCap.Round)

                // Layered lush leaves
                drawLeaf(Offset(cx - w * 0.26f, h * 0.35f), w * 0.17f, h * 0.09f, -26f, Color(0xFF9AC14F))
                drawLeaf(Offset(cx + w * 0.25f, h * 0.31f), w * 0.18f, h * 0.09f, 24f, Color(0xFF7FA63C))
                drawLeaf(Offset(cx - w * 0.14f, h * 0.20f), w * 0.14f, h * 0.08f, -45f, Color(0xFFAAD060))
                drawLeaf(Offset(cx + w * 0.11f, h * 0.18f), w * 0.15f, h * 0.08f, 38f, Color(0xFF8CB444))
                // Small warm bud at top
                drawCircle(Color(0xFFFFD87D), radius = 4.dp.toPx(), center = Offset(cx - w * 0.04f, h * 0.12f))

                // Terracotta pot body
                val potPath = Path().apply {
                    moveTo(cx - potTopW / 2f, potTopY)
                    lineTo(cx + potTopW / 2f, potTopY)
                    lineTo(cx + potBottomW / 2f, potBottomY)
                    lineTo(cx - potBottomW / 2f, potBottomY)
                    close()
                }
                drawPath(
                    potPath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFFCE9E), Color(0xFFE7A268)),
                        start = Offset(cx - potTopW / 2f, potTopY),
                        end = Offset(cx + potTopW / 2f, potBottomY),
                    ),
                )
                // Pot rim
                drawRoundRect(
                    color = Color(0xFFFFDEC0),
                    topLeft = Offset(cx - potTopW * 0.56f, potTopY - 5.dp.toPx()),
                    size = Size(potTopW * 1.12f, 7.dp.toPx()),
                    cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx()),
                )
            }
            AppThemeStyle.PROFESSIONAL -> {
                drawCircle(
                    color = Color(0x18FFFFFF),
                    radius = w * 0.55f,
                    center = Offset(w * 0.72f, h * 0.72f),
                    style = Stroke(width = 6.dp.toPx()),
                )
                drawCircle(
                    color = Color(0x10FFFFFF),
                    radius = w * 0.34f,
                    center = Offset(w * 0.72f, h * 0.72f),
                )
            }
            AppThemeStyle.LIGHTWEIGHT -> {
                val wave = Path().apply {
                    moveTo(w * 0.08f, h * 0.78f)
                    cubicTo(w * 0.32f, h * 0.40f, w * 0.56f, h * 0.72f, w * 0.92f, h * 0.24f)
                }
                drawPath(
                    wave,
                    color = Color(0x330E8A5F),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
                drawCircle(Color(0x550E8A5F), radius = 4.dp.toPx(), center = Offset(w * 0.92f, h * 0.24f))
            }
        }
    }
}

private fun DrawScope.drawLeaf(
    center: Offset,
    rx: Float,
    ry: Float,
    degrees: Float,
    color: Color,
) {
    rotate(degrees = degrees, pivot = center) {
        drawOval(
            color = color,
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
        )
    }
}

private fun DrawScope.drawDaisy(
    center: Offset,
    radius: Float,
    petalColor: Color,
    coreColor: Color,
) {
    val petalCount = 5
    val petalR = radius * 0.56f
    val orbit = radius * 0.58f
    for (i in 0 until petalCount) {
        val rad = Math.toRadians((i * 360.0 / petalCount) - 90.0)
        val px = center.x + (cos(rad) * orbit).toFloat()
        val py = center.y + (sin(rad) * orbit).toFloat()
        drawCircle(color = petalColor, radius = petalR, center = Offset(px, py))
    }
    drawCircle(color = coreColor, radius = radius * 0.36f, center = center)
}
