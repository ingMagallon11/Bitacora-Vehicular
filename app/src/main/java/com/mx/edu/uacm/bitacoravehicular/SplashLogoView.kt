package com.mx.edu.uacm.bitacoravehicular

import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.LinearInterpolator
import androidx.core.animation.doOnEnd
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class SplashLogoView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private data class Particula(
        val angulo: Float,
        val distancia: Float,
        val radio: Float
    )

    private val particulas = List(30) {
        Particula(
            angulo = Random.nextFloat() * 360f,
            distancia = 95f + Random.nextFloat() * 65f,
            radio = 1.5f + Random.nextFloat() * 2.5f
        )
    }

    // Progreso de las 4 fases (0f a 1f)
    private var ringProgress = 0f
    private var textAlpha = 0f
    private var carDrawProgress = 0f
    private var loadProgress = 0f

    private var onProgressUpdate: ((Int) -> Unit)? = null
    private var onSplashFinished: (() -> Unit)? = null

    init {
        // Garantiza que el brillo neón (BlurMaskFilter) se renderice en cualquier dispositivo
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun iniciarAnimacion(
        onCargaProgreso: (Int) -> Unit,
        onTerminar: () -> Unit
    ) {
        this.onProgressUpdate = onCargaProgreso
        this.onSplashFinished = onTerminar

        // Fase 1: Partículas y dibujo del anillo exterior/interior
        val animAnillo = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 650L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                ringProgress = it.animatedValue as Float
                invalidate()
            }
        }

        // Fase 2: Aparición suave de textos curvos BITÁCORA / VEHICULAR
        val animTextos = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 350L
            duration = 450L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                textAlpha = it.animatedValue as Float
                invalidate()
            }
        }

        // Fase 3: Trazado vectorial progresivo del vehículo y línea de telemetría
        val animAuto = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 600L
            duration = 850L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                carDrawProgress = it.animatedValue as Float
                invalidate()
            }
        }

        // Fase 4: Barra de carga inferior
        val animCarga = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 1100L
            duration = 950L
            interpolator = LinearInterpolator()
            addUpdateListener {
                loadProgress = it.animatedValue as Float
                onProgressUpdate?.invoke((loadProgress * 100).toInt())
                invalidate()
            }
        }

        AnimatorSet().apply {
            playTogether(animAnillo, animTextos, animAuto, animCarga)
            doOnEnd {
                postDelayed({ onSplashFinished?.invoke() }, 200L)
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val size = minOf(width, height).toFloat()
        if (size <= 0f) return

        val scale = size / 300f
        val cx = width / 2f
        val cy = height / 2f

        // 1. Fondo circular oscuro del emblema
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#101214")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, 138f * scale, badgePaint)

        // Pincel verde lima neón con resplandor
        val neonStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A3FF00")
            style = Paint.Style.STROKE
            strokeWidth = 5.2f * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            maskFilter = BlurMaskFilter(5f * scale, BlurMaskFilter.Blur.SOLID)
        }

        // 2. Fase 1: Partículas iniciales
        if (ringProgress < 1f) {
            val pAlpha = ((1f - ringProgress) * 255).toInt().coerceIn(0, 255)
            val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(pAlpha, 163, 255, 0)
                style = Paint.Style.FILL
            }
            particulas.forEach { p ->
                val rad = Math.toRadians(p.angulo.toDouble())
                val dist = p.distancia * ringProgress * scale
                val px = cx + (cos(rad) * dist).toFloat()
                val py = cy + (sin(rad) * dist).toFloat()
                canvas.drawCircle(px, py, p.radio * scale, particlePaint)
            }
        }

        // 3. Fase 1: Anillo interior y arcos laterales
        val innerRect = RectF(
            cx - 92f * scale, cy - 92f * scale,
            cx + 92f * scale, cy + 92f * scale
        )
        canvas.drawArc(innerRect, -90f, 360f * ringProgress, false, neonStroke)

        val outerRect = RectF(
            cx - 118f * scale, cy - 118f * scale,
            cx + 118f * scale, cy + 118f * scale
        )
        canvas.drawArc(outerRect, 138f, 84f * ringProgress, false, neonStroke)
        canvas.drawArc(outerRect, -42f, 84f * ringProgress, false, neonStroke)

        // 4. Fase 2: Textos curvos BITÁCORA y VEHICULAR
        val tAlpha = (textAlpha * 255).toInt().coerceIn(0, 255)
        if (tAlpha > 0) {
            val topTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(tAlpha, 255, 255, 255)
                textSize = 19f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.08f
            }
            val rTop = 101f * scale
            val topArcPath = Path().apply {
                addArc(RectF(cx - rTop, cy - rTop, cx + rTop, cy + rTop), 215f, 110f)
            }
            canvas.drawTextOnPath("BITÁCORA", topArcPath, 0f, 0f, topTextPaint)

            val bottomTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(tAlpha, 255, 255, 255)
                textSize = 17.5f * scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.08f
            }
            val rBot = 113f * scale
            val bottomArcPath = Path().apply {
                addArc(RectF(cx - rBot, cy - rBot, cx + rBot, cy + rBot), 145f, -110f)
            }
            canvas.drawTextOnPath("VEHICULAR", bottomArcPath, 0f, 0f, bottomTextPaint)
        }

        // 5. Fase 3: Trazado del vehículo, rayo eléctrico y telemetría
        if (carDrawProgress > 0f) {
            val offsetX = cx - 150f * scale
            val offsetY = cy - 150f * scale

            val fullCarPath = Path().apply {
                // Línea base (carretera)
                moveTo(offsetX + 76f * scale, offsetY + 187f * scale)
                lineTo(offsetX + 224f * scale, offsetY + 187f * scale)

                // Silueta del auto + rayo trasero
                moveTo(offsetX + 118f * scale, offsetY + 175f * scale)
                lineTo(offsetX + 182f * scale, offsetY + 175f * scale)
                moveTo(offsetX + 206f * scale, offsetY + 175f * scale)
                lineTo(offsetX + 216f * scale, offsetY + 175f * scale)
                quadTo(
                    offsetX + 220f * scale, offsetY + 160f * scale,
                    offsetX + 200f * scale, offsetY + 152f * scale
                )
                lineTo(offsetX + 172f * scale, offsetY + 128f * scale)
                lineTo(offsetX + 125f * scale, offsetY + 128f * scale)

                // Rayo eléctrico
                lineTo(offsetX + 133f * scale, offsetY + 104f * scale)
                lineTo(offsetX + 110f * scale, offsetY + 129f * scale)
                lineTo(offsetX + 121f * scale, offsetY + 129f * scale)
                lineTo(offsetX + 112f * scale, offsetY + 150f * scale)

                // Parte trasera
                lineTo(offsetX + 103f * scale, offsetY + 136f * scale)
                quadTo(
                    offsetX + 84f * scale, offsetY + 145f * scale,
                    offsetX + 85f * scale, offsetY + 172f * scale
                )
                lineTo(offsetX + 94f * scale, offsetY + 175f * scale)

                // Ventana y cabina
                moveTo(offsetX + 148f * scale, offsetY + 133f * scale)
                lineTo(offsetX + 148f * scale, offsetY + 151f * scale)
                lineTo(offsetX + 190f * scale, offsetY + 151f * scale)
                lineTo(offsetX + 169f * scale, offsetY + 133f * scale)
                close()

                // Línea de telemetría interna
                moveTo(offsetX + 122f * scale, offsetY + 171f * scale)
                lineTo(offsetX + 142f * scale, offsetY + 157f * scale)
                lineTo(offsetX + 160f * scale, offsetY + 165f * scale)
                lineTo(offsetX + 184f * scale, offsetY + 148f * scale)
            }

            val partialPath = Path()
            val measure = PathMeasure(fullCarPath, false)
            do {
                val len = measure.length
                measure.getSegment(0f, len * carDrawProgress, partialPath, true)
            } while (measure.nextContour())

            val carStroke = Paint(neonStroke).apply {
                strokeWidth = 4.0f * scale
            }
            canvas.drawPath(partialPath, carStroke)

            // Llantas, cabeza del conductor y nodos de telemetría
            if (carDrawProgress > 0.5f) {
                val detailAlpha = (((carDrawProgress - 0.5f) * 2f) * 255).toInt().coerceIn(0, 255)
                val detailStroke = Paint(carStroke).apply { alpha = detailAlpha }
                val detailFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(detailAlpha, 163, 255, 0)
                    style = Paint.Style.FILL
                }

                // Llantas
                canvas.drawCircle(offsetX + 106f * scale, offsetY + 174f * scale, 11f * scale, detailStroke)
                canvas.drawCircle(offsetX + 194f * scale, offsetY + 174f * scale, 11f * scale, detailStroke)

                // Cabeza del conductor
                canvas.drawCircle(offsetX + 158f * scale, offsetY + 141f * scale, 4.5f * scale, detailFill)

                // Nodos de telemetría
                canvas.drawCircle(offsetX + 142f * scale, offsetY + 157f * scale, 3.2f * scale, detailFill)
                canvas.drawCircle(offsetX + 160f * scale, offsetY + 165f * scale, 3.2f * scale, detailFill)
                canvas.drawCircle(offsetX + 184f * scale, offsetY + 148f * scale, 3.2f * scale, detailFill)
            }
        }
    }
}