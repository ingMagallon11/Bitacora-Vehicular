package com.mx.edu.uacm.bitacoravehicular.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.mx.edu.uacm.bitacoravehicular.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BitacoraPdfHelper {

    private const val PAGE_WIDTH = 595   // Tamaño A4 en puntos
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    suspend fun generarYCompartirPdf(context: Context) {
        val archivoPdf = withContext(Dispatchers.IO) {
            val vehiculo = VehiculoActivoHelper.obtenerOCrearVehiculoActivo(context)
            val servicios = AppDatabase.getDatabase(context)
                .servicioDao()
                .obtenerServiciosPorVehiculo(vehiculo.id)
            crearDocumentoPdf(context, vehiculo, servicios)
        }

        withContext(Dispatchers.Main) {
            compartirArchivoPdf(context, archivoPdf)
        }
    }

    private fun crearDocumentoPdf(
        context: Context,
        vehiculo: VehiculoEntity,
        servicios: List<ServicioEntity>
    ): File {
        val pdfDocument = PdfDocument()
        var numeroPagina = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, numeroPagina).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas

        val paintFondoOscuro = Paint().apply { color = Color.parseColor("#101214") }
        val paintTarjeta = Paint().apply { color = Color.parseColor("#F4F6F8") }
        val paintBorde = Paint().apply {
            color = Color.parseColor("#D5DCE2")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val paintNeon = Paint().apply { color = Color.parseColor("#A3FF12") }
        val paintTituloBlanco = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintSubtituloBlanco = Paint().apply {
            color = Color.parseColor("#C8D0D8")
            textSize = 10.5f
            isAntiAlias = true
        }
        val paintSeccion = Paint().apply {
            color = Color.parseColor("#101214")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintLabel = Paint().apply {
            color = Color.parseColor("#5A6572")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val paintValor = Paint().apply {
            color = Color.parseColor("#181C20")
            textSize = 10f
            isAntiAlias = true
        }
        val paintValorNegrita = Paint().apply {
            color = Color.parseColor("#101214")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        // 1. ENCABEZADO PRINCIPAL
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 126f, paintFondoOscuro)
        canvas.drawRect(0f, 122f, PAGE_WIDTH.toFloat(), 126f, paintNeon)

        val fechaHoy = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        canvas.drawText("BITÁCORA VEHICULAR", MARGIN, 36f, paintTituloBlanco)
        canvas.drawText(
            vehiculo.nombreCompleto().ifBlank { "Vehículo registrado" },
            MARGIN,
            58f,
            Paint(paintTituloBlanco).apply {
                color = Color.parseColor("#A3FF12")
                textSize = 14f
            }
        )
        val placasInfo = "Placas: ${vehiculo.placas.ifBlank { "N/A" }}   •   Generado: $fechaHoy"
        canvas.drawText(placasInfo, MARGIN, 78f, paintSubtituloBlanco)

        val kmMaxServicios = servicios.maxOfOrNull { it.kilometraje } ?: 0
        val kmActual = maxOf(vehiculo.kilometrajeActual, kmMaxServicios)
        canvas.drawText(
            String.format(Locale.US, "Odómetro actual: %,d km", kmActual),
            MARGIN,
            96f,
            paintSubtituloBlanco
        )

        // Foto del vehículo en la esquina superior derecha del encabezado
        obtenerBitmapVehiculo(context, vehiculo.rutaFotoLocal)?.let { bmp ->
            val destinoFoto = RectF(PAGE_WIDTH - MARGIN - 135f, 18f, PAGE_WIDTH - MARGIN, 108f)
            val escalado = escalarCenterCrop(bmp, 135, 90)
            canvas.drawBitmap(escalado, null, destinoFoto, null)
        }

        var y = 148f

        // 2. FICHA TÉCNICA Y SEGURO (DOS COLUMNAS)
        val anchoColumna = (PAGE_WIDTH - (MARGIN * 2) - 12f) / 2f
        val rectFicha = RectF(MARGIN, y, MARGIN + anchoColumna, y + 128f)
        val rectSeguro = RectF(MARGIN + anchoColumna + 12f, y, PAGE_WIDTH - MARGIN, y + 128f)

        canvas.drawRoundRect(rectFicha, 8f, 8f, paintTarjeta)
        canvas.drawRoundRect(rectFicha, 8f, 8f, paintBorde)
        canvas.drawRoundRect(rectSeguro, 8f, 8f, paintTarjeta)
        canvas.drawRoundRect(rectSeguro, 8f, 8f, paintBorde)

        // Columna izquierda: Ficha técnica
        var yCol1 = y + 20f
        val xCol1 = rectFicha.left + 12f
        canvas.drawText("FICHA TÉCNICA", xCol1, yCol1, paintSeccion)
        yCol1 += 18f
        dibujarDatoFila(canvas, xCol1, yCol1, "VIN / Serie:", vehiculo.vin.ifBlank { "No registrado" }, paintLabel, paintValor)
        yCol1 += 16f
        dibujarDatoFila(canvas, xCol1, yCol1, "Combustible:", vehiculo.combustible.ifBlank { "Gasolina" }, paintLabel, paintValor)
        yCol1 += 16f
        dibujarDatoFila(canvas, xCol1, yCol1, "Aceite:", vehiculo.aceiteRecomendado.ifBlank { "No especificado" }, paintLabel, paintValor)
        yCol1 += 16f
        dibujarDatoFila(
            canvas,
            xCol1,
            yCol1,
            "Intervalo serv.:",
            String.format(Locale.US, "Cada %,d km", vehiculo.intervaloServicioKm),
            paintLabel,
            paintValor
        )

        // Columna derecha: Seguro y resumen
        var yCol2 = y + 20f
        val xCol2 = rectSeguro.left + 12f
        canvas.drawText("PÓLIZA DE SEGURO", xCol2, yCol2, paintSeccion)
        yCol2 += 18f
        dibujarDatoFila(canvas, xCol2, yCol2, "Aseguradora:", vehiculo.aseguradora.ifBlank { "No registrada" }, paintLabel, paintValor)
        yCol2 += 16f
        dibujarDatoFila(canvas, xCol2, yCol2, "No. Póliza:", vehiculo.numeroPoliza.ifBlank { "N/A" }, paintLabel, paintValor)
        yCol2 += 16f
        dibujarDatoFila(canvas, xCol2, yCol2, "Vigencia:", vehiculo.vigenciaSeguro.ifBlank { "N/A" }, paintLabel, paintValor)
        yCol2 += 16f
        dibujarDatoFila(canvas, xCol2, yCol2, "Siniestros:", vehiculo.telefonoSeguro.ifBlank { "N/A" }, paintLabel, paintValor)

        y += 144f

        // 3. RESUMEN FINANCIERO DE MANTENIMIENTOS
        val totalGastado = servicios.sumOf { it.costo }
        val rectResumen = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 42f)
        canvas.drawRoundRect(rectResumen, 8f, 8f, paintFondoOscuro)

        canvas.drawText(
            "Servicios registrados: ${servicios.size}",
            MARGIN + 14f,
            y + 25f,
            Paint(paintSubtituloBlanco).apply { color = Color.WHITE; textSize = 11f }
        )
        val textoTotal = String.format(Locale.US, "Inversión total: $%,.2f", totalGastado)
        val anchoTextoTotal = paintTituloBlanco.measureText(textoTotal)
        canvas.drawText(
            textoTotal,
            PAGE_WIDTH - MARGIN - 14f - (anchoTextoTotal * 0.65f),
            y + 26f,
            Paint(paintTituloBlanco).apply {
                color = Color.parseColor("#A3FF12")
                textSize = 12f
            }
        )

        y += 64f

        // 4. TABLA DE HISTORIAL DE SERVICIOS
        canvas.drawText("HISTORIAL DE MANTENIMIENTOS", MARGIN, y, paintSeccion)
        y += 12f

        y = dibujarEncabezadoTabla(canvas, y, paintFondoOscuro, paintSubtituloBlanco)

        if (servicios.isEmpty()) {
            y += 24f
            canvas.drawText("Aún no hay servicios registrados para este vehículo.", MARGIN + 8f, y, paintValor)
        } else {
            servicios.forEachIndexed { index, servicio ->
                val tieneObs = servicio.observaciones.isNotBlank()
                val altoFila = if (tieneObs) 36f else 24f

                // Salto de página automático si ya no cabe la fila
                if (y + altoFila > PAGE_HEIGHT - 45f) {
                    dibujarPiePagina(canvas, numeroPagina, paintLabel)
                    pdfDocument.finishPage(page)

                    numeroPagina++
                    pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, numeroPagina).create()
                    page = pdfDocument.startPage(pageInfo)
                    canvas = page.canvas
                    y = MARGIN
                    y = dibujarEncabezadoTabla(canvas, y, paintFondoOscuro, paintSubtituloBlanco)
                }

                if (index % 2 == 1) {
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + altoFila, paintTarjeta)
                }

                val textoY = y + 16f
                canvas.drawText(servicio.fecha, MARGIN + 6f, textoY, paintValor)
                canvas.drawText(
                    ajustarTexto(servicio.categoria, paintValor, 88f),
                    MARGIN + 64f,
                    textoY,
                    paintValorNegrita
                )
                canvas.drawText(
                    ajustarTexto(servicio.nombreServicio, paintValor, 195f),
                    MARGIN + 158f,
                    textoY,
                    paintValor
                )
                canvas.drawText(
                    String.format(Locale.US, "%,d km", servicio.kilometraje),
                    MARGIN + 362f,
                    textoY,
                    paintValor
                )
                canvas.drawText(
                    String.format(Locale.US, "$%,.2f", servicio.costo),
                    MARGIN + 438f,
                    textoY,
                    paintValorNegrita
                )

                if (tieneObs) {
                    canvas.drawText(
                        ajustarTexto("Nota: ${servicio.observaciones}", paintLabel, 340f),
                        MARGIN + 158f,
                        textoY + 13f,
                        paintLabel
                    )
                }

                y += altoFila
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, paintBorde)
            }
        }

        dibujarPiePagina(canvas, numeroPagina, paintLabel)
        pdfDocument.finishPage(page)

        val carpeta = File(context.cacheDir, "reportes_pdf").apply { mkdirs() }
        val nombreLimpio = (vehiculo.placas.ifBlank { vehiculo.modelo })
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
        val archivoSalida = File(carpeta, "Bitacora_${nombreLimpio}.pdf")

        FileOutputStream(archivoSalida).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        return archivoSalida
    }

    private fun dibujarEncabezadoTabla(
        canvas: Canvas,
        yInicio: Float,
        paintFondo: Paint,
        paintTexto: Paint
    ): Float {
        val alto = 24f
        canvas.drawRect(MARGIN, yInicio, PAGE_WIDTH - MARGIN, yInicio + alto, paintFondo)
        val textoY = yInicio + 16f
        val p = Paint(paintTexto).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 9.5f
        }
        canvas.drawText("FECHA", MARGIN + 6f, textoY, p)
        canvas.drawText("SISTEMA", MARGIN + 64f, textoY, p)
        canvas.drawText("SERVICIO", MARGIN + 158f, textoY, p)
        canvas.drawText("ODÓMETRO", MARGIN + 362f, textoY, p)
        canvas.drawText("COSTO", MARGIN + 438f, textoY, p)
        return yInicio + alto
    }

    private fun dibujarDatoFila(
        canvas: Canvas,
        x: Float,
        y: Float,
        etiqueta: String,
        valor: String,
        paintLabel: Paint,
        paintValor: Paint
    ) {
        canvas.drawText(etiqueta, x, y, paintLabel)
        val offset = paintLabel.measureText(etiqueta) + 6f
        val anchoDisponible = 245f - offset
        canvas.drawText(ajustarTexto(valor, paintValor, anchoDisponible), x + offset, y, paintValor)
    }

    private fun dibujarPiePagina(canvas: Canvas, pagina: Int, paint: Paint) {
        canvas.drawText(
            "Bitácora Vehicular • Página $pagina",
            MARGIN,
            PAGE_HEIGHT - 18f,
            paint
        )
    }

    private fun ajustarTexto(texto: String, paint: Paint, anchoMaximo: Float): String {
        if (anchoMaximo <= 10f) return ""
        val cantidad = paint.breakText(texto, true, anchoMaximo, null)
        return if (cantidad < texto.length && cantidad > 3) {
            texto.substring(0, cantidad - 3) + "..."
        } else {
            texto.substring(0, cantidad)
        }
    }

    private fun obtenerBitmapVehiculo(context: Context, rutaFoto: String?): Bitmap? {
        if (!rutaFoto.isNullOrBlank()) {
            val archivo = File(rutaFoto)
            if (archivo.exists()) {
                BitmapFactory.decodeFile(archivo.absolutePath)?.let { return it }
            }
        }
        return BitmapFactory.decodeResource(context.resources, R.drawable.imgvehiculo)
    }

    private fun escalarCenterCrop(source: Bitmap, newWidth: Int, newHeight: Int): Bitmap {
        val scale = maxOf(
            newWidth.toFloat() / source.width,
            newHeight.toFloat() / source.height
        )
        val scaledWidth = scale * source.width
        val scaledHeight = scale * source.height
        val left = (newWidth - scaledWidth) / 2f
        val top = (newHeight - scaledHeight) / 2f
        val targetRect = RectF(left, top, left + scaledWidth, top + scaledHeight)
        val dest = Bitmap.createBitmap(newWidth, newHeight, Bitmap.Config.ARGB_8888)
        Canvas(dest).drawBitmap(source, null, targetRect, Paint(Paint.FILTER_BITMAP_FLAG))
        return dest
    }

    private fun compartirArchivoPdf(context: Context, archivo: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            archivo
        )
        val intentCompartir = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Bitácora Vehicular - ${archivo.nameWithoutExtension}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intentCompartir, "Exportar o compartir bitácora PDF"))
    }
}