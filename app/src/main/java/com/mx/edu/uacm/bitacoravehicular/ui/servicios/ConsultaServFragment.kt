package com.mx.edu.uacm.bitacoravehicular.ui.servicios

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.mx.edu.uacm.bitacoravehicular.data.AppDatabase
import com.mx.edu.uacm.bitacoravehicular.data.ServicioEntity
import com.mx.edu.uacm.bitacoravehicular.data.VehiculoActivoHelper
import com.mx.edu.uacm.bitacoravehicular.databinding.FragmentConsultaServBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class ConsultaServFragment : Fragment() {

    private var _binding: FragmentConsultaServBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: ServicioAdapter
    private var listaCompleta: List<ServicioEntity> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentConsultaServBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = ServicioAdapter { servicio ->
            val editarFragment = EditarServicioFragment().apply {
                arguments = Bundle().apply {
                    putInt("id", servicio.id)
                    putInt("vehiculoId", servicio.vehiculoId)
                    putString("categoria", servicio.categoria)
                    putString("nombreServicio", servicio.nombreServicio)
                    putString("fecha", servicio.fecha)
                    putInt("kilometraje", servicio.kilometraje)
                    putDouble("costo", servicio.costo)
                    putString("observaciones", servicio.observaciones)
                }
            }

            val containerId = (requireView().parent as ViewGroup).id
            parentFragmentManager.beginTransaction()
                .replace(containerId, editarFragment)
                .addToBackStack(null)
                .commit()
        }

        binding.rvHistorial.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHistorial.adapter = adapter

        configurarBuscador()
        cargarServicios()
    }

    override fun onResume() {
        super.onResume()
        cargarServicios()
    }

    private fun configurarBuscador() {
        binding.etBuscar.addTextChangedListener { texto ->
            filtrarServicios(texto?.toString().orEmpty())
        }

        binding.etBuscar.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                filtrarServicios(v.text.toString())
                val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(v.windowToken, 0)
                true
            } else {
                false
            }
        }
    }

    private fun filtrarServicios(consulta: String) {
        val texto = consulta.trim().lowercase(Locale.ROOT)
        val filtrados = if (texto.isEmpty()) {
            listaCompleta
        } else {
            listaCompleta.filter {
                it.nombreServicio.lowercase(Locale.ROOT).contains(texto) ||
                        it.categoria.lowercase(Locale.ROOT).contains(texto) ||
                        it.fecha.lowercase(Locale.ROOT).contains(texto)
            }
        }
        adapter.actualizarLista(filtrados)
    }

    private fun cargarServicios() {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val context = requireContext()
            val vehiculoActivo = VehiculoActivoHelper.obtenerOCrearVehiculoActivo(context)
            val database = AppDatabase.getDatabase(context)
            val servicios = database.servicioDao().obtenerServiciosPorVehiculo(vehiculoActivo.id)
            val totalGastado = servicios.sumOf { it.costo }

            withContext(Dispatchers.Main) {
                if (_binding == null) return@withContext
                listaCompleta = servicios
                binding.tvTotalServicios.text = servicios.size.toString()
                binding.tvTotalGastado.text = String.format(Locale.US, "$%,.2f", totalGastado)
                filtrarServicios(binding.etBuscar.text.toString())
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}