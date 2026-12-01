package com.mx.edu.uacm.bitacoravehicular

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import com.mx.edu.uacm.bitacoravehicular.data.FirebaseSyncHelper
import com.mx.edu.uacm.bitacoravehicular.databinding.ActivityLoginBinding
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = FirebaseAuth.getInstance()

        val forzarPantalla = intent.getBooleanExtra("forzar_login", false)
        if (auth.currentUser != null && !forzarPantalla) {
            irAMainActivity()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnIniciarSesion.setOnClickListener {
            autenticar(crearCuenta = false)
        }

        binding.btnRegistrarCuenta.setOnClickListener {
            autenticar(crearCuenta = true)
        }

        binding.btnContinuarSinCuenta.setOnClickListener {
            irAMainActivity()
        }
    }

    private fun autenticar(crearCuenta: Boolean) {
        val correo = binding.etCorreoLogin.text.toString().trim()
        val password = binding.etPasswordLogin.text.toString().trim()

        if (correo.isEmpty() || password.length < 6) {
            Toast.makeText(this, "Ingresa un correo válido y contraseña de al menos 6 caracteres", Toast.LENGTH_SHORT).show()
            return
        }

        bloquearBotones(true)

        val tarea = if (crearCuenta) {
            auth.createUserWithEmailAndPassword(correo, password)
        } else {
            auth.signInWithEmailAndPassword(correo, password)
        }

        tarea.addOnSuccessListener {
            lifecycleScope.launch {
                if (crearCuenta) {
                    FirebaseSyncHelper.respaldarTodoEnNube(this@LoginActivity)
                } else {
                    FirebaseSyncHelper.restaurarDesdeNube(this@LoginActivity)
                }
                Toast.makeText(this@LoginActivity, "Bienvenido ${auth.currentUser?.email}", Toast.LENGTH_SHORT).show()
                irAMainActivity()
            }
        }.addOnFailureListener { error ->
            bloquearBotones(false)
            Toast.makeText(this, "Error: ${error.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun bloquearBotones(cargando: Boolean) {
        binding.btnIniciarSesion.isEnabled = !cargando
        binding.btnRegistrarCuenta.isEnabled = !cargando
    }

    private fun irAMainActivity() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}