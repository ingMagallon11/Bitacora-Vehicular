package com.mx.edu.uacm.bitacoravehicular.ui.servicios

import android.app.DatePickerDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.mx.edu.uacm.bitacoravehicular.data.AppDatabase
import com.mx.edu.uacm.bitacoravehicular.data.FirebaseSyncHelper
import com.mx.edu.uacm.bitacoravehicular.data.ServicioEntity
import com.mx.edu.uacm.bitacoravehicular.data.VehiculoActivoHelper
import com.mx.edu.uacm.bitacoravehicular.data.VehiculoDatabase
import com.mx.edu.uacm.bitacoravehicular.databinding.FragmentAgregarServicioBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AgregarServicioFragment : Fragment() {

    private var _binding: FragmentAgregarServicioBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAgregarServicioBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        configurarMenuCategorias()
        configurarSelectorFecha()
        aplicarFormatoComasEntero(binding.etKilometraje)
        aplicarFormatoComasDecimal(binding.etCosto)
        cargarServicioAnterior()

        binding.btnGuardar.setOnClickListener {
            guardarServicio()
        }
    }

    private fun configurarMenuCategorias() {
        val categorias = listOf(
            "Motor",
            "Transmisión",
            "Frenos",
            "Suspensión",
            "Sistema eléctrico",
            "Aire acondicionado",
            "Llantas",
            "Combustible",
            "Dirección",
            "Verificación"
        )

        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_dropdown_item_1line,
            categorias
        )
        binding.etTipoServicio.setAdapter(adapter)
    }

    private fun configurarSelectorFecha() {
        binding.etFecha.apply {
            isFocusable = false
            isClickable = true
            setOnClickListener {
                val calendario = Calendar.getInstance()
                val anio = calendario.get(Calendar.YEAR)
                val mes = calendario.get(Calendar.MONTH)
                val dia = calendario.get(Calendar.DAY_OF_MONTH)

                val datePicker = DatePickerDialog(
                    requireContext(),
                    { _, year, month, dayOfMonth ->
                        val fechaSeleccionada = Calendar.getInstance().apply {
                            set(year, month, dayOfMonth)
                        }
                        val formato = SimpleDateFormat("dd/MM/yy", Locale.getDefault())
                        setText(formato.format(fechaSeleccionada.time))
                    },
                    anio,
                    mes,
                    dia
                )
                datePicker.show()
            }
        }
    }

    private fun aplicarFormatoComasEntero(editText: EditText) {
        editText.addTextChangedListener(object : TextWatcher {
            private var actual = ""
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val texto = s.toString()
                if (texto == actual) return

                editText.removeTextChangedListener(this)

                val limpio = texto.replace(",", "")
                if (limpio.isNotEmpty()) {
                    val numero = limpio.toLongOrNull()
                    if (numero != null) {
                        val formateado = String.format(Locale.US, "%,d", numero)
                        actual = formateado
                        editText.setText(formateado)
                        editText.setSelection(formateado.length)
                    }
                } else {
                    actual = ""
                }

                editText.addTextChangedListener(this)
            }
        })
    }

    private fun aplicarFormatoComasDecimal(editText: EditText) {
        editText.addTextChangedListener(object : TextWatcher {
            private var actual = ""
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val texto = s.toString()
                if (texto == actual) return

                editText.removeTextChangedListener(this)

                val limpio = texto.replace(",", "")
                if (limpio.isNotEmpty()) {
                    val partes = limpio.split(".")
                    val parteEntera = partes[0].toLongOrNull()
                    if (parteEntera != null) {
                        val enteroFormateado = String.format(Locale.US, "%,d", parteEntera)
                        val formateado = if (partes.size > 1) {
                            "$enteroFormateado.${partes[1]}"
                        } else if (limpio.endsWith(".")) {
                            "$enteroFormateado."
                        } else {
                            enteroFormateado
                        }
                        actual = formateado
                        editText.setText(formateado)
                        editText.setSelection(formateado.length)
                    }
                } else {
                    actual = ""
                }

                editText.addTextChangedListener(this)
            }
        })
    }

    private fun cargarServicioAnterior() {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val context = requireContext()
            val vehiculoActivo = VehiculoActivoHelper.obtenerOCrearVehiculoActivo(context)
            val database = AppDatabase.getDatabase(context)
            val ultimoServicio = database.servicioDao()
                .obtenerServiciosPorVehiculo(vehiculoActivo.id)
                .firstOrNull()

            withContext(Dispatchers.Main) {
                if (_binding == null) return@withContext
                if (ultimoServicio != null) {
                    val kmFormateado = String.format(Locale.US, "%,d", ultimoServicio.kilometraje)
                    binding.tvAnteriorNombre.text = "${ultimoServicio.nombreServicio} (${ultimoServicio.categoria})"
                    binding.tvAnteriorDetalle.text = "${ultimoServicio.fecha} • $kmFormateado km"
                    binding.tvAnteriorCosto.text = String.format(Locale.US, "$%,.2f", ultimoServicio.costo)
                } else {
                    binding.tvAnteriorNombre.text = "Sin servicios en ${vehiculoActivo.nombreCompleto()}"
                    binding.tvAnteriorDetalle.text = "Este será el primer registro de este vehículo"
                    binding.tvAnteriorCosto.text = "$0.00"
                }
            }
        }
    }

    private fun guardarServicio() {
        val categoria = binding.etTipoServicio.text.toString().trim()
        val nombreServicio = binding.etDescripcion.text.toString().trim()
        val fecha = binding.etFecha.text.toString().trim()
        val kmTexto = binding.etKilometraje.text.toString().replace(",", "").trim()
        val costoTexto = binding.etCosto.text.toString().replace(",", "").trim()
        val observaciones = binding.etObservaciones.text.toString().trim()

        if (categoria.isEmpty() || nombreServicio.isEmpty() || fecha.isEmpty()) {
            Toast.makeText(requireContext(), "Selecciona categoría, servicio y fecha", Toast.LENGTH_SHORT).show()
            return
        }

        val kilometraje = kmTexto.toIntOrNull()
        val costo = costoTexto.toDoubleOrNull()

        if (kilometraje == null || costo == null) {
            Toast.makeText(requireContext(), "Ingresa solo números válidos en kilometraje y costo", Toast.LENGTH_SHORT).show()
            return
        }

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val context = requireContext()
            val vehiculoActivo = VehiculoActivoHelper.obtenerOCrearVehiculoActivo(context)

            val nuevoServicio = ServicioEntity(
                categoria = categoria,
                nombreServicio = nombreServicio,
                fecha = fecha,
                kilometraje = kilometraje,
                costo = costo,
                observaciones = observaciones,
                vehiculoId = vehiculoActivo.id
            )

            val database = AppDatabase.getDatabase(context)
            val idGenerado = database.servicioDao().insertarServicio(nuevoServicio).toInt()
            FirebaseSyncHelper.sincronizarServicioAsync(nuevoServicio.copy(id = idGenerado))

            if (kilometraje > vehiculoActivo.kilometrajeActual) {
                val vehiculoActualizado = vehiculoActivo.copy(
                    kilometrajeActual = kilometraje,
                    kilometrajeUltimoServicio = kilometraje
                )
                VehiculoDatabase.getInstance(context).vehiculoDao().actualizar(vehiculoActualizado)
                FirebaseSyncHelper.sincronizarVehiculoAsync(vehiculoActualizado)
            }

            withContext(Dispatchers.Main) {
                Toast.makeText(requireContext(), "Servicio guardado en ${vehiculoActivo.nombreCompleto()}", Toast.LENGTH_SHORT).show()
                parentFragmentManager.popBackStack()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}