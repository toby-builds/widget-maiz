package com.tobybuilds.widgetmaiz

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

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
        dejarPasarBarras()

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

    // Con targetSdk 35 la pantalla se dibuja de borde a borde: sin esto el titulo
    // queda debajo de la barra de estado.
    private fun dejarPasarBarras() {
        val raiz = findViewById<View>(R.id.raiz)
        val base = intArrayOf(raiz.paddingLeft, raiz.paddingTop, raiz.paddingRight, raiz.paddingBottom)
        ViewCompat.setOnApplyWindowInsetsListener(raiz) { vista, insets ->
            val barras = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            vista.setPadding(
                base[0] + barras.left,
                base[1] + barras.top,
                base[2] + barras.right,
                base[3] + barras.bottom
            )
            insets
        }
        ViewCompat.requestApplyInsets(raiz)
    }

    private fun prepararCiudad() {
        val campo = findViewById<EditText>(R.id.campo_ciudad)
        val estado = findViewById<TextView>(R.id.texto_estado_clima)
        val lista = findViewById<LinearLayout>(R.id.lista_ciudades)
        campo.setText(preferencias.climaCiudad)
        estado.text = preferencias.climaTexto.ifEmpty {
            getString(R.string.clima_sin_datos)
        }

        findViewById<Button>(R.id.boton_guardar_ciudad).setOnClickListener {
            // Si en el campo ya dice "Bogota, Colombia", se busca solo "Bogota".
            val consulta = campo.text.toString().substringBefore(",").trim()
            lista.removeAllViews()
            if (consulta.isEmpty()) {
                estado.text = getString(R.string.ciudad_no_encontrada)
                return@setOnClickListener
            }
            estado.text = getString(R.string.buscando_ciudad)
            Thread {
                val ciudades = ClienteClima.geocodificarVarias(consulta)
                runOnUiThread {
                    when {
                        ciudades.isEmpty() -> estado.text = getString(R.string.ciudad_no_encontrada)
                        ciudades.size == 1 -> guardarCiudad(ciudades.first(), campo, estado)
                        else -> {
                            estado.text = getString(R.string.ciudad_varias, ciudades.size)
                            ciudades.forEach { ciudad ->
                                val boton = Button(this).apply {
                                    text = if (ciudad.ubicacion.isEmpty()) {
                                        ciudad.nombre
                                    } else {
                                        ciudad.nombre + " · " + ciudad.ubicacion
                                    }
                                    isAllCaps = false
                                    setOnClickListener {
                                        lista.removeAllViews()
                                        guardarCiudad(ciudad, campo, estado)
                                    }
                                }
                                lista.addView(boton)
                            }
                        }
                    }
                }
            }.start()
        }
    }

    private fun guardarCiudad(
        ciudad: ClienteClima.Ciudad,
        campo: EditText,
        estado: TextView
    ) {
        preferencias.climaCiudad = ciudad.etiqueta
        preferencias.climaLatitud = ciudad.latitud
        preferencias.climaLongitud = ciudad.longitud
        // El clima que habia era de la ciudad anterior: se borra, para que el widget
        // no enseñe dos ciudades a la vez mientras llega el dato nuevo.
        preferencias.climaTexto = ""
        preferencias.climaTemperatura = 0
        preferencias.climaEstado = ""
        preferencias.climaMaxima = 0
        preferencias.climaMinima = 0
        preferencias.climaEmoji = ""
        preferencias.climaActualizado = 0L
        campo.setText(ciudad.etiqueta)
        estado.text = getString(R.string.ciudad_guardada, ciudad.etiqueta)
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

    private fun probarInflado() {
        val texto = findViewById<TextView>(R.id.texto_autodiagnostico)
        val mensaje = try {
            val vistas = RemoteViews(packageName, R.layout.widget_mosaico)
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
