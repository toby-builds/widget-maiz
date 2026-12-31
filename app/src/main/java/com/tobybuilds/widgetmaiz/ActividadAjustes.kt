package com.tobybuilds.widgetmaiz

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class ActividadAjustes : Activity() {

    private lateinit var preferencias: PreferenciasWidgetMaiz
    private lateinit var estadoPermisos: TextView

    private val permisosRequeridos = arrayOf(
        ConstantesWidgetMaiz.PERMISO_LEER_EVENTOS,
        ConstantesWidgetMaiz.PERMISO_ESCRIBIR_EVENTOS,
        ConstantesWidgetMaiz.PERMISO_LEER_RECORDATORIOS,
        ConstantesWidgetMaiz.PERMISO_ESCRIBIR_RECORDATORIOS
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.actividad_ajustes)

        preferencias = PreferenciasWidgetMaiz(this)
        estadoPermisos = findViewById(R.id.texto_estado_permisos)

        val botonPermisos = findViewById<Button>(R.id.boton_solicitar_permisos)
        botonPermisos.setOnClickListener {
            ActivityCompat.requestPermissions(this, permisosRequeridos, 1001)
        }

        val grupoTema = findViewById<RadioGroup>(R.id.grupo_tema)
        when (preferencias.tema) {
            ConstantesWidgetMaiz.TEMA_CLARO -> grupoTema.check(R.id.opcion_tema_claro)
            ConstantesWidgetMaiz.TEMA_OSCURO -> grupoTema.check(R.id.opcion_tema_oscuro)
            else -> grupoTema.check(R.id.opcion_tema_automatico)
        }
        grupoTema.setOnCheckedChangeListener { _, idSeleccionado ->
            preferencias.tema = when (idSeleccionado) {
                R.id.opcion_tema_claro -> ConstantesWidgetMaiz.TEMA_CLARO
                R.id.opcion_tema_oscuro -> ConstantesWidgetMaiz.TEMA_OSCURO
                else -> ConstantesWidgetMaiz.TEMA_AUTOMATICO
            }
            notificarCambioDatos()
        }

        val grupoTamano = findViewById<RadioGroup>(R.id.grupo_tamano)
        when (preferencias.tamanoTexto) {
            ConstantesWidgetMaiz.TAMANO_GRANDE -> grupoTamano.check(R.id.opcion_tamano_grande)
            else -> grupoTamano.check(R.id.opcion_tamano_normal)
        }
        grupoTamano.setOnCheckedChangeListener { _, idSeleccionado ->
            preferencias.tamanoTexto = when (idSeleccionado) {
                R.id.opcion_tamano_grande -> ConstantesWidgetMaiz.TAMANO_GRANDE
                else -> ConstantesWidgetMaiz.TAMANO_NORMAL
            }
            notificarCambioDatos()
        }

        actualizarTextoPermisos()
        probarInflado()
        prepararCiudad()
    }

    override fun onResume() {
        super.onResume()
        actualizarTextoPermisos()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        actualizarTextoPermisos()
        notificarCambioDatos()
    }

    private fun prepararCiudad() {
        val campo = findViewById<EditText>(R.id.campo_ciudad)
        val estado = findViewById<TextView>(R.id.texto_estado_clima)
        campo.setText(preferencias.climaCiudad)
        estado.text = preferencias.climaTexto.ifEmpty {
            getString(R.string.clima_sin_datos)
        }

        findViewById<Button>(R.id.boton_guardar_ciudad).setOnClickListener {
            val nombre = campo.text.toString().trim()
            if (nombre.isEmpty()) {
                estado.text = getString(R.string.ciudad_no_encontrada)
                return@setOnClickListener
            }
            estado.text = getString(R.string.ciudad_sin_internet)
            Thread {
                val ciudad = ClienteClima.geocodificar(nombre)
                runOnUiThread {
                    if (ciudad == null) {
                        estado.text = getString(R.string.ciudad_no_encontrada)
                    } else {
                        preferencias.climaCiudad = ciudad.nombre
                        preferencias.climaLatitud = ciudad.latitud
                        preferencias.climaLongitud = ciudad.longitud
                        preferencias.climaActualizado = 0L
                        estado.text = getString(R.string.ciudad_guardada, ciudad.nombre)
                        Thread {
                            ClienteClima.actualizarSiToca(this, forzar = true)
                            runOnUiThread {
                                if (preferencias.climaTexto.isNotEmpty()) {
                                    estado.text = preferencias.climaTexto
                                }
                                notificarCambioDatos()
                            }
                        }.start()
                    }
                }
            }.start()
        }
    }

    private fun probarInflado() {
        val texto = findViewById<TextView>(R.id.texto_autodiagnostico)
        val mensaje = try {
            val vistas = RemoteViews(packageName, R.layout.widget_panel)
            vistas.apply(this, FrameLayout(this))
            "Widget OK: el layout se pinta sin errores."
        } catch (t: Throwable) {
            Log.e("WidgetMaiz", "Error al pintar el widget", t)
            "ERROR al pintar el widget: " + t.javaClass.simpleName + ": " + t.message
        }
        Log.i("WidgetMaiz", mensaje)
        texto.text = mensaje
    }

    private fun actualizarTextoPermisos() {
        val concedido = getString(R.string.estado_concedido)
        val denegado = getString(R.string.estado_falta)

        val leerEventos = if (estaConcedido(ConstantesWidgetMaiz.PERMISO_LEER_EVENTOS)) concedido else denegado
        val escribirEventos = if (estaConcedido(ConstantesWidgetMaiz.PERMISO_ESCRIBIR_EVENTOS)) concedido else denegado
        val leerRec = if (estaConcedido(ConstantesWidgetMaiz.PERMISO_LEER_RECORDATORIOS)) concedido else denegado
        val escribirRec = if (estaConcedido(ConstantesWidgetMaiz.PERMISO_ESCRIBIR_RECORDATORIOS)) concedido else denegado

        estadoPermisos.text = getString(
            R.string.resumen_permisos,
            leerEventos,
            escribirEventos,
            leerRec,
            escribirRec
        )
    }

    private fun estaConcedido(permiso: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permiso) == PackageManager.PERMISSION_GRANTED
    }

    private fun notificarCambioDatos() {
        val intent = Intent(this, ProveedorWidgetMaiz::class.java).apply {
            action = ConstantesWidgetMaiz.ACCION_DATOS
        }
        sendBroadcast(intent)
    }
}
