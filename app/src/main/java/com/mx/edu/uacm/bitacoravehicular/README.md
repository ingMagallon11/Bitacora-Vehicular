# Bitácora Vehicular

Aplicación móvil nativa para Android diseñada para gestionar el historial de mantenimiento, control de odómetro, documentación de seguro y respaldo en la nube de uno o varios vehículos bajo una arquitectura **offline-first**.

---

## Características principales

* **Garaje multivehículo:** Registro y administración independiente de múltiples automóviles con fotografía personalizada, placas, VIN, tipo de combustible, aceite recomendado e intervalos de mantenimiento.
* **Control de servicios y gastos:** Registro, consulta, edición y eliminación de mantenimientos por categoría (*Motor, Frenos, Transmisión, Suspensión, Verificación, etc.*) con actualización automática del kilometraje actual y cálculo de inversión acumulada.
* **Gestión de póliza de seguro:** Almacenamiento de aseguradora, número de póliza, vigencia y acceso directo de marcación rápida a la línea de siniestros.
* **Exportación profesional a PDF:** Generación nativa de reportes (`PdfDocument`) con ficha técnica del vehículo, datos de seguro, resumen financiero e historial paginado de servicios, listo para compartir mediante `FileProvider`.
* **Sincronización y respaldo en la nube:** Autenticación con correo y contraseña mediante **Firebase Authentication** y sincronización en tiempo real con **Cloud Firestore**, manteniendo soporte completo para operar en **modo local sin conexión**.

---

## Stack tecnológico

* **Lenguaje:** Kotlin
* **Interfaz de usuario:** XML, Material Components, ViewBinding, RecyclerView y animación personalizada en Canvas (`SplashLogoView`).
* **Persistencia local:** Room Database (`2.8.4`) con procesamiento de anotaciones KSP y corrutinas (`Dispatchers.IO`).
* **Servicios en la nube:** Firebase Authentication y Cloud Firestore (`usuarios/{uid}/vehiculos` y `usuarios/{uid}/servicios`).
* **Generación de documentos:** API nativa `android.graphics.pdf.PdfDocument` + `androidx.core.content.FileProvider`.
* **Sistema de compilación:** Gradle Version Catalog (`libs.versions.toml`) con Android Gradle Plugin `9.3.3`.

---

## Estructura del proyecto

```text
app/src/main/java/com/mx/edu/uacm/bitacoravehicular/
├── data/
│   ├── AppDatabase.kt            # Base de datos Room para servicios
│   ├── ServicioDao.kt            # Operaciones CRUD de mantenimientos
│   ├── ServicioEntity.kt         # Entidad de servicio vehicular
│   ├── VehiculoDatabase.kt       # Base de datos Room para el garaje
│   ├── VehiculoDao.kt            # Operaciones CRUD de vehículos
│   ├── VehiculoEntity.kt         # Entidad de vehículo y póliza
│   ├── VehiculoActivoHelper.kt   # Gestión del vehículo seleccionado y fotos
│   ├── BitacoraPdfHelper.kt      # Generador y compartidor de reportes PDF
│   └── FirebaseSyncHelper.kt     # Respaldo, restauración y sync en Firestore
├── ui/
│   ├── inicio/                   # Resumen del vehículo activo y próximo servicio
│   ├── servicios/                # Alta, consulta y edición de mantenimientos
│   ├── mapa/                     # Ubicación y puntos de interés
│   └── perfil/                   # Garaje, seguro, exportación PDF y nube
├── LoginActivity.kt              # Inicio de sesión, registro y modo local
├── MainActivity.kt               # Navegación principal por fragmentos
└── SplashActivity.kt             # Pantalla de bienvenida animada