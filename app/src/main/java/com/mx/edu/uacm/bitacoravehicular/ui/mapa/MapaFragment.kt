package com.mx.edu.uacm.bitacoravehicular.ui.mapa

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.material.button.MaterialButton
import com.mx.edu.uacm.bitacoravehicular.R
import com.mx.edu.uacm.bitacoravehicular.databinding.FragmentMapaBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

data class LugarAutomotriz(
    val id: String,
    val nombre: String,
    val categoria: String,
    val lat: Double,
    val lng: Double,
    val distanciaMetros: Int = 0
)

class MapaFragment : Fragment() {

    private var _binding: FragmentMapaBinding? = null
    private val binding get() = _binding!!

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var myLocationOverlay: MyLocationNewOverlay? = null
    private var mapEventsOverlay: MapEventsOverlay? = null

    private var ubicacionActual = GeoPoint(19.4326, -99.1332)
    private var puntoSeleccionado: LugarAutomotriz? = null
    private var modoOscuroActivo = true

    private var pestanaFavoritosActiva = false
    private var filtroCategoria = "Todos"
    private var listaCercanos: List<LugarAutomotriz> = emptyList()
    private var listaFavoritos: MutableList<LugarAutomotriz> = mutableListOf()

    private lateinit var adapter: LugarMapaAdapter

    private val permisoUbicacionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        val concedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (concedido) {
            activarMiUbicacion()
        } else {
            Toast.makeText(requireContext(), "Permiso de ubicación denegado", Toast.LENGTH_SHORT).show()
            buscarLugaresCercanos(ubicacionActual)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        Configuration.getInstance().userAgentValue = requireContext().packageName
        _binding = FragmentMapaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity())
        cargarFavoritosLocales()
        configurarMapa()
        configurarRecycler()
        configurarControles()
        verificarPermisosUbicacion()
    }

    private fun configurarMapa() {
        binding.mapView.apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.5)
            controller.setCenter(ubicacionActual)
            overlayManager.tilesOverlay.setColorFilter(TilesOverlay.INVERT_COLORS)
        }

        mapEventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false

            override fun longPressHelper(p: GeoPoint?): Boolean {
                p ?: return false
                puntoSeleccionado = LugarAutomotriz(
                    id = "custom_${System.currentTimeMillis()}",
                    nombre = "Punto marcado en mapa",
                    categoria = "Taller",
                    lat = p.latitude,
                    lng = p.longitude
                )
                dibujarMarcadores()
                mostrarDialogoGuardarFavorito(p)
                return true
            }
        })

        myLocationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(requireContext()), binding.mapView)
        dibujarMarcadores()
    }

    private fun verificarPermisosUbicacion() {
        val fine = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) {
            activarMiUbicacion()
        } else {
            permisoUbicacionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun activarMiUbicacion() {
        myLocationOverlay?.enableMyLocation()
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                ubicacionActual = GeoPoint(location.latitude, location.longitude)
            }
            binding.mapView.controller.animateTo(ubicacionActual, 15.5, 800L)
            buscarLugaresCercanos(ubicacionActual)
        }.addOnFailureListener {
            binding.mapView.controller.animateTo(ubicacionActual, 15.0, 800L)
            buscarLugaresCercanos(ubicacionActual)
        }
    }

    private fun configurarRecycler() {
        adapter = LugarMapaAdapter(
            esFavorito = { lugar -> listaFavoritos.any { it.id == lugar.id || it.nombre == lugar.nombre } },
            onItemClick = { lugar ->
                val destino = GeoPoint(lugar.lat, lugar.lng)
                binding.mapView.controller.animateTo(destino, 17.0, 700L)
            },
            onFavoritoClick = { lugar ->
                alternarFavorito(lugar)
            },
            onRutaClick = { lugar ->
                abrirNavegacionExterna(lugar)
            }
        )
        binding.rvLugaresMapa.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLugaresMapa.adapter = adapter
    }

    private fun configurarControles() {
        binding.etBuscarMapa.addTextChangedListener { texto ->
            binding.btnLimpiarBusqueda.visibility = if (texto.isNullOrEmpty()) View.GONE else View.VISIBLE
        }

        binding.btnLimpiarBusqueda.setOnClickListener {
            binding.etBuscarMapa.text.clear()
        }

        binding.etBuscarMapa.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                val query = v.text.toString().trim()
                if (query.isNotEmpty()) {
                    procesarEntradaBusqueda(query)
                    val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.hideSoftInputFromWindow(v.windowToken, 0)
                }
                true
            } else {
                false
            }
        }

        binding.btnGuardarPinFavorito.setOnClickListener {
            val punto = puntoSeleccionado?.let { GeoPoint(it.lat, it.lng) } ?: ubicacionActual
            mostrarDialogoGuardarFavorito(punto)
        }

        binding.btnMiUbicacion.setOnClickListener {
            verificarPermisosUbicacion()
        }

        binding.btnCapasMapa.setOnClickListener {
            modoOscuroActivo = !modoOscuroActivo
            binding.mapView.overlayManager.tilesOverlay.setColorFilter(
                if (modoOscuroActivo) TilesOverlay.INVERT_COLORS else null
            )
            binding.mapView.invalidate()
        }

        binding.btnVerPanelMapa.setOnClickListener {
            binding.btnVerPanelMapa.visibility = View.GONE
            binding.panelInferiorMapa.visibility = View.VISIBLE
            actualizarVistaLista()
        }

        binding.btnCerrarPanelMapa.setOnClickListener {
            binding.panelInferiorMapa.visibility = View.GONE
            binding.btnVerPanelMapa.visibility = View.VISIBLE
        }

        binding.tabCercanos.setOnClickListener {
            pestanaFavoritosActiva = false
            actualizarEstiloPestanas()
            actualizarVistaLista()
        }

        binding.tabFavoritos.setOnClickListener {
            pestanaFavoritosActiva = true
            actualizarEstiloPestanas()
            actualizarVistaLista()
        }

        binding.btnRefrescarCercanos.setOnClickListener {
            buscarLugaresCercanos(ubicacionActual)
        }

        val filtros = listOf(
            binding.btnFiltroTodos to "Todos",
            binding.btnFiltroTalleres to "Taller",
            binding.btnFiltroRefacciones to "Refaccionaria",
            binding.btnFiltroGasolineras to "Gasolinera"
        )
        filtros.forEach { (boton, categoria) ->
            boton.setOnClickListener {
                filtroCategoria = categoria
                actualizarEstiloFiltros(boton)
                actualizarVistaLista()
            }
        }
    }

    private fun actualizarEstiloPestanas() {
        val neon = Color.parseColor("#A3FF12")
        val gris = Color.parseColor("#8E98A4")

        if (!pestanaFavoritosActiva) {
            binding.tvTabCercanos.setTextColor(Color.WHITE)
            binding.indicadorCercanos.setBackgroundColor(neon)
            binding.tvTabFavoritos.setTextColor(gris)
            binding.indicadorFavoritos.setBackgroundColor(Color.TRANSPARENT)
            binding.scrollFiltrosCercanos.visibility = View.VISIBLE
        } else {
            binding.tvTabFavoritos.setTextColor(Color.WHITE)
            binding.indicadorFavoritos.setBackgroundColor(neon)
            binding.tvTabCercanos.setTextColor(gris)
            binding.indicadorCercanos.setBackgroundColor(Color.TRANSPARENT)
            binding.scrollFiltrosCercanos.visibility = View.GONE
        }
    }

    private fun actualizarEstiloFiltros(botonActivo: MaterialButton) {
        val botones = listOf(
            binding.btnFiltroTodos,
            binding.btnFiltroTalleres,
            binding.btnFiltroRefacciones,
            binding.btnFiltroGasolineras
        )
        val neon = Color.parseColor("#A3FF12")
        val bordeInactivo = Color.parseColor("#3A434E")

        botones.forEach { btn ->
            if (btn == botonActivo) {
                btn.backgroundTintList = ColorStateList.valueOf(neon)
                btn.setTextColor(Color.parseColor("#101214"))
                btn.strokeColor = ColorStateList.valueOf(neon)
            } else {
                btn.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
                btn.setTextColor(Color.WHITE)
                btn.strokeColor = ColorStateList.valueOf(bordeInactivo)
            }
        }
    }

    private fun procesarEntradaBusqueda(entrada: String) {
        val urlMatch = Regex("https?://\\S+").find(entrada)
        if (urlMatch != null) {
            val urlExtraida = urlMatch.value
            val nombrePrevio = entrada.substring(0, urlMatch.range.first).trim()
            procesarLinkGoogleMaps(urlExtraida, nombrePrevio)
        } else {
            buscarDireccionEnMapa(entrada)
        }
    }

    private fun procesarLinkGoogleMaps(urlInicial: String, nombreSugerido: String) {
        Toast.makeText(requireContext(), "Leyendo ubicación del enlace...", Toast.LENGTH_SHORT).show()

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                var urlFinal = urlInicial
                repeat(5) {
                    val conn = (URL(urlFinal).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        setRequestProperty("User-Agent", "Mozilla/5.0")
                        connectTimeout = 8000
                        readTimeout = 8000
                    }
                    val code = conn.responseCode
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (code in 300..399 && location != null) {
                        urlFinal = URL(URL(urlFinal), location).toString()
                    } else {
                        return@repeat
                    }
                }

                val matchPin = Regex("!3d(-?\\d+\\.\\d+)!4d(-?\\d+\\.\\d+)").find(urlFinal)
                val matchArroba = Regex("@(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)").find(urlFinal)
                val matchQuery = Regex("[?&](?:q|ll|query)=(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)").find(urlFinal)

                val coords = when {
                    matchPin != null -> Pair(matchPin.groupValues[1].toDouble(), matchPin.groupValues[2].toDouble())
                    matchArroba != null -> Pair(matchArroba.groupValues[1].toDouble(), matchArroba.groupValues[2].toDouble())
                    matchQuery != null -> Pair(matchQuery.groupValues[1].toDouble(), matchQuery.groupValues[2].toDouble())
                    else -> null
                }

                val nombreLugar = nombreSugerido.ifBlank {
                    val matchPlace = Regex("/place/([^/@?]+)").find(urlFinal)
                    if (matchPlace != null) {
                        URLDecoder.decode(matchPlace.groupValues[1].replace("+", " "), "UTF-8")
                    } else {
                        "Taller desde Google Maps"
                    }
                }

                withContext(Dispatchers.Main) {
                    if (coords != null) {
                        val destino = GeoPoint(coords.first, coords.second)
                        puntoSeleccionado = LugarAutomotriz(
                            id = "gmaps_${System.currentTimeMillis()}",
                            nombre = nombreLugar,
                            categoria = "Taller",
                            lat = coords.first,
                            lng = coords.second
                        )
                        binding.mapView.controller.animateTo(destino, 17.0, 800L)
                        dibujarMarcadores()
                        mostrarDialogoGuardarFavorito(destino)
                    } else {
                        Toast.makeText(
                            requireContext(),
                            "No se pudieron leer las coordenadas de ese enlace",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Error al procesar el enlace de Maps", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun buscarDireccionEnMapa(consulta: String) {
        binding.tvEstadoPanel.visibility = View.VISIBLE
        binding.tvEstadoPanel.text = "Buscando \"$consulta\"..."

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val resultadosMapa = mutableListOf<LugarAutomotriz>()
            try {
                val delta = 0.25
                val viewbox = "${ubicacionActual.longitude - delta},${ubicacionActual.latitude + delta}," +
                        "${ubicacionActual.longitude + delta},${ubicacionActual.latitude - delta}"
                val encoded = URLEncoder.encode(consulta, "UTF-8")
                val url = URL(
                    "https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=8&viewbox=$viewbox&bounded=0"
                )

                val conn = (url.openConnection() as HttpURLConnection).apply {
                    setRequestProperty("User-Agent", requireContext().packageName)
                    connectTimeout = 8000
                    readTimeout = 8000
                }

                val jsonArray = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
                conn.disconnect()

                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val lat = obj.optDouble("lat", 0.0)
                    val lon = obj.optDouble("lon", 0.0)
                    val nombreCorto = obj.optString("name").ifBlank {
                        obj.optString("display_name").substringBefore(",")
                    }
                    val tipo = obj.optString("type").replaceFirstChar { it.uppercase() }

                    val dist = FloatArray(1)
                    Location.distanceBetween(ubicacionActual.latitude, ubicacionActual.longitude, lat, lon, dist)

                    resultadosMapa.add(
                        LugarAutomotriz(
                            id = "nom_${obj.optLong("place_id", System.currentTimeMillis() + i)}",
                            nombre = nombreCorto,
                            categoria = tipo.ifBlank { "Ubicación" },
                            lat = lat,
                            lng = lon,
                            distanciaMetros = dist[0].toInt()
                        )
                    )
                }
            } catch (_: Exception) {
            }

            if (resultadosMapa.isEmpty()) {
                try {
                    @Suppress("DEPRECATION")
                    val dirs = Geocoder(requireContext(), Locale.getDefault()).getFromLocationName(consulta, 3)
                    dirs?.forEachIndexed { idx, dir ->
                        val dist = FloatArray(1)
                        Location.distanceBetween(
                            ubicacionActual.latitude, ubicacionActual.longitude,
                            dir.latitude, dir.longitude, dist
                        )
                        resultadosMapa.add(
                            LugarAutomotriz(
                                id = "geo_${System.currentTimeMillis()}_$idx",
                                nombre = dir.featureName ?: consulta,
                                categoria = "Dirección",
                                lat = dir.latitude,
                                lng = dir.longitude,
                                distanciaMetros = dist[0].toInt()
                            )
                        )
                    }
                } catch (_: Exception) {
                }
            }

            withContext(Dispatchers.Main) {
                if (resultadosMapa.isNotEmpty()) {
                    val ordenados = resultadosMapa.sortedBy { it.distanciaMetros }
                    val primero = ordenados.first()
                    val destino = GeoPoint(primero.lat, primero.lng)

                    puntoSeleccionado = primero
                    listaCercanos = ordenados
                    filtroCategoria = "Todos"
                    pestanaFavoritosActiva = false

                    actualizarEstiloPestanas()
                    actualizarEstiloFiltros(binding.btnFiltroTodos)
                    binding.mapView.controller.animateTo(destino, 16.0, 800L)
                    dibujarMarcadores()
                    actualizarVistaLista()

                    binding.btnVerPanelMapa.visibility = View.GONE
                    binding.panelInferiorMapa.visibility = View.VISIBLE
                } else {
                    binding.tvEstadoPanel.visibility = View.GONE
                    Toast.makeText(requireContext(), "No se encontraron resultados para \"$consulta\"", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun buscarLugaresCercanos(centro: GeoPoint) {
        binding.tvEstadoPanel.visibility = View.VISIBLE
        binding.tvEstadoPanel.text = "Buscando talleres, refaccionarias y gasolineras..."

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val encontrados = mutableListOf<LugarAutomotriz>()
            try {
                val queryOverpass = """
                    [out:json][timeout:12];
                    (
                      node["shop"="car_repair"](around:3000,${centro.latitude},${centro.longitude});
                      node["shop"="car_parts"](around:3000,${centro.latitude},${centro.longitude});
                      node["amenity"="fuel"](around:3000,${centro.latitude},${centro.longitude});
                    );
                    out body 25;
                """.trimIndent()

                val url = URL("https://overpass-api.de/api/interpreter?data=" + URLEncoder.encode(queryOverpass, "UTF-8"))
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val respuesta = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val elements = JSONObject(respuesta).optJSONArray("elements") ?: JSONArray()
                for (i in 0 until elements.length()) {
                    val obj = elements.getJSONObject(i)
                    val lat = obj.optDouble("lat", 0.0)
                    val lon = obj.optDouble("lon", 0.0)
                    val tags = obj.optJSONObject("tags") ?: continue

                    val categoria = when {
                        tags.optString("shop") == "car_parts" -> "Refaccionaria"
                        tags.optString("amenity") == "fuel" -> "Gasolinera"
                        else -> "Taller"
                    }
                    val nombre = tags.optString("name").ifBlank { "$categoria cercano" }
                    val dist = FloatArray(1)
                    Location.distanceBetween(centro.latitude, centro.longitude, lat, lon, dist)

                    encontrados.add(
                        LugarAutomotriz(
                            id = obj.optLong("id").toString(),
                            nombre = nombre,
                            categoria = categoria,
                            lat = lat,
                            lng = lon,
                            distanciaMetros = dist[0].toInt()
                        )
                    )
                }
            } catch (_: Exception) {
            }

            withContext(Dispatchers.Main) {
                listaCercanos = encontrados.sortedBy { it.distanciaMetros }
                dibujarMarcadores()
                actualizarVistaLista()
            }
        }
    }

    private fun dibujarMarcadores() {
        val map = binding.mapView
        map.overlays.clear()

        mapEventsOverlay?.let { map.overlays.add(it) }
        myLocationOverlay?.let { map.overlays.add(it) }

        listaCercanos.forEach { lugar ->
            val marker = Marker(map).apply {
                position = GeoPoint(lugar.lat, lugar.lng)
                title = lugar.nombre
                snippet = "${lugar.categoria} • ${lugar.distanciaMetros} m"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            map.overlays.add(marker)
        }

        listaFavoritos.forEach { fav ->
            val marker = Marker(map).apply {
                position = GeoPoint(fav.lat, fav.lng)
                title = "★ ${fav.nombre}"
                snippet = fav.categoria
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            map.overlays.add(marker)
        }

        puntoSeleccionado?.let { sel ->
            val marker = Marker(map).apply {
                position = GeoPoint(sel.lat, sel.lng)
                title = sel.nombre
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            map.overlays.add(marker)
        }

        map.invalidate()
    }

    private fun actualizarVistaLista() {
        if (!pestanaFavoritosActiva) {
            val filtrados = if (filtroCategoria == "Todos") {
                listaCercanos
            } else {
                listaCercanos.filter { it.categoria == filtroCategoria }
            }
            adapter.actualizar(filtrados)
            if (filtrados.isEmpty()) {
                binding.tvEstadoPanel.visibility = View.VISIBLE
                binding.tvEstadoPanel.text = "No se encontraron locales cercanos. Pega un link de Google Maps arriba o mantén presionado el mapa."
            } else {
                binding.tvEstadoPanel.visibility = View.GONE
            }
        } else {
            adapter.actualizar(listaFavoritos)
            if (listaFavoritos.isEmpty()) {
                binding.tvEstadoPanel.visibility = View.VISIBLE
                binding.tvEstadoPanel.text = "Aún no tienes locales favoritos. Pega un enlace de Google Maps arriba o toca el botón verde."
            } else {
                binding.tvEstadoPanel.visibility = View.GONE
            }
        }
    }

    private fun mostrarDialogoGuardarFavorito(punto: GeoPoint) {
        val etNombre = EditText(requireContext()).apply {
            hint = "Nombre del taller o refaccionaria"
            setText(puntoSeleccionado?.nombre?.takeUnless { it == "Punto marcado en mapa" }.orEmpty())
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Guardar en Favoritos")
            .setView(etNombre)
            .setPositiveButton("Guardar") { _, _ ->
                val nombre = etNombre.text.toString().trim().ifEmpty { "Taller Favorito" }
                val nuevo = LugarAutomotriz(
                    id = "fav_${System.currentTimeMillis()}",
                    nombre = nombre,
                    categoria = "Taller",
                    lat = punto.latitude,
                    lng = punto.longitude
                )
                listaFavoritos.add(0, nuevo)
                guardarFavoritosLocales()
                dibujarMarcadores()
                actualizarVistaLista()
                Toast.makeText(requireContext(), "Guardado en Favoritos", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun alternarFavorito(lugar: LugarAutomotriz) {
        val existente = listaFavoritos.indexOfFirst { it.id == lugar.id || it.nombre == lugar.nombre }
        if (existente >= 0) {
            listaFavoritos.removeAt(existente)
            Toast.makeText(requireContext(), "Eliminado de Favoritos", Toast.LENGTH_SHORT).show()
        } else {
            listaFavoritos.add(0, lugar)
            Toast.makeText(requireContext(), "Agregado a Favoritos", Toast.LENGTH_SHORT).show()
        }
        guardarFavoritosLocales()
        dibujarMarcadores()
        actualizarVistaLista()
    }

    private fun abrirNavegacionExterna(lugar: LugarAutomotriz) {
        val opciones = arrayOf("Abrir en Google Maps", "Abrir en Waze")
        AlertDialog.Builder(requireContext())
            .setTitle(lugar.nombre)
            .setItems(opciones) { _, seleccion ->
                val uri = if (seleccion == 0) {
                    Uri.parse("https://www.google.com/maps/search/?api=1&query=${lugar.lat},${lugar.lng}")
                } else {
                    Uri.parse("https://waze.com/ul?ll=${lugar.lat},${lugar.lng}&navigate=yes")
                }
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            }
            .show()
    }

    private fun guardarFavoritosLocales() {
        val prefs = requireContext().getSharedPreferences("mapa_favoritos_prefs", Context.MODE_PRIVATE)
        val array = JSONArray()
        listaFavoritos.forEach {
            val obj = JSONObject().apply {
                put("id", it.id)
                put("nombre", it.nombre)
                put("categoria", it.categoria)
                put("lat", it.lat)
                put("lng", it.lng)
            }
            array.put(obj)
        }
        prefs.edit().putString("favoritos_json", array.toString()).apply()
    }

    private fun cargarFavoritosLocales() {
        val prefs = requireContext().getSharedPreferences("mapa_favoritos_prefs", Context.MODE_PRIVATE)
        val raw = prefs.getString("favoritos_json", null) ?: return
        try {
            val array = JSONArray(raw)
            listaFavoritos.clear()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                listaFavoritos.add(
                    LugarAutomotriz(
                        id = obj.getString("id"),
                        nombre = obj.getString("nombre"),
                        categoria = obj.getString("categoria"),
                        lat = obj.getDouble("lat"),
                        lng = obj.getDouble("lng")
                    )
                )
            }
        } catch (_: Exception) {
        }
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        binding.mapView.onPause()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        myLocationOverlay?.disableMyLocation()
        binding.mapView.onDetach()
        _binding = null
    }

    private class LugarMapaAdapter(
        private val esFavorito: (LugarAutomotriz) -> Boolean,
        private val onItemClick: (LugarAutomotriz) -> Unit,
        private val onFavoritoClick: (LugarAutomotriz) -> Unit,
        private val onRutaClick: (LugarAutomotriz) -> Unit
    ) : RecyclerView.Adapter<LugarMapaAdapter.ViewHolder>() {

        private var items: List<LugarAutomotriz> = emptyList()

        fun actualizar(nuevaLista: List<LugarAutomotriz>) {
            items = nuevaLista
            notifyDataSetChanged()
        }

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val ivTipo: ImageView = view.findViewById(R.id.ivTipoLugar)
            val tvNombre: TextView = view.findViewById(R.id.tvNombreLugar)
            val tvDetalle: TextView = view.findViewById(R.id.tvDetalleLugar)
            val btnFav: ImageButton = view.findViewById(R.id.btnAccionFavorito)
            val btnRuta: ImageButton = view.findViewById(R.id.btnIrRuta)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_lugar_mapa, parent, false)
            return ViewHolder(v)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.tvNombre.text = item.nombre
            holder.tvDetalle.text = if (item.distanciaMetros > 0) {
                "${item.categoria} • A ${item.distanciaMetros} m"
            } else {
                "${item.categoria} • Guardado"
            }

            val icono = when (item.categoria) {
                "Gasolinera" -> R.drawable.ic_gas
                "Refaccionaria" -> R.drawable.ic_motor
                else -> R.drawable.ic_taller
            }
            holder.ivTipo.setImageResource(icono)

            val guardado = esFavorito(item)
            holder.btnFav.setImageResource(if (guardado) R.drawable.ic_borrar else R.drawable.ic_s_guar)

            holder.itemView.setOnClickListener { onItemClick(item) }
            holder.btnFav.setOnClickListener { onFavoritoClick(item) }
            holder.btnRuta.setOnClickListener { onRutaClick(item) }
        }

        override fun getItemCount(): Int = items.size
    }
}