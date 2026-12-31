package com.tobybuilds.widgetmaiz

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Ajustes del widget que gira: cada cuanto cambia de cara y de que albumes salen
 * las fotos. Nada por cara: se escogen los albumes una vez y las fotos van solas.
 */
class ActividadAjustesGira : Activity() {

    private lateinit var preferencias: PreferenciasGira
    private val casillas = HashMap<String, CheckBox>()

    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        preferencias = PreferenciasGira(this)
        setContentView(construirPantalla())
        pedirPermisoFotos()
    }

    private fun construirPantalla(): ViewGroup {
        val scroll = ScrollView(this)
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        scroll.addView(raiz)

        raiz.addView(titulo("Widget Maíz — gira"))

        raiz.addView(rotulo("Cambio de cara"))
        val grupo = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val opciones = listOf(
            ConstantesGira.MODO_DESBLOQUEO to "Al desbloquear el teléfono",
            ConstantesGira.MODO_HORA to "Cada hora",
            ConstantesGira.MODO_TOQUE to "Solo al tocarlo"
        )
        opciones.forEach { (valor, texto) ->
            val boton = RadioButton(this).apply {
                id = ViewGroup.generateViewId()
                text = texto
                tag = valor
                isChecked = preferencias.modo == valor
            }
            grupo.addView(boton)
        }
        grupo.setOnCheckedChangeListener { _, id ->
            val elegido = grupo.findViewById<RadioButton>(id)?.tag as? String
            if (elegido != null) {
                preferencias.modo = elegido
                ProveedorWidgetGira.programarAlarma(this)
                ActualizadorGira.actualizarTodos(this)
            }
        }
        raiz.addView(grupo)

        raiz.addView(rotulo("Álbumes de los que salen las fotos"))
        raiz.addView(
            TextView(this).apply {
                text = "Las fotos se van colocando solas y no se repiten hasta que salgan todas."
                textSize = 13f
                setPadding(0, 0, 0, dp(8))
            }
        )
        val albumes = FotosAlbum.albumes(this)
        if (albumes.isEmpty()) {
            raiz.addView(
                TextView(this).apply {
                    text = "No se ven álbumes todavía. Hay que dar permiso a las fotos."
                    textSize = 13f
                }
            )
        }
        albumes.forEach { album ->
            val casilla = CheckBox(this).apply {
                text = album.nombre + " (" + album.cuantas + ")"
                isChecked = preferencias.albumes.contains(album.id)
                setOnCheckedChangeListener { _, _ -> guardarAlbumes() }
            }
            casillas[album.id] = casilla
            raiz.addView(casilla)
        }

        raiz.addView(
            Button(this).apply {
                text = "Ver el widget ahora"
                setOnClickListener {
                    preferencias.cara = ConstantesGira.CARA_AGENDA
                    ActualizadorGira.actualizarTodos(this@ActividadAjustesGira)
                }
            }
        )
        return scroll
    }

    private fun guardarAlbumes() {
        val elegidos = casillas.filterValues { it.isChecked }.keys
        preferencias.albumes = elegidos
        ActualizadorGira.actualizarTodos(this)
    }

    private fun pedirPermisoFotos() {
        val permiso = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (ContextCompat.checkSelfPermission(this, permiso) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(permiso), 2001)
        }
    }

    private fun titulo(texto: String): TextView = TextView(this).apply {
        text = texto
        textSize = 20f
        setPadding(0, 0, 0, dp(12))
    }

    private fun rotulo(texto: String): TextView = TextView(this).apply {
        text = texto
        textSize = 15f
        setPadding(0, dp(14), 0, dp(6))
    }

    private fun dp(valor: Int): Int = (valor * resources.displayMetrics.density).toInt()
}
