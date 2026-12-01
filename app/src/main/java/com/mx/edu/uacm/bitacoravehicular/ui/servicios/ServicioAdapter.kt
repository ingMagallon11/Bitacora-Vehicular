package com.mx.edu.uacm.bitacoravehicular.ui.servicios

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mx.edu.uacm.bitacoravehicular.R
import com.mx.edu.uacm.bitacoravehicular.data.ServicioEntity
import com.mx.edu.uacm.bitacoravehicular.databinding.ItemServicioBinding
import java.util.Locale

class ServicioAdapter(
    private var listaServicios: List<ServicioEntity> = emptyList(),
    private val onItemClick: (ServicioEntity) -> Unit
) : RecyclerView.Adapter<ServicioAdapter.ServicioViewHolder>() {

    inner class ServicioViewHolder(val binding: ItemServicioBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ServicioViewHolder {
        val binding = ItemServicioBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ServicioViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ServicioViewHolder, position: Int) {
        val servicio = listaServicios[position]
        val kmFormateado = String.format(Locale.US, "%,d", servicio.kilometraje)

        with(holder.binding) {
            tvNombreServicio.text = servicio.nombreServicio
            tvCategoria.text = servicio.categoria
            tvFechaKm.text = "${servicio.fecha} • $kmFormateado km"
            tvCosto.text = String.format(Locale.US, "$%,.2f", servicio.costo)
            tvObservaciones.text = servicio.observaciones.ifBlank { "Sin observaciones" }
            ivCategoria.setImageResource(obtenerIconoCategoria(servicio.categoria))
        }

        holder.itemView.setOnClickListener {
            onItemClick(servicio)
        }
    }

    override fun getItemCount(): Int = listaServicios.size

    fun actualizarLista(nuevaLista: List<ServicioEntity>) {
        listaServicios = nuevaLista
        notifyDataSetChanged()
    }

    private fun obtenerIconoCategoria(categoria: String): Int {
        return when (categoria.lowercase(Locale.ROOT).trim()) {
            "motor" -> R.drawable.ic_motor
            "transmisión", "transmision" -> R.drawable.ic_trans
            "frenos" -> R.drawable.ic_freno
            "suspensión", "suspension" -> R.drawable.ic_susp
            "sistema eléctrico", "sistema electrico", "eléctrico" -> R.drawable.ic_elec
            "aire acondicionado", "aire" -> R.drawable.ic_aire
            "llantas" -> R.drawable.ic_neu
            "combustible" -> R.drawable.ic_gas
            "dirección", "direccion" -> R.drawable.ic_direc
            "verificación", "verificacion" -> R.drawable.ic_ver
            else -> R.drawable.ic_motor
        }
    }
}