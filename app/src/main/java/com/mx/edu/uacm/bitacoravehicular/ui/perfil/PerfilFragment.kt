package com.mx.edu.uacm.bitacoravehicular.ui.perfil

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.mx.edu.uacm.bitacoravehicular.LoginActivity
import com.mx.edu.uacm.bitacoravehicular.R
import com.mx.edu.uacm.bitacoravehicular.data.BitacoraPdfHelper
import com.mx.edu.uacm.bitacoravehicular.data.FirebaseSyncHelper
import com.mx.edu.uacm.bitacoravehicular.data.VehiculoActivoHelper
import com.mx.edu.uacm.bitacoravehicular.data.VehiculoDatabase
import com.mx.edu.uacm.bitacoravehicular.data.VehiculoEntity
import com.mx.edu.uacm.bitacoravehicular.databinding.FragmentPerfilBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

class PerfilFragment : Fragment() {

    private var _binding: FragmentPerfilBinding? = null
    private val binding get() = _binding!!

    private var listaVehiculos: List<VehiculoEntity> = emptyList()
    private var vehiculoActual: VehiculoEntity? = null
    private lateinit var garajeAdapter: GarajeAdapter

    private val seleccionarFotoLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            procesarNuevaFoto(uri)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPerfilBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        configurarRecyclerGaraje()
        configurarBotones()
        actualizarEstadoNube()
        cargarGaraje()
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            actualizarEstadoNube()
            cargarGaraje()
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && _binding != null) {
            actualizarEstadoNube()
            cargarGaraje()
        }
    }

    private fun configurarRecyclerGaraje() {
        garajeAdapter = GarajeAdapter(
            obtenerIdActivo = { vehiculoActual?.id ?: -1 },
            onSeleccionar = { seleccionado ->
                VehiculoActivoHelper.guardarIdActivo(requireContext(), seleccionado.id)
                vehiculoActual = seleccionado
                llenarFormulario(seleccionado)
                garajeAdapter.actualizar(listaVehiculos)
            }
        )
        binding.rvGarajeVehiculos.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvGarajeVehiculos.adapter = garajeAdapter
    }

    private fun configurarBotones() {
        binding.btnCambiarFotoVehiculo.setOnClickListener {
            seleccionarFotoLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        binding.btnNuevoVehiculo.setOnClickListener {
            crearNuevoVehiculo()
        }

        binding.btnGuardarVehiculo.setOnClickListener {
            guardarCambiosVehiculo()
        }

        binding.btnEliminarVehiculo.setOnClickListener {
            confirmarEliminacion()
        }

        binding.btnLlamarSeguro.setOnClickListener {
            val telefono = binding.etTelefonoSeguro.text.toString().trim()
            if (telefono.isNotEmpty()) {
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$telefono"))
                startActivity(intent)
            } else {
                Toast.makeText(requireContext(), "Ingresa primero el teléfono de siniestros", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnExportarPdf.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    BitacoraPdfHelper.generarYCompartirPdf(requireContext())
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), "Error al generar PDF: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        // Controles de sincronización en la nube (Firebase)
        binding.btnRespaldarNube.setOnClickListener {
            binding.btnRespaldarNube.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                val resultado = FirebaseSyncHelper.respaldarTodoEnNube(requireContext())
                if (_binding != null) binding.btnRespaldarNube.isEnabled = true

                resultado.onSuccess { msg ->
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(requireContext(), err.message ?: "Error al respaldar", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.btnRestaurarNube.setOnClickListener {
            binding.btnRestaurarNube.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                val resultado = FirebaseSyncHelper.restaurarDesdeNube(requireContext())
                if (_binding != null) binding.btnRestaurarNube.isEnabled = true

                resultado.onSuccess { msg ->
                    cargarGaraje()
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(requireContext(), err.message ?: "Error al restaurar", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.btnSesionNube.setOnClickListener {
            if (FirebaseSyncHelper.haySesionActiva()) {
                FirebaseSyncHelper.cerrarSesion()
                actualizarEstadoNube()
                Toast.makeText(requireContext(), "Sesión cerrada", Toast.LENGTH_SHORT).show()
            } else {
                val intent = Intent(requireContext(), LoginActivity::class.java).apply {
                    putExtra("forzar_login", true)
                }
                startActivity(intent)
            }
        }
    }

    private fun actualizarEstadoNube() {
        val correo = FirebaseSyncHelper.usuarioActualEmail()
        if (correo != null) {
            binding.tvEstadoCuentaNube.text = "Conectado como: $correo"
            binding.btnSesionNube.text = "Cerrar sesión"
        } else {
            binding.tvEstadoCuentaNube.text = "Modo local (sin sesión iniciada)"
            binding.btnSesionNube.text = "Iniciar sesión / Crear cuenta"
        }
    }

    private fun cargarGaraje() {
        viewLifecycleOwner.lifecycleScope.launch {
            val activo = withContext(Dispatchers.IO) {
                VehiculoActivoHelper.obtenerOCrearVehiculoActivo(requireContext())
            }
            val todos = withContext(Dispatchers.IO) {
                VehiculoDatabase.getInstance(requireContext()).vehiculoDao().obtenerTodos()
            }
            if (_binding == null) return@launch
            listaVehiculos = todos
            vehiculoActual = activo
            garajeAdapter.actualizar(todos)
            llenarFormulario(activo)
        }
    }

    private fun llenarFormulario(v: VehiculoEntity) {
        VehiculoActivoHelper.cargarFotoEnImageView(binding.ivFotoVehiculoPerfil, v.rutaFotoLocal)

        val formatoKm = NumberFormat.getIntegerInstance(Locale.getDefault()).format(v.kilometrajeActual)
        binding.tvTituloVehiculoPerfil.text = v.nombreCompleto().ifBlank { "Vehículo sin nombre" }
        binding.tvSubtituloVehiculoPerfil.text =
            "Placas: ${v.placas.ifBlank { "Sin placas" }} • $formatoKm km"

        binding.etMarca.setText(v.marca)
        binding.etModelo.setText(v.modelo)
        binding.etAnio.setText(v.anio)
        binding.etPlacas.setText(v.placas)
        binding.etVin.setText(v.vin)
        binding.etCombustible.setText(v.combustible)
        binding.etAceite.setText(v.aceiteRecomendado)

        binding.etKilometrajeActual.setText(v.kilometrajeActual.toString())
        binding.etUltimoServicioKm.setText(v.kilometrajeUltimoServicio.toString())
        binding.etIntervaloServicioKm.setText(v.intervaloServicioKm.toString())

        binding.etAseguradora.setText(v.aseguradora)
        binding.etNumeroPoliza.setText(v.numeroPoliza)
        binding.etVigenciaSeguro.setText(v.vigenciaSeguro)
        binding.etTelefonoSeguro.setText(v.telefonoSeguro)
    }

    private fun procesarNuevaFoto(uri: Uri) {
        val actual = vehiculoActual ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val nuevaRuta = withContext(Dispatchers.IO) {
                VehiculoActivoHelper.copiarImagenAInterno(requireContext(), uri)
            }
            if (nuevaRuta != null) {
                val rutaAnterior = actual.rutaFotoLocal
                val actualizado = actual.copy(rutaFotoLocal = nuevaRuta)
                withContext(Dispatchers.IO) {
                    VehiculoDatabase.getInstance(requireContext()).vehiculoDao().actualizar(actualizado)
                    VehiculoActivoHelper.eliminarArchivoFoto(rutaAnterior)
                }
                cargarGaraje()
                Toast.makeText(requireContext(), "Foto del vehículo actualizada", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), "No se pudo cargar la imagen", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun crearNuevoVehiculo() {
        viewLifecycleOwner.lifecycleScope.launch {
            val nuevo = VehiculoEntity(
                marca = "Nuevo",
                modelo = "Vehículo",
                anio = "2026",
                placas = "",
                kilometrajeActual = 0,
                intervaloServicioKm = 5000,
                kilometrajeUltimoServicio = 0
            )
            val nuevoId = withContext(Dispatchers.IO) {
                VehiculoDatabase.getInstance(requireContext()).vehiculoDao().insertar(nuevo).toInt()
            }
            FirebaseSyncHelper.sincronizarVehiculoAsync(nuevo.copy(id = nuevoId))
            VehiculoActivoHelper.guardarIdActivo(requireContext(), nuevoId)
            cargarGaraje()
            Toast.makeText(requireContext(), "Vehículo creado. Completa sus datos y sube su foto.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun guardarCambiosVehiculo() {
        val actual = vehiculoActual ?: return
        val marca = binding.etMarca.text.toString().trim()
        val modelo = binding.etModelo.text.toString().trim()

        if (marca.isEmpty() || modelo.isEmpty()) {
            Toast.makeText(requireContext(), "Ingresa al menos Marca y Modelo", Toast.LENGTH_SHORT).show()
            return
        }

        val kmActual = binding.etKilometrajeActual.text.toString().toIntOrNull() ?: actual.kilometrajeActual
        val ultimoServ = binding.etUltimoServicioKm.text.toString().toIntOrNull() ?: actual.kilometrajeUltimoServicio
        val intervalo = (binding.etIntervaloServicioKm.text.toString().toIntOrNull() ?: 5000).coerceAtLeast(500)

        val actualizado = actual.copy(
            marca = marca,
            modelo = modelo,
            anio = binding.etAnio.text.toString().trim(),
            placas = binding.etPlacas.text.toString().trim().uppercase(),
            vin = binding.etVin.text.toString().trim().uppercase(),
            combustible = binding.etCombustible.text.toString().trim().ifEmpty { "Gasolina" },
            aceiteRecomendado = binding.etAceite.text.toString().trim(),
            kilometrajeActual = kmActual,
            kilometrajeUltimoServicio = ultimoServ,
            intervaloServicioKm = intervalo,
            aseguradora = binding.etAseguradora.text.toString().trim(),
            numeroPoliza = binding.etNumeroPoliza.text.toString().trim().uppercase(),
            vigenciaSeguro = binding.etVigenciaSeguro.text.toString().trim(),
            telefonoSeguro = binding.etTelefonoSeguro.text.toString().trim()
        )

        viewLifecycleOwner.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                VehiculoDatabase.getInstance(requireContext()).vehiculoDao().actualizar(actualizado)
            }
            FirebaseSyncHelper.sincronizarVehiculoAsync(actualizado)
            cargarGaraje()
            Toast.makeText(requireContext(), "Datos guardados correctamente", Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmarEliminacion() {
        val actual = vehiculoActual ?: return
        if (listaVehiculos.size <= 1) {
            Toast.makeText(requireContext(), "Debes conservar al menos un vehículo en tu garaje", Toast.LENGTH_SHORT).show()
            return
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Eliminar vehículo")
            .setMessage("¿Seguro que deseas eliminar ${actual.nombreCompleto()} de tu garaje?")
            .setPositiveButton("Eliminar") { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        VehiculoActivoHelper.eliminarArchivoFoto(actual.rutaFotoLocal)
                        VehiculoDatabase.getInstance(requireContext()).vehiculoDao().eliminar(actual)
                    }
                    FirebaseSyncHelper.eliminarVehiculoAsync(actual.id)
                    cargarGaraje()
                    Toast.makeText(requireContext(), "Vehículo eliminado", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private class GarajeAdapter(
        private val obtenerIdActivo: () -> Int,
        private val onSeleccionar: (VehiculoEntity) -> Unit
    ) : RecyclerView.Adapter<GarajeAdapter.ViewHolder>() {

        private var items: List<VehiculoEntity> = emptyList()

        fun actualizar(nuevaLista: List<VehiculoEntity>) {
            items = nuevaLista
            notifyDataSetChanged()
        }

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val card: MaterialCardView = view.findViewById(R.id.cardGarajeItem)
            val ivMiniatura: ImageView = view.findViewById(R.id.ivMiniaturaAuto)
            val tvBadge: TextView = view.findViewById(R.id.tvBadgeActivo)
            val tvNombre: TextView = view.findViewById(R.id.tvNombreGaraje)
            val tvPlacas: TextView = view.findViewById(R.id.tvPlacasGaraje)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_vehiculo_garaje, parent, false)
            return ViewHolder(v)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            val esActivo = item.id == obtenerIdActivo()

            holder.tvNombre.text = item.nombreCompleto().ifBlank { "Vehículo" }
            holder.tvPlacas.text = item.placas.ifBlank { "Sin placas" }
            holder.tvBadge.visibility = if (esActivo) View.VISIBLE else View.GONE
            holder.card.strokeColor = if (esActivo) Color.parseColor("#A3FF12") else Color.parseColor("#2A323B")

            VehiculoActivoHelper.cargarFotoEnImageView(holder.ivMiniatura, item.rutaFotoLocal)
            holder.itemView.setOnClickListener { onSeleccionar(item) }
        }

        override fun getItemCount(): Int = items.size
    }
}