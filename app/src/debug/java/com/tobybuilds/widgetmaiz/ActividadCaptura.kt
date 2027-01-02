package com.tobybuilds.widgetmaiz

import android.app.Activity
import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Solo para las pruebas. Pinta los dos widgets de verdad (las mismas RemoteViews, los
 * mismos layouts y las mismas cuentas) en sus tres formas, con los datos de un dia
 * como el de Toby, para poder capturar la pantalla en el emulador antes de publicar.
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
        val preferencias = PreferenciasWidgetMaiz(contexto)
        // datos de clima de ejemplo, como los que deja la ultima consulta
        preferencias.climaTemperatura = 32
        preferencias.climaEstado = "Despejado"
        preferencias.climaMaxima = 33
        preferencias.climaMinima = 27
        preferencias.climaEmoji = "🌤"
        preferencias.climaCiudad = "Santa Rita, Zulia"

        val contenedor = findViewById<LinearLayout>(R.id.contenedor)

        val columnas = listOf(
            Triple(328, 330, "columnas · grande (una columna, el de Toby)"),
            Triple(328, 150, "columnas · breve"),
            Triple(600, 330, "columnas · grande ancho (dos columnas)")
        )
        for ((ancho, alto, etiqueta) in columnas) {
            contenedor.addView(rotulo(contexto, etiqueta + " · " + ancho + " x " + alto + " dp"))
            val datos = datosDePrueba()
            val limites = ActualizadorWidgetMaiz.calcularLimites(contexto, ancho, alto, datos, clima)
            val vistas = ActualizadorWidgetMaiz.construirVistas(contexto, datos, preferencias, limites, clima)
            contenedor.addView(caja(contexto, vistas, ancho, alto))
        }

        val mosaicos = listOf(
            Triple(340, 340, "mosaico · grande (4x4)"),
            Triple(340, 250, "mosaico · 4x3"),
            Triple(340, 190, "mosaico · 4x2"),
            Triple(340, 140, "mosaico · breve")
        )
        for ((ancho, alto, etiqueta) in mosaicos) {
            contenedor.addView(rotulo(contexto, etiqueta + " · " + ancho + " x " + alto + " dp"))
            // Si algo falla, se apunta la traza y se sigue: asi la captura dice cual
            // forma rompe y por que, en vez de quedarse en blanco.
            try {
                val datos = datosDePrueba()
                val forma = ActualizadorMosaico.formaPara(alto, ancho)
                val vistas = ActualizadorMosaico.construirVistas(contexto, datos, preferencias, forma)
                contenedor.addView(caja(contexto, vistas, ancho, alto))
            } catch (t: Throwable) {
                Log.e("WidgetMaizCaptura", "FALLO mosaico " + etiqueta + " " + ancho + "x" + alto, t)
                val aviso = TextView(contexto).apply {
                    text = "FALLO: " + t.javaClass.simpleName + ": " + t.message
                    setTextColor(0xFFFF5555.toInt())
                    textSize = 12f
                }
                contenedor.addView(aviso)
            }
        }
    }

    private fun rotulo(contexto: android.content.Context, texto: String): TextView =
        TextView(contexto).apply {
            text = texto
            setTextColor(0xFFFFC46B.toInt())
            textSize = 11f
            setPadding(0, dp(12), 0, dp(4))
        }

    private fun caja(
        contexto: android.content.Context,
        vistas: android.widget.RemoteViews,
        ancho: Int,
        alto: Int
    ): FrameLayout {
        val caja = FrameLayout(contexto)
        caja.layoutParams = LinearLayout.LayoutParams(dp(ancho), dp(alto))
        val vista = vistas.apply(contexto, caja)
        caja.addView(
            vista,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        return caja
    }

    private fun dp(valor: Int): Int = (valor * resources.displayMetrics.density).toInt()

    private fun enMinutos(minutos: Long): Long = System.currentTimeMillis() + minutos * 60_000L

    private fun datosDePrueba(): DatosWidgetMaiz {
        val eventos = listOf(
            Triple("Fútbol · 🔵⚪🐦 Brighton & Hove Albion", "🏴⚽🇬🇧", 90L),
            Triple("Fútbol · 🔴⚪ Rayo Vallecano vs Getafe", "🏴⚽🇪🇸", 120L),
            Triple("Fútbol · 🔴⚪ Liverpool vs Bournemouth", "🏴⚽🇬🇧", 180L),
            Triple("Fútbol · ⚫⚪ Real Madrid vs Sevilla", "🏴⚽🇪🇸", 240L),
            Triple("Fútbol · 🔵🔴 Barcelona vs Atlético", "🏴⚽🇪🇸", 300L),
            Triple("Fútbol · 🔵⚫ Inter vs Napoli", "🏴⚽🇮🇹", 360L)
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
