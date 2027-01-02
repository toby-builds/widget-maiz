package com.tobybuilds.widgetmaiz

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextClock
import android.widget.TextView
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
 * build/evidencia y falla si:
 *   - un bloque se queda sin altura,
 *   - el contenido de un bloque se sale por abajo (texto cortado),
 *   - o sobra alto sin usar (hueco negro al pie del widget).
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

    /**
     * El TextClock no se dibuja fuera del telefono (ni con formato fijo), asi que
     * para la captura lo cambio por un TextView con la misma letra, tamano y color.
     * El widget sigue usando su reloj: esto es solo para la foto.
     */
    private fun ponerHora(raiz: ViewGroup) {
        fun recorrer(grupo: ViewGroup) {
            var i = 0
            while (i < grupo.childCount) {
                val hijo = grupo.getChildAt(i)
                if (hijo is TextClock) {
                    val nombre = try {
                        recursos(hijo.context).getResourceEntryName(hijo.id)
                    } catch (e: Exception) {
                        ""
                    }
                    val reloj = TextView(hijo.context)
                    reloj.text = if (nombre.contains("meridiano")) "a. m." else "8:49"
                    reloj.setTextColor(hijo.currentTextColor)
                    reloj.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, hijo.textSize)
                    reloj.typeface = hijo.typeface
                    reloj.gravity = hijo.gravity
                    reloj.layoutParams = hijo.layoutParams
                    grupo.removeViewAt(i)
                    grupo.addView(reloj, i)
                    i++
                    continue
                }
                if (hijo is ViewGroup) recorrer(hijo)
                i++
            }
        }
        recorrer(raiz)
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
        ponerHora(caja)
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

        // hueco al pie: lo que ocupan los hijos visibles de la tarjeta contra su alto util
        val tarjeta = caja.findViewById<ViewGroup>(R.id.tarjeta)
        var suma = 0
        for (i in 0 until tarjeta.childCount) {
            val hijo = tarjeta.getChildAt(i)
            if (hijo.visibility != View.VISIBLE) continue
            val lp = hijo.layoutParams as ViewGroup.MarginLayoutParams
            suma += hijo.height + lp.topMargin + lp.bottomMargin
            val nombreHijo = try {
                recursos(contexto).getResourceEntryName(hijo.id)
            } catch (e: Exception) {
                "sin-id"
            }
            lineas.append(String.format("  hijo %-22s alto=%4d px  margen=%3d%n",
                nombreHijo, hijo.height, lp.topMargin))
        }
        val util = tarjeta.height - tarjeta.paddingTop - tarjeta.paddingBottom
        val sobra = util - suma
        lineas.append("  tarjeta util=$util px  hijos=$suma px  sobra=$sobra px\n")

        // filas y textos que se salen por abajo de su bloque
        for (etiqueta in listOf("ahora", "acciones", "recordatorios", "semana", "partidos")) {
            val id = when (etiqueta) {
                "ahora" -> R.id.modulo_ahora
                "acciones" -> R.id.modulo_acciones
                "recordatorios" -> R.id.modulo_recordatorios
                "semana" -> R.id.modulo_semana
                else -> R.id.modulo_partidos
            }
            val modulo = caja.findViewById<View>(id) ?: continue
            if (modulo.visibility != View.VISIBLE || modulo.height <= 0) continue
            for (recorte in recortes(modulo)) lineas.append("  RECORTA $etiqueta: $recorte\n")
            if (etiqueta == "recordatorios" || etiqueta == "partidos") {
                for (fila in filasDe(modulo)) {
                    lineas.append(String.format("  fila %-12s alto=%3d px%n", fila.first, fila.second))
                }
            }
        }
        File(carpeta, "medidas-$nombre.txt").writeText(lineas.toString())
        println(lineas)
        return caja
    }

    private fun recursos(contexto: android.content.Context) = contexto.resources

    private fun filasDe(modulo: View): List<Pair<String, Int>> {
        val salida = mutableListOf<Pair<String, Int>>()
        fun recorrer(v: View) {
            if (v.visibility != View.VISIBLE || v.height <= 0) return
            val nombre = try {
                recursos(v.context).getResourceEntryName(v.id)
            } catch (e: Exception) {
                ""
            }
            if (nombre.startsWith("rec_fila_") || nombre.startsWith("partido_fila_")) {
                salida.add(nombre to v.height)
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) recorrer(v.getChildAt(i))
        }
        recorrer(modulo)
        return salida
    }

    /** Alto de una vista dentro de su bloque, sumando los top de los padres. */
    private fun arribaEn(raiz: View, vista: View): Int {
        var y = 0
        var actual: View = vista
        while (actual !== raiz) {
            y += actual.top
            val padre = actual.parent
            if (padre !is View) return y
            actual = padre
        }
        return y
    }

    /** Nombres de los textos que se salen por arriba o por abajo de su bloque. */
    private fun recortes(modulo: View): List<String> {
        val salida = mutableListOf<String>()
        val abajo = modulo.height - modulo.paddingBottom
        fun recorrer(v: View) {
            if (v.visibility != View.VISIBLE || v.height <= 0) return
            if (v !== modulo) {
                val nombre = try {
                    recursos(v.context).getResourceEntryName(v.id)
                } catch (e: Exception) {
                    v.javaClass.simpleName
                }
                val fin = arribaEn(modulo, v) + v.height
                if (fin > abajo + 1) {
                    salida.add("$nombre se sale abajo (fin=$fin limite=$abajo)")
                }
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) recorrer(v.getChildAt(i))
        }
        recorrer(modulo)
        return salida
    }

    private fun sobraAlPie(caja: ViewGroup): Int {
        val tarjeta = caja.findViewById<ViewGroup>(R.id.tarjeta)
        var suma = 0
        for (i in 0 until tarjeta.childCount) {
            val hijo = tarjeta.getChildAt(i)
            if (hijo.visibility != View.VISIBLE) continue
            val lp = hijo.layoutParams as ViewGroup.MarginLayoutParams
            suma += hijo.height + lp.topMargin + lp.bottomMargin
        }
        return tarjeta.height - tarjeta.paddingTop - tarjeta.paddingBottom - suma
    }

    private fun revisarRecortes(caja: ViewGroup, etiquetas: List<String>) {
        for (etiqueta in etiquetas) {
            val id = when (etiqueta) {
                "ahora" -> R.id.modulo_ahora
                "acciones" -> R.id.modulo_acciones
                "recordatorios" -> R.id.modulo_recordatorios
                "semana" -> R.id.modulo_semana
                else -> R.id.modulo_partidos
            }
            val modulo = caja.findViewById<View>(id)
            if (modulo == null || modulo.visibility != View.VISIBLE) continue
            val malos = recortes(modulo)
            assertTrue("en $etiqueta se corta: $malos", malos.isEmpty())
        }
    }

    /** Las filas miden lo que dicen los dimens: si se encogen, el texto se corta. */
    private fun revisarFilas(caja: ViewGroup) {
        for ((nombre, alto) in filasDe(caja)) {
            val esperado = if (nombre.startsWith("rec_fila_")) dp(15) else dp(13)
            assertEquals("la fila $nombre no mide lo suyo", esperado, alto)
        }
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
        revisarRecortes(caja, listOf("ahora", "acciones", "recordatorios", "semana", "partidos"))
        revisarFilas(caja)
        val sobra = sobraAlPie(caja)
        assertTrue("sobran $sobra px al pie del widget grande", sobra <= dp(6))
    }

    @Test
    fun baja_cuatroPorDos_noAplastaNada() {
        val caja = medir(340, 190, "baja")
        for (id in listOf(R.id.modulo_ahora, R.id.modulo_acciones, R.id.modulo_recordatorios)) {
            val v = caja.findViewById<View>(id)
            assertTrue("bloque $id sin altura en la forma baja", v != null && v.height > dp(20))
        }
        assertEquals("con poco alto el versiculo se esconde", View.GONE,
            caja.findViewById<View>(R.id.modulo_versiculo).visibility)
        assertEquals("el envoltorio del versiculo se va con el", View.GONE,
            caja.findViewById<View>(R.id.fila_versiculo).visibility)
        assertEquals("el envoltorio de partidos se va con el", View.GONE,
            caja.findViewById<View>(R.id.fila_partidos).visibility)
        revisarRecortes(caja, listOf("ahora", "acciones", "recordatorios"))
        revisarFilas(caja)
        val sobra = sobraAlPie(caja)
        assertTrue("sobran $sobra px al pie del widget bajo", sobra <= dp(6))
    }

    /** El 4x4 del telefono: su captura mide 453x550 px, o sea 340x410 dp. */
    @Test
    fun telefono_cuatroPorCuatro_comoElAprobado() {
        val caja = medir(340, 410, "telefono")
        for (id in listOf(R.id.modulo_ahora, R.id.modulo_acciones, R.id.modulo_recordatorios, R.id.modulo_semana, R.id.modulo_partidos, R.id.modulo_versiculo)) {
            val v = caja.findViewById<View>(id)
            assertTrue("bloque $id sin altura en la forma grande", v != null && v.height > dp(20))
        }
        revisarRecortes(caja, listOf("ahora", "acciones", "recordatorios", "semana", "partidos"))
        revisarFilas(caja)
        val sobra = sobraAlPie(caja)
        assertTrue("sobran $sobra px al pie del widget del telefono", sobra <= dp(6))
    }
}
