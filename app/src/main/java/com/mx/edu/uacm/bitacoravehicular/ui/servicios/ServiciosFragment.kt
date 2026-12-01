package com.mx.edu.uacm.bitacoravehicular.ui.servicios

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.card.MaterialCardView
import com.mx.edu.uacm.bitacoravehicular.R
import com.mx.edu.uacm.bitacoravehicular.data.AppDatabase
import com.mx.edu.uacm.bitacoravehicular.data.VehiculoActivoHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class ServiciosFragment : Fragment() {

    private var menuAbierto = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_servicios, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        menuAbierto = false

        val btnAgregar = view.findViewById<Button>(R.id.btnAgregarServicio)
        val btnHistorialMenu = view.findViewById<Button>(R.id.btnHistorialServicios)
        val btnHistorialInferior = view.findViewById<Button>(R.id.btnHistorial)
        val btnMenu = view.findViewById<ImageButton>(R.id.btnMenuServicios)
        val layoutMenu = view.findViewById<LinearLayout>(R.id.layoutMenuServicios)
        val cardProximo = view.findViewById<MaterialCardView>(R.id.cardProximoServicio)

        btnMenu.setOnClickListener {
            if (!menuAbierto) {
                layoutMenu.visibility = View.VISIBLE
                btnMenu.setImageResource(R.drawable.ic_borrar)
                menuAbierto = true
            } else {
                layoutMenu.visibility = View.GONE
                btnMenu.setImageResource(R.drawable.ic_menu)
                menuAbierto = false
            }
        }

        btnAgregar.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragment, AgregarServicioFragment())
                .addToBackStack(null)
                .commit()
        }

        val abrirHistorial = View.OnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedorFragment, ConsultaServFragment())
                .addToBackStack(null)
                .commit()
        }

        btnHistorialMenu.setOnClickListener(abrirHistorial)
        btnHistorialInferior.setOnClickListener(abrirHistorial)

        cardProximo?.setOnClickListener {
            mostrarDialogoProximoServicio()
        }

        cargarResumenServicios(view)
    }

    override fun onResume() {
        super.onResume()
        view?.let { cargarResumenServicios(it) }
    }

    private fun cargarResumenServicios(rootView: View) {
        val tvTotalServicios = rootView.findViewById<TextView>(R.id.tvResumenTotalServicios) ?: return
        val tvTotalGastado = rootView.findViewById<TextView>(R.id.tvResumenTotalGastado) ?: return
        val tvUltimoNombre = rootView.findViewById<TextView>(R.id.tvUltimoServicioNombre) ?: return
        val tvUltimoFecha = rootView.findViewById<TextView>(R.id.tvUltimoServicioFecha) ?: return
        val tvUltimoCosto = rootView.findViewById<TextView>(R.id.tvUltimoServicioCosto) ?: return

        val tvProximoNombre = rootView.findViewById<TextView>(R.id.tvProximoNombre)
        val tvProximoKm = rootView.findViewById<TextView>(R.id.tvProximoKm)
        val tvProximoDetalle = rootView.findViewById<TextView>(R.id.tvProximoDetalle)

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val context = requireContext()
            val vehiculoActivo = VehiculoActivoHelper.obtenerOCrearVehiculoActivo(context)
            val database = AppDatabase.getDatabase(context)
            val servicios = database.servicioDao().obtenerServiciosPorVehiculo(vehiculoActivo.id)
            val totalGastado = servicios.sumOf { it.costo }
            val ultimo = servicios.maxByOrNull { it.id }
            val kmServicios = servicios.maxOfOrNull { it.kilometraje } ?: 0
            val kmActual = maxOf(vehiculoActivo.kilometrajeActual, kmServicios)

            val prefs = context.getSharedPreferences(
                "proximo_servicio_prefs_${vehiculoActivo.id}",
                Context.MODE_PRIVATE
            )
            val nombreGuardado = prefs.getString("nombre_proximo", null)
            val kmMetaGuardado = prefs.getInt("km_meta_proximo", 0)

            withContext(Dispatchers.Main) {
                tvTotalServicios.text = servicios.size.toString()
                tvTotalGastado.text = String.format(Locale.US, "$%,.2f", totalGastado)

                if (ultimo != null) {
                    tvUltimoNombre.text = "${ultimo.nombreServicio} (${ultimo.categoria})"
                    tvUltimoFecha.text = ultimo.fecha
                    tvUltimoCosto.text = String.format(Locale.US, "$%,.2f", ultimo.costo)
                } else {
                    tvUltimoNombre.text = "Sin servicios registrados"
                    tvUltimoFecha.text = "--/--/--"
                    tvUltimoCosto.text = "$0.00"
                }

                if (!nombreGuardado.isNullOrBlank() && kmMetaGuardado > 0) {
                    tvProximoNombre?.text = nombreGuardado
                    val restantes = kmMetaGuardado - kmActual
                    tvProximoKm?.text = if (restantes > 0) {
                        String.format(Locale.US, "Faltan %,d km (Meta: %,d km)", restantes, kmMetaGuardado)
                    } else {
                        String.format(Locale.US, "Servicio requerido (Meta: %,d km)", kmMetaGuardado)
                    }
                    tvProximoDetalle?.text = "Toca para editar recordatorio"
                } else if (ultimo != null) {
                    val intervalo = vehiculoActivo.intervaloServicioKm.coerceAtLeast(1000)
                    val kmSugerido = kmActual + intervalo
                    tvProximoNombre?.text = sugerirSiguienteServicio(ultimo.categoria)
                    tvProximoKm?.text = String.format(Locale.US, "A los %,d km (+%,d km)", kmSugerido, intervalo)
                    tvProximoDetalle?.text = "Sugerido por último servicio • Toca para personalizar"
                } else {
                    val intervalo = vehiculoActivo.intervaloServicioKm.coerceAtLeast(1000)
                    val kmSugerido = kmActual + intervalo
                    tvProximoNombre?.text = "Afinación y cambio de aceite"
                    tvProximoKm?.text = String.format(Locale.US, "A los %,d km", kmSugerido)
                    tvProximoDetalle?.text = "Toca para personalizar recordatorio"
                }
            }
        }
    }

    private fun sugerirSiguienteServicio(ultimaCategoria: String): String {
        return when (ultimaCategoria.lowercase(Locale.ROOT).trim()) {
            "motor" -> "Revisión de niveles y filtros"
            "frenos" -> "Rotación de llantas y suspensión"
            "llantas" -> "Alineación y balanceo"
            "transmisión", "transmision" -> "Afinación de motor"
            else -> "Afinación y cambio de aceite"
        }
    }

    private fun mostrarDialogoProximoServicio() {
        val context = requireContext()
        val vehiculoId = VehiculoActivoHelper.obtenerIdActivo(context).takeIf { it > 0 } ?: 1
        val prefs = context.getSharedPreferences("proximo_servicio_prefs_$vehiculoId", Context.MODE_PRIVATE)

        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 30, 50, 10)
        }

        val etNombre = EditText(context).apply {
            hint = "Ej. Afinación, Cambio de balatas"
            setText(prefs.getString("nombre_proximo", ""))
        }

        val etKmMeta = EditText(context).apply {
            hint = "Kilometraje objetivo (ej. 260000)"
            inputType = InputType.TYPE_CLASS_NUMBER
            val kmPrevio = prefs.getInt("km_meta_proximo", 0)
            if (kmPrevio > 0) setText(kmPrevio.toString())
        }

        layout.addView(etNombre)
        layout.addView(etKmMeta)

        AlertDialog.Builder(context)
            .setTitle("Programar próximo servicio")
            .setView(layout)
            .setPositiveButton("Guardar") { _, _ ->
                val nombre = etNombre.text.toString().trim()
                val kmMeta = etKmMeta.text.toString().toIntOrNull() ?: 0
                if (nombre.isNotEmpty() && kmMeta > 0) {
                    prefs.edit()
                        .putString("nombre_proximo", nombre)
                        .putInt("km_meta_proximo", kmMeta)
                        .apply()
                    view?.let { cargarResumenServicios(it) }
                } else {
                    Toast.makeText(context, "Ingresa servicio y kilometraje válido", Toast.LENGTH_SHORT).show()
                }
            }
            .setNeutralButton("Automático") { _, _ ->
                prefs.edit().clear().apply()
                view?.let { cargarResumenServicios(it) }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}