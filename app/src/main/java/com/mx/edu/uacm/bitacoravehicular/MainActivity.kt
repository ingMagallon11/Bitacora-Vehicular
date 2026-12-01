package com.mx.edu.uacm.bitacoravehicular

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mx.edu.uacm.bitacoravehicular.ui.inicio.InicioFragment
import com.mx.edu.uacm.bitacoravehicular.ui.mapa.MapaFragment
import com.mx.edu.uacm.bitacoravehicular.ui.perfil.PerfilFragment
import com.mx.edu.uacm.bitacoravehicular.ui.servicios.ServiciosFragment
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val bottomNavigation =
            findViewById<BottomNavigationView>(R.id.bottomNavigation)

        // Pantalla inicial
        supportFragmentManager.beginTransaction()
            .replace(R.id.contenedorFragment, InicioFragment())
            .commit()

        bottomNavigation.setOnItemSelectedListener { item ->

            when (item.itemId) {

                R.id.nav_inicio -> {
                    supportFragmentManager.beginTransaction()
                        .replace(R.id.contenedorFragment, InicioFragment())
                        .commit()
                    true
                }

                R.id.nav_servicios -> {
                    supportFragmentManager.beginTransaction()
                        .replace(R.id.contenedorFragment, ServiciosFragment())
                        .commit()
                    true
                }

                R.id.nav_mapa -> {
                    supportFragmentManager.beginTransaction()
                        .replace(R.id.contenedorFragment, MapaFragment())
                        .commit()
                    true
                }

                R.id.nav_perfil -> {
                    supportFragmentManager.beginTransaction()
                        .replace(R.id.contenedorFragment, PerfilFragment())
                        .commit()
                    true
                }

                else -> false
            }
        }
    }
}