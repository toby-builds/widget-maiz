package com.tobybuilds.widgetmaiz

import android.app.Activity
import android.content.res.Configuration
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

/**
 * Solo para las pruebas. Pinta el widget de verdad (las mismas RemoteViews, los
 * mismos layouts y la misma cuenta de filas) a los tamaños que da el lanzador,
 * para poder capturar la pantalla en el emulador antes de publicar el APK.
 * Vive en src/debug, asi que no entra en el APK de release.
 */
class ActividadCaptura : Activity() {

    private val clima = "Santa Rita, Zulia · 32° Despejado 33°/27°"

    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        setContentView(R.layout.actividad_captura)

        val configuracion = Configuration(resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                Configuration.UI_MODE_NIGHT_YES
        }
        val contexto = createConfigurationContext(configuracion)

        val contenedor = findViewById<LinearLayout>(R.id.contenedor)
        val tamanos = listOf(
            Triple(328, 330, "cuatro por cuatro (el de Toby)"),
            Triple(328, 220, "cuatro por dos"),
            Triple(600, 330, "ancho: dos columnas")
        )
        for ((ancho, alto, etiqueta) in tamanos) {
            contenedor.addView(TextView(contexto).apply {
                text = etiqueta + " · " + ancho + " x " + alto + " dp"
                setTextColor(0xFFFFC46B.toInt())
                textSize = 12f
                setPadding(0, dp(14), 0, dp(4))
            })
            val datos = datosDePrueba()
            val limites = ActualizadorWidgetMaiz.calcularLimites(contexto, ancho, alto, datos, clima)
            val vistas = ActualizadorWidgetMaiz.construirVistas(
                contexto,
                datos,
                PreferenciasWidgetMaiz(contexto),
                limites,
                clima
            )
            val caja = FrameLayout(contexto)
            contenedor.addView(caja, LinearLayout.LayoutParams(dp(ancho), dp(alto)))
            val vista = vistas.apply(contexto, caja)
            caja.addView(
                vista,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
    }

    private fun dp(valor: Int): Int = (valor * resources.displayMetrics.density).toInt()

    private fun enMinutos(minutos: Long): Long = System.currentTimeMillis() + minutos * 60_000L

    private fun datosDePrueba(): DatosWidgetMaiz {
        val eventos = listOf(
            Triple("Fútbol · 🔵⚪🐦 Brighton & Hove Albion", "🏴⚽🇬🇧", 90L),
            Triple("Fútbol · 🔴⚪ Rayo Vallecano vs Getafe", "🏴⚽🇪🇸", 120L),
            Triple("Fútbol · 🔴⚪ Liverpool vs Bournemouth", "🏴⚽🇬🇧", 180L),
            Triple("Fútbol · ⚫⚪ Real Madrid vs Sevilla", "🏴⚽🇪🇸", 240L),
            Triple("Fútbol · 🔵🔴 Barcelona vs Atlético", "🏴⚽🇪🇸", 300L)
        ).mapIndexed { indice, (titulo, emojis, minutos) ->
            val inicio = enMinutos(minutos)
            EventoWidgetMaiz(
                id = (indice + 1).toLong(),
                titulo = titulo,
                inicio = inicio,
                fin = inicio + 90L * 60_000L,
                todoElDia = false,
                color = 0xFFE53935.toInt(),
                categoria = "Fútbol",
                emojis = emojis,
                terminado = false,
                lugar = ""
            )
        }
        val recordatorios = listOf(
            Triple("📱💳 Pagar línea nueva Movistar: 5.000 Bs", 40L, 0),
            Triple("🍑🌸 Irme a bañar", 70L, 0),
            Triple("💊 Noche: losartán, colesterol y crema", 120L, 0),
            Triple("🕯️ Oración", 150L, 0)
        ).mapIndexed { indice, (titulo, minutos, prioridad) ->
            RecordatorioWidgetMaiz(
                id = (100 + indice).toLong(),
                titulo = titulo,
                fechaLimite = enMinutos(minutos),
                todoElDia = false,
                prioridad = prioridad,
                idLista = 1L,
                soloLectura = false
            )
        }
        return DatosWidgetMaiz(
            ResultadoEventos(tienePermiso = true, eventos = eventos),
            ResultadoRecordatorios(tienePermiso = true, recordatorios = recordatorios)
        )
    }
}
