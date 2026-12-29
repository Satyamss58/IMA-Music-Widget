package app.myspoti

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private val SplashBgColor = Color(0xFF121212)
private const val LOGICAL_SIZE = 240f

private data class RawPt(val x: Float, val y: Float)
private data class PolyPt(val x: Float, val y: Float, val tx: Float, val ty: Float, val dist: Float)
private class Polyline(val pts: List<PolyPt>, val total: Float)
private data class TipGlint(val x: Float, val y: Float, val power: Float)
private class TrackSpec(
    val poly: Polyline,
    val start: Float,
    val dur: Float,
    val width: Float,
    val sparkRate: Float
)

private class Spark(
    var x: Float,
    var y: Float,
    var px: Float,
    var py: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val size: Float,
    val hueShift: Float
)

private fun sampleCubic(p0: RawPt, p1: RawPt, p2: RawPt, p3: RawPt, steps: Int): List<RawPt> =
    List(steps + 1) { i ->
        val t = i.toFloat() / steps
        val mt = 1f - t
        val x = mt * mt * mt * p0.x + 3f * mt * mt * t * p1.x + 3f * mt * t * t * p2.x + t * t * t * p3.x
        val y = mt * mt * mt * p0.y + 3f * mt * mt * t * p1.y + 3f * mt * t * t * p2.y + t * t * t * p3.y
        RawPt(x, y)
    }

private fun sampleLine(p0: RawPt, p1: RawPt, steps: Int): List<RawPt> =
    List(steps + 1) { i ->
        val t = i.toFloat() / steps
        RawPt(p0.x + (p1.x - p0.x) * t, p0.y + (p1.y - p0.y) * t)
    }

private fun sampleArc(cx: Float, cy: Float, r: Float, startDeg: Float, endDeg: Float, steps: Int): List<RawPt> {
    val s = startDeg * (PI / 180.0)
    val e = endDeg * (PI / 180.0)
    return List(steps + 1) { i ->
        val a = s + (e - s) * (i.toDouble() / steps)
        RawPt(cx + (cos(a) * r).toFloat(), cy + (sin(a) * r).toFloat())
    }
}

private fun buildPolyline(groups: List<List<RawPt>>): Polyline {
    val pts = ArrayList<RawPt>()
    for (grp in groups) {
        for (i in grp.indices) {
            if (pts.isNotEmpty() && i == 0) continue
            pts.add(grp[i])
        }
    }
    var dist = 0f
    val out = ArrayList<PolyPt>(pts.size)
    for (i in pts.indices) {
        if (i > 0) dist += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
        val prev = pts[max(0, i - 1)]
        val next = pts[min(pts.lastIndex, i + 1)]
        val dx = next.x - prev.x
        val dy = next.y - prev.y
        val len = hypot(dx, dy).let { if (it < 1e-4f) 1f else it }
        out.add(PolyPt(pts[i].x, pts[i].y, dx / len, dy / len, dist))
    }
    return Polyline(out, dist)
}
private fun buildImaTracks(): List<TrackSpec> {
    val outerArc = buildPolyline(listOf(sampleArc(120f, 134f, 92f, 192f, 350f, 120)))
    val innerArc = buildPolyline(listOf(sampleArc(120f, 134f, 73f, 194f, 326f, 100)))
    val mainWave = buildPolyline(
        listOf(
            sampleCubic(RawPt(28f, 138f), RawPt(44f, 138f), RawPt(42f, 178f), RawPt(54f, 178f), 40),
            sampleCubic(RawPt(54f, 178f), RawPt(66f, 178f), RawPt(65f, 114f), RawPt(77f, 114f), 45),
            sampleCubic(RawPt(77f, 114f), RawPt(89f, 114f), RawPt(88f, 178f), RawPt(100f, 178f), 45),
            sampleCubic(RawPt(100f, 178f), RawPt(112f, 178f), RawPt(110f, 90f), RawPt(124f, 90f), 55),
            sampleCubic(RawPt(124f, 90f), RawPt(137f, 90f), RawPt(134f, 178f), RawPt(146f, 178f), 55),
            sampleCubic(RawPt(146f, 178f), RawPt(156f, 178f), RawPt(159f, 144f), RawPt(166f, 114f), 35),
            sampleCubic(RawPt(166f, 114f), RawPt(168f, 107f), RawPt(171f, 107f), RawPt(176f, 111f), 18),
            sampleLine(RawPt(176f, 111f), RawPt(202f, 133f), 24),
            sampleCubic(RawPt(202f, 133f), RawPt(208f, 137f), RawPt(208f, 141f), RawPt(201f, 144f), 18),
            sampleLine(RawPt(201f, 144f), RawPt(174f, 158f), 26)
        )
    )
    return listOf(
        TrackSpec(outerArc, start = 0.00f, dur = 0.64f, width = 6.4f, sparkRate = 0.75f),
        TrackSpec(innerArc, start = 0.24f, dur = 0.56f, width = 6.2f, sparkRate = 0.65f),
        TrackSpec(mainWave, start = 0.44f, dur = 1.20f, width = 14.2f, sparkRate = 1.30f)
    )
}

private fun getPointAt(poly: Polyline, d: Float): PolyPt {
    val target = d.coerceIn(0f, poly.total)
    var lo = 0
    var hi = poly.pts.lastIndex
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (poly.pts[mid].dist < target) lo = mid + 1 else hi = mid
    }
    return poly.pts[lo]
}

private fun fillSubPath(path: Path, poly: Polyline, fromDist: Float, toDist: Float): Boolean {
    val a = max(0f, fromDist)
    val b = min(poly.total, toDist)
    if (b <= a + 0.01f) return false
    path.reset()
    var started = false
    for (p in poly.pts) {
        if (p.dist < a) continue
        if (!started) {
            path.moveTo(p.x, p.y)
            started = true
        } else {
            path.lineTo(p.x, p.y)
        }
        if (p.dist >= b) break
    }
    return started
}

private fun easeInOutCubic(raw: Float): Float {
    val t = raw.coerceIn(0f, 1f)
    return if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
}

private fun easeOutQuart(raw: Float): Float {
    val t = raw.coerceIn(0f, 1f)
    return 1f - (1f - t).pow(4)
}

private fun spawnSparks(
    sparks: MutableList<Spark>,
    x: Float,
    y: Float,
    tx: Float,
    ty: Float,
    count: Int,
    scalePx: Float
) {
    val baseAngle = atan2(-ty.toDouble(), -tx.toDouble())
    repeat(count) {
        val angle = baseAngle + (Random.nextDouble() - 0.5) * 1.35
        val speed = (65f + Random.nextFloat() * 190f) * scalePx
        val life = 0.22f + Random.nextFloat() * 0.42f
        sparks.add(
            Spark(
                x = x,
                y = y,
                px = x,
                py = y,
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed).toFloat() - 18f * scalePx,
                life = life,
                maxLife = life,
                size = (0.75f + Random.nextFloat() * 1.15f) * max(0.8f, scalePx * 0.9f),
                hueShift = Random.nextFloat()
            )
        )
    }
}
@Composable
fun ImaSplashOverlay(
    isAppReady: Boolean = true,
    onFinished: () -> Unit
) {
    val tracks = remember { buildImaTracks() }
    val sparks = remember { ArrayList<Spark>(96) }
    val scratchPath = remember { Path() }
    val activeTips = remember { ArrayList<TipGlint>(4) }

    var elapsed by remember { mutableStateOf(0f) }
    var lastDt by remember { mutableStateOf(0.016f) }
    var overlayAlpha by remember { mutableStateOf(1f) }
    var fadeStartSec by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(Unit) {
        var startNs = 0L
        var prevNs = 0L
        while (true) {
            val done = withFrameNanos { nowNs ->
                if (startNs == 0L) {
                    startNs = nowNs
                    prevNs = nowNs
                }
                lastDt = ((nowNs - prevNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                prevNs = nowNs
                elapsed = (nowNs - startNs) / 1_000_000_000f

                if (elapsed >= 2.22f && isAppReady && fadeStartSec == null) {
                    fadeStartSec = elapsed
                }
                val fs = fadeStartSec
                if (fs != null) {
                    val ft = ((elapsed - fs) / 0.32f).coerceIn(0f, 1f)
                    overlayAlpha = 1f - easeOutQuart(ft)
                    ft >= 1f
                } else {
                    false
                }
            }
            if (done) {
                onFinished()
                break
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha }
            .background(SplashBgColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dt = lastDt
            val widthDp = size.width / density
            val logoSizeDp = min(widthDp * 0.35f, 156f)
            val logoSizePx = logoSizeDp * density
            val unitScale = logoSizePx / LOGICAL_SIZE
            val originX = (size.width - logoSizePx) * 0.5f
            val originY = (size.height - logoSizePx) * 0.5f
            val sparkScalePx = max(0.75f, (logoSizeDp / LOGICAL_SIZE) * 1.45f) * density
            val tipScalePx = max(0.85f, (logoSizeDp / LOGICAL_SIZE) * 1.55f) * density

            val brandBrush = Brush.linearGradient(
                0.00f to Color(0xFF9733FF),
                0.38f to Color(0xFFE3328A),
                0.72f to Color(0xFFFF5E4A),
                1.00f to Color(0xFFFFA01C),
                start = Offset(24f, 155f),
                end = Offset(214f, 95f)
            )

            activeTips.clear()

            withTransform({
                translate(originX, originY)
                scale(unitScale, unitScale, pivot = Offset.Zero)
            }) {
                for (tr in tracks) {
                    val rawT = (elapsed - tr.start) / tr.dur
                    if (rawT <= 0f) continue

                    val prog = if (rawT >= 1f) 1f else easeInOutCubic(rawT)
                    val curDist = tr.poly.total * prog

                    if (fillSubPath(scratchPath, tr.poly, 0f, curDist)) {
                        drawPath(
                            path = scratchPath,
                            brush = brandBrush,
                            style = Stroke(width = tr.width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    val coolTime = elapsed - (tr.start + tr.dur)
                    if (rawT < 1f || coolTime < 0.24f) {
                        val coolFade = if (rawT < 1f) 1f else 1f - easeOutQuart(coolTime / 0.24f)
                        val tailStart = max(0f, curDist - tr.poly.total * 0.14f)
                        val head = getPointAt(tr.poly, curDist)
                        val tailPt = getPointAt(tr.poly, tailStart)

                        if (hypot(head.x - tailPt.x, head.y - tailPt.y) > 0.5f &&
                            fillSubPath(scratchPath, tr.poly, tailStart, curDist)
                        ) {
                            val hotBrush = Brush.linearGradient(
                                0.00f to Color(0xFFFFBE78).copy(alpha = 0f),
                                0.65f to Color(0xFFFFD29B).copy(alpha = 0.45f * coolFade),
                                1.00f to Color.White.copy(alpha = 0.92f * coolFade),
                                start = Offset(tailPt.x, tailPt.y),
                                end = Offset(head.x, head.y)
                            )
                            drawPath(
                                path = scratchPath,
                                brush = hotBrush,
                                style = Stroke(width = tr.width * 0.62f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                blendMode = BlendMode.Plus
                            )
                        }

                        val sx = originX + head.x * unitScale
                        val sy = originY + head.y * unitScale
                        val power = if (rawT < 1f) min(1f, rawT * 8f) else coolFade
                        activeTips.add(TipGlint(sx, sy, power))

                        if (rawT < 1f && rawT > 0.02f) {
                            val baseCount = tr.sparkRate.toInt()
                            val extra = if (Random.nextFloat() < (tr.sparkRate - baseCount)) 1 else 0
                            val count = baseCount + extra
                            if (count > 0) {
                                spawnSparks(sparks, sx, sy, head.tx, head.ty, count, sparkScalePx)
                            }
                        }
                    }
                }

                val sheenT = (elapsed - 1.70f) / 0.55f
                if (sheenT > 0f && sheenT < 1f) {
                    val sx = -40f + sheenT * 320f
                    val sheenBrush = Brush.linearGradient(
                        0.0f to Color.Transparent,
                        0.5f to Color.White.copy(alpha = 0.20f),
                        1.0f to Color.Transparent,
                        start = Offset(sx - 36f, 40f),
                        end = Offset(sx + 36f, 195f)
                    )
                    for (tr in tracks) {
                        if (fillSubPath(scratchPath, tr.poly, 0f, tr.poly.total)) {
                            drawPath(
                                path = scratchPath,
                                brush = sheenBrush,
                                style = Stroke(width = tr.width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                blendMode = BlendMode.Plus
                            )
                        }
                    }
                }
            }

            // Update and draw physics micro-sparks
            val gravity = 340f * sparkScalePx
            val dragX = 0.28.pow(dt.toDouble()).toFloat()
            val dragY = 0.45.pow(dt.toDouble()).toFloat()
            for (i in sparks.lastIndex downTo 0) {
                val s = sparks[i]
                s.px = s.x
                s.py = s.y
                s.vx *= dragX
                s.vy = s.vy * dragY + gravity * dt
                s.x += s.vx * dt
                s.y += s.vy * dt
                s.life -= dt
                if (s.life <= 0f) {
                    sparks.removeAt(i)
                    continue
                }
                val ratio = (s.life / s.maxLife).coerceIn(0f, 1f)
                val baseColor = when {
                    ratio > 0.72f -> Color(0xFFFFF8E8)
                    ratio > 0.42f -> Color(0xFFFFAE48)
                    s.hueShift > 0.45f -> Color(0xFFF54B80)
                    else -> Color(0xFFA548FF)
                }
                val alpha = ratio.pow(1.35f) * 0.92f
                drawLine(
                    color = baseColor.copy(alpha = alpha),
                    start = Offset(s.x - (s.x - s.px) * 2.1f, s.y - (s.y - s.py) * 2.1f),
                    end = Offset(s.x, s.y),
                    strokeWidth = s.size * (0.45f + 0.55f * ratio),
                    cap = StrokeCap.Round,
                    blendMode = BlendMode.Plus
                )
            }

            // Draw pinpoint optical laser tip glints
            for (tip in activeTips) {
                if (tip.power <= 0.01f) continue
                val r = 16f * tipScalePx * tip.power
                if (r > 0.5f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.00f to Color.White.copy(alpha = 0.95f * tip.power),
                            0.28f to Color(0xFFFFC382).copy(alpha = 0.55f * tip.power),
                            0.65f to Color(0xFFFF557D).copy(alpha = 0.16f * tip.power),
                            1.00f to Color.Transparent,
                            center = Offset(tip.x, tip.y),
                            radius = r
                        ),
                        radius = r,
                        center = Offset(tip.x, tip.y),
                        blendMode = BlendMode.Plus
                    )
                }
                val sw = 34f * tipScalePx * tip.power
                val sh = max(1.2f * density, 1.8f * tipScalePx)
                if (sw > 0.5f) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.00f to Color.Transparent,
                            0.42f to Color(0xFFFFD7AF).copy(alpha = 0.32f * tip.power),
                            0.50f to Color.White.copy(alpha = 0.88f * tip.power),
                            0.58f to Color(0xFFFFD7AF).copy(alpha = 0.32f * tip.power),
                            1.00f to Color.Transparent,
                            startX = tip.x - sw,
                            endX = tip.x + sw
                        ),
                        topLeft = Offset(tip.x - sw, tip.y - sh * 0.5f),
                        size = Size(sw * 2f, sh),
                        blendMode = BlendMode.Plus
                    )
                }
                drawCircle(
                    color = Color.White.copy(alpha = tip.power),
                    radius = max(1.6f * density, 2.5f * tipScalePx * tip.power),
                    center = Offset(tip.x, tip.y),
                    blendMode = BlendMode.Plus
                )
            }
        }
    }
}

private var imaSplashShownThisProcess = false

internal fun shouldPlayImaColdStartSplash(): Boolean = !imaSplashShownThisProcess

@Composable
internal fun ImaColdStartSplash(enabled: Boolean) {
    if (!enabled) return
    var show by remember {
        val shouldPlay = !imaSplashShownThisProcess
        imaSplashShownThisProcess = true
        mutableStateOf(shouldPlay)
    }
    if (show) {
        ImaSplashOverlay(onFinished = { show = false })
    }
}
