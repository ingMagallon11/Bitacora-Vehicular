package com.mx.edu.uacm.bitacoravehicular.ui.servicios

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.mx.edu.uacm.bitacoravehicular.data.AppDatabase
import com.mx.edu.uacm.bitacoravehicular.data.FirebaseSyncHelper
import com.mx.edu.uacm.bitacoravehicular.data.ServicioEntity
import com.mx.edu.uacm.bitacoravehicular.data.VehiculoActivoHelper
import com.mx.edu.uacm.bitacoravehicular.databinding.FragmentEditarServicioBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EditarServicioFragment : Fragment() {

    private var _binding: FragmentEditarServicioBinding? = null
    private val binding get() = _binding!!
    private var servicioId: Int = 0
    private var vehiculoId: Int = 1
    private var observacionesActuales: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEditarServicioBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val activoFallback = VehiculoActivoHelper.obtenerIdActivo(requireContext()).takeIf { it > 0 } ?: 1

        arguments?.let { args ->
            servicioId = args.getInt("id", 0)
            vehiculoId = args.getInt("vehiculoId", activoFallback)
            observacionesActuales = args.getString("observaciones", "")

            binding.etTipoServicioEditar.setText(args.getString("categoria", ""))
            binding.etDescripcionEditar.setText(args.getString("nombreServicio", ""))
            binding.etFechaEditar.setText(args.getString("fecha", ""))
            binding.etKilometrajeEditar.setText(args.getInt("kilometraje", 0).toString())
            binding.etCostoEditar.setText(args.getDouble("costo", 0.0).toString())
        }

        binding.btnActualizar.setOnClickListener {
            if (servicioId == 0) {
                Toast.makeText(requireContext(), "Abre un servicio desde el historial para editarlo", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val categoria = binding.etTipoServicioEditar.text.toString().trim()
            val nombre = binding.etDescripcionEditar.text.toString().trim()
            val fecha = binding.etFechaEditar.text.toString().trim()
            val km = binding.etKilometrajeEditar.text.toString().toIntOrNull() ?: 0
            val costo = binding.etCostoEditar.text.toString().toDoubleOrNull() ?: 0.0

            if (categoria.isEmpty() || nombre.isEmpty()) {
                Toast.makeText(requireContext(), "Completa tipo y descripción del servicio", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val servicioActualizado = ServicioEntity(
                id = servicioId,
                categoria = categoria,
                nombreServicio = nombre,
                fecha = fecha,
                kilometraje = km,
                costo = costo,
                observaciones = observacionesActuales,
                vehiculoId = vehiculoId
            )

            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                val dao = AppDatabase.getDatabase(requireContext()).servicioDao()
                dao.actualizarServicio(servicioActualizado)
                FirebaseSyncHelper.sincronizarServicioAsync(servicioActualizado)

                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Servicio actualizado", Toast.LENGTH_SHORT).show()
                    parentFragmentManager.popBackStack()
                }
            }
        }

        binding.btnEliminar.setOnClickListener {
            if (servicioId == 0) {
                Toast.makeText(requireContext(), "Abre un servicio desde el historial para eliminarlo", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val servicioAEliminar = ServicioEntity(
                id = servicioId,
                categoria = binding.etTipoServicioEditar.text.toString(),
                nombreServicio = binding.etDescripcionEditar.text.toString(),
                fecha = binding.etFechaEditar.text.toString(),
                kilometraje = binding.etKilometrajeEditar.text.toString().toIntOrNull() ?: 0,
                costo = binding.etCostoEditar.text.toString().toDoubleOrNull() ?: 0.0,
                observaciones = observacionesActuales,
                vehiculoId = vehiculoId
            )

            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                val dao = AppDatabase.getDatabase(requireContext()).servicioDao()
                dao.eliminarServicio(servicioAEliminar)
                FirebaseSyncHelper.eliminarServicioAsync(servicioAEliminar.id)

                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Servicio eliminado", Toast.LENGTH_SHORT).show()
                    parentFragmentManager.popBackStack()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}