package com.tobybuilds.widgetmaiz

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Mide el mosaico de verdad, sin emulador: infla las mismas RemoteViews que el widget
 * y las mide a la altura grande y a la baja. Deja una captura de cada una en
 * build/evidencia y falla si algun bloque se queda sin altura.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w400dp-h800dp-xhdpi")
class MosaicoMedidasTest {

    private fun dp(valor: Int): Int =
        (valor * org.robolectric.RuntimeEnvironment.getApplication().resources.displayMetrics.density).toInt()

    private fun datos(): DatosWidgetMaiz {
        val ahora = System.currentTimeMillis()
        val eventos = (1..6).map { i ->
            EventoWidgetMaiz(
                id = i.toLong(),
                titulo = "Fútbol · Equipo $i vs Rival $i",
                inicio = ahora + i * 90L * 60_000L,
                fin = ahora + i * 90L * 60_000L + 90L * 60_000L,
                todoElDia = false,
                color = 0xFFE53935.toInt(),
                categoria = "Fútbol",
                emojis = "🏴⚽",
                terminado = false,
                lugar = ""
            )
        }
        val recordatorios = (1..4).map { i ->
            RecordatorioWidgetMaiz(
                id = (100 + i).toLong(),
                titulo = "Recordatorio $i de prueba",
                fechaLimite = ahora + i * 40L * 60_000L,
                todoElDia = false,
                prioridad = 0,
                idLista = 1L,
                soloLectura = false
            )
        }
        return DatosWidgetMaiz(
            ResultadoEventos(tienePermiso = true, eventos = eventos),
            ResultadoRecordatorios(tienePermiso = true, recordatorios = recordatorios)
        )
    }

    private fun medir(ancho: Int, alto: Int, nombre: String): ViewGroup {
        val contexto = org.robolectric.RuntimeEnvironment.getApplication()
        val preferencias = PreferenciasWidgetMaiz(contexto).apply {
            tema = ConstantesWidgetMaiz.TEMA_OSCURO
            climaTemperatura = 32
            climaEstado = "Despejado"
            climaMaxima = 33
            climaMinima = 27
            climaEmoji = "🌤"
            climaCiudad = "Santa Rita, Zulia"
        }
        val forma = ActualizadorMosaico.formaPara(alto, ancho)
        val vistas = ActualizadorMosaico.construirVistas(contexto, datos(), preferencias, forma)
        val caja = FrameLayout(contexto)
        caja.addView(
            vistas.apply(contexto, caja),
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        val w = dp(ancho)
        val h = dp(alto)
        caja.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        caja.layout(0, 0, w, h)

        val carpeta = File("build/evidencia").apply { mkdirs() }
        val mapa = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val lienzo = Canvas(mapa)
        lienzo.drawColor(Color.parseColor("#2E7D8A"))
        caja.draw(lienzo)
        File(carpeta, "mosaico-$nombre-${ancho}x${alto}.png").outputStream().use {
            mapa.compress(Bitmap.CompressFormat.PNG, 100, it)
        }

        // informe de alturas
        val ids = listOf(
            "cabecera" to R.id.texto_fecha,
            "ahora" to R.id.modulo_ahora,
            "acciones" to R.id.modulo_acciones,
            "recordatorios" to R.id.modulo_recordatorios,
            "semana" to R.id.modulo_semana,
            "partidos" to R.id.modulo_partidos,
            "versiculo" to R.id.modulo_versiculo
        )
        val lineas = StringBuilder("$nombre ${ancho}x$alto dp  (breve=${forma.breve} grande=${forma.grande})\n")
        for ((etiqueta, id) in ids) {
            val vista = caja.findViewById<View>(id)
            val altoPx = vista?.height ?: -1
            val vis = vista?.visibility ?: -1
            lineas.append(String.format("  %-14s alto=%4d px  visibilidad=%d%n", etiqueta, altoPx, vis))
        }
        lineas.append("  alto de la caja = ${caja.height} px\n")
        File(carpeta, "medidas-$nombre.txt").writeText(lineas.toString())
        println(lineas)
        return caja
    }

    @Test
    fun grande_cuatroPorCuatro_estaCompleto() {
        val caja = medir(340, 340, "grande")
        for (id in listOf(R.id.modulo_ahora, R.id.modulo_acciones, R.id.modulo_recordatorios, R.id.modulo_semana, R.id.modulo_partidos, R.id.modulo_versiculo)) {
            val v = caja.findViewById<View>(id)
            assertTrue("bloque $id sin altura en la forma grande", v != null && v.height > dp(20))
        }
        val verso = caja.findViewById<View>(R.id.modulo_versiculo)
        assertEquals("el bloque del versiculo debe medir 74dp", dp(74), verso.height)
    }

    @Test
    fun baja_cuatroPorDos_noAplastaNada() {
        val caja = medir(340, 190, "baja")
        for (id in listOf(R.id.modulo_ahora, R.id.modulo_acciones, R.id.modulo_recordatorios)) {
            val v = caja.findViewById<View>(id)
            assertTrue("bloque $id sin altura en la forma baja", v != null && v.height > dp(20))
        }
        val verso = caja.findViewById<View>(R.id.modulo_versiculo)
        assertEquals("con poco alto el versiculo se esconde", View.GONE, verso.visibility)
    }
}
