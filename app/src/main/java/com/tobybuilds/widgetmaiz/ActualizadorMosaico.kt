package com.tobybuilds.widgetmaiz

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * El widget del mosaico (A2): cuadricula de modulos con la hora y el clima, cuatro
 * acciones rapidas, recordatorios, la tira de la semana, los partidos y el versiculo
 * del dia al pie. Mismos datos y mismas reglas de reparto que el widget de columnas.
 *
 * Tres formas, segun el tamaño que reporta el lanzador:
 *   breve     (alto < 200dp)  fecha, clima y lo que viene
 *   mediano   (sin sitio para todo)  sin la semana ni los partidos
 *   grande    el mosaico completo
 */
object ActualizadorMosaico {

    private const val ETIQUETA = "WidgetMaizMosaico"
    // Con 4x4 (el tamaño que usa Toby) el mosaico tiene que salir completo: el alto
    // manda, no el ancho.
    // 4x3 es el tamaño de referencia: desde ahi el mosaico sale completo.
    private const val ALTO_MINIMO_GRANDE = 195
    private const val ALTO_MINIMO_MEDIANO = 150
    private const val MAXIMO_PARTIDOS = 6
    private const val MAXIMO_RECORDATORIOS = 4

    private val idsRecTitulo = intArrayOf(
        R.id.rec_titulo_0, R.id.rec_titulo_1, R.id.rec_titulo_2, R.id.rec_titulo_3
    )
    private val idsRecHora = intArrayOf(
        R.id.rec_hora_0, R.id.rec_hora_1, R.id.rec_hora_2, R.id.rec_hora_3
    )
    private val idsRecFila = intArrayOf(
        R.id.rec_fila_0, R.id.rec_fila_1, R.id.rec_fila_2, R.id.rec_fila_3
    )
    private val idsRecBarra = intArrayOf(
        R.id.rec_barra_0, R.id.rec_barra_1, R.id.rec_barra_2, R.id.rec_barra_3
    )
    // Intercalado por filas: 0 y 3 son la primera fila (izquierda y derecha),
    // 1 y 4 la segunda, 2 y 5 la tercera. Asi se llenan las dos columnas parejas.
    private val idsPartidoFila = intArrayOf(
        R.id.partido_fila_0, R.id.partido_fila_3, R.id.partido_fila_1,
        R.id.partido_fila_4, R.id.partido_fila_2, R.id.partido_fila_5
    )
    private val idsPartidoEmoji = intArrayOf(
        R.id.partido_emoji_0, R.id.partido_emoji_3, R.id.partido_emoji_1,
        R.id.partido_emoji_4, R.id.partido_emoji_2, R.id.partido_emoji_5
    )
    private val idsPartidoTitulo = intArrayOf(
        R.id.partido_titulo_0, R.id.partido_titulo_3, R.id.partido_titulo_1,
        R.id.partido_titulo_4, R.id.partido_titulo_2, R.id.partido_titulo_5
    )
    private val idsPartidoHora = intArrayOf(
        R.id.partido_hora_0, R.id.partido_hora_3, R.id.partido_hora_1,
        R.id.partido_hora_4, R.id.partido_hora_2, R.id.partido_hora_5
    )
    private val idsDiaCelda = intArrayOf(
        R.id.dia_celda_0, R.id.dia_celda_1, R.id.dia_celda_2, R.id.dia_celda_3,
        R.id.dia_celda_4, R.id.dia_celda_5, R.id.dia_celda_6
    )
    private val idsDiaLetra = intArrayOf(
        R.id.dia_letra_0, R.id.dia_letra_1, R.id.dia_letra_2, R.id.dia_letra_3,
        R.id.dia_letra_4, R.id.dia_letra_5, R.id.dia_letra_6
    )
    private val idsDiaNumero = intArrayOf(
        R.id.dia_numero_0, R.id.dia_numero_1, R.id.dia_numero_2, R.id.dia_numero_3,
        R.id.dia_numero_4, R.id.dia_numero_5, R.id.dia_numero_6
    )
    private val idsDiaPunto = intArrayOf(
        R.id.dia_punto_0, R.id.dia_punto_1, R.id.dia_punto_2, R.id.dia_punto_3,
        R.id.dia_punto_4, R.id.dia_punto_5, R.id.dia_punto_6
    )

    data class Forma(val breve: Boolean, val grande: Boolean, val alto: Int)

    fun actualizarTodos(contexto: Context) {
        val gestor = AppWidgetManager.getInstance(contexto)
        val ids = gestor.getAppWidgetIds(ComponentName(contexto, ProveedorWidgetMosaico::class.java))
        if (ids.isEmpty()) return

        val repositorio = RepositorioWidgetMaiz(contexto)
        val datos = repositorio.cargarDatos()
        val preferencias = PreferenciasWidgetMaiz(contexto)
        try {
            ClienteClima.actualizarSiToca(contexto)
        } catch (t: Throwable) {
            Log.e(ETIQUETA, "Fallo el clima", t)
        }

        ids.forEach { id ->
            val opciones = gestor.getAppWidgetOptions(id)
            val alto = opciones.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 300)
            val ancho = opciones.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 330)
            val forma = formaPara(alto, ancho)
            val vistas = try {
                construirVistas(contexto, datos, preferencias, forma)
            } catch (t: Throwable) {
                Log.e(ETIQUETA, "No pude pintar el mosaico", t)
                RemoteViews(contexto.packageName, R.layout.widget_minimo)
            }
            gestor.updateAppWidget(id, vistas)
            Log.i(ETIQUETA, "mosaico " + id + " ancho=" + ancho + " alto=" + alto +
                " breve=" + forma.breve + " grande=" + forma.grande)
        }
    }

    fun formaPara(alto: Int, ancho: Int): Forma = when {
        alto < ALTO_MINIMO_MEDIANO -> Forma(breve = true, grande = false, alto = alto)
        alto >= ALTO_MINIMO_GRANDE -> Forma(breve = false, grande = true, alto = alto)
        else -> Forma(breve = false, grande = false, alto = alto)
    }

    // Reparto de alto del mosaico: las mismas cuentas que widget_mosaico.xml.
    // Con esto se decide que cabe en cada bloque, para no cortar texto ni dejar huecos.
    private const val ALTO_NO_UTIL = 57          // margen 12x2 + relleno 9x2 + 3 huecos de 5
    private const val ALTO_CABECERA = 16
    private const val ALTO_MARCO_VERSICULO = 79  // 74 del bloque + 5 de margen
    private const val PESO_ARRIBA = 12
    private const val PESO_MEDIA = 11
    private const val PESO_PARTIDOS = 10
    private const val RELLENO_Y_ROTULO = 23      // 6+6 de relleno y 11 del rotulo
    private const val ALTO_RENGLON_REC = 15       // alto fijo de una fila de recordatorio
    private const val ALTO_RENGLON_PARTIDO = 13   // alto fijo de una fila de partido
    private const val ALTO_HORA = 30
    private const val ALTO_BOTON = 32
    private const val ALTO_LINEA = 15

    private fun altoRepartido(forma: Forma): Int =
        if (forma.grande) {
            forma.alto - ALTO_NO_UTIL - ALTO_CABECERA - ALTO_MARCO_VERSICULO
        } else {
            // sin partidos ni versiculo solo quedan dos huecos
            forma.alto - (ALTO_NO_UTIL - 5) - ALTO_CABECERA
        }

    private fun altoDeFila(forma: Forma, peso: Int): Int {
        val total = PESO_ARRIBA + PESO_MEDIA + if (forma.grande) PESO_PARTIDOS else 0
        return altoRepartido(forma) * peso / total
    }

    // Cuantas filas de recordatorios caben sin que se pisen. Las filas miden
    // siempre lo mismo (mosaico_alto_fila_rec), asi que nunca se recortan.
    private fun filasRecordatorios(forma: Forma): Int =
        ((altoDeFila(forma, PESO_MEDIA) - RELLENO_Y_ROTULO) / ALTO_RENGLON_REC).coerceIn(1, 4)

    // Cuantos partidos caben, en dos columnas parejas.
    private fun filasPartidos(forma: Forma): Int {
        val porColumna = ((altoDeFila(forma, PESO_PARTIDOS) - RELLENO_Y_ROTULO) / ALTO_RENGLON_PARTIDO)
            .coerceIn(1, 3)
        return porColumna * 2
    }

    // Cuantas lineas caben debajo de la hora en AHORA: 1 la hora, 2 el clima,
    // 3 el proximo, 4 la ciudad con maxima y minima.
    private fun lineasAhora(forma: Forma): Int {
        var libre = altoDeFila(forma, PESO_ARRIBA) - RELLENO_Y_ROTULO - ALTO_HORA
        var lineas = 1
        if (libre >= ALTO_LINEA) {
            lineas = 2
            libre -= ALTO_LINEA
        }
        if (libre >= ALTO_LINEA) {
            lineas = 3
            libre -= ALTO_LINEA
        }
        if (libre >= ALTO_LINEA) lineas = 4
        return lineas
    }

    private fun hora(millis: Long): String =
        SimpleDateFormat("h:mm a", Locale("es", "ES")).format(Date(millis))

    private fun fechaHoy(): String {
        val formato = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "ES"))
        val texto = formato.format(Date())
        return texto.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("es", "ES")) else it.toString() }
    }

    private fun proximo(
        eventos: List<EventoWidgetMaiz>,
        recordatorios: List<RecordatorioWidgetMaiz>,
        ahora: Long
    ): Triple<EventoWidgetMaiz?, RecordatorioWidgetMaiz?, Long> {
        val evento = eventos.filter { it.fin >= ahora }.minByOrNull { it.inicio }
        val recordatorio = recordatorios
            .filter { it.fechaLimite == 0L || it.fechaLimite >= ahora }
            .minByOrNull { if (it.fechaLimite == 0L) Long.MAX_VALUE else it.fechaLimite }
        val usaEvento = evento != null && (
            recordatorio == null || recordatorio.fechaLimite == 0L || evento.inicio <= recordatorio.fechaLimite
            )
        return if (usaEvento) {
            Triple(evento, null, evento?.inicio ?: 0L)
        } else {
            Triple(null, recordatorio, recordatorio?.fechaLimite ?: 0L)
        }
    }

    internal fun construirVistas(
        contexto: Context,
        datos: DatosWidgetMaiz,
        preferencias: PreferenciasWidgetMaiz,
        forma: Forma
    ): RemoteViews {
        val layout = if (forma.breve) R.layout.widget_mosaico_breve else R.layout.widget_mosaico
        val vistas = RemoteViews(contexto.packageName, layout)

        val esOscuro = when (preferencias.tema) {
            ConstantesWidgetMaiz.TEMA_CLARO -> false
            ConstantesWidgetMaiz.TEMA_OSCURO -> true
            else -> (contexto.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        val colorTexto = ContextCompat.getColor(contexto, if (esOscuro) R.color.texto_oscuro else R.color.texto_claro)
        val colorGris = ContextCompat.getColor(contexto, R.color.gris_secundario)
        val colorAmbar = ContextCompat.getColor(contexto, R.color.ambar)

        vistas.setInt(
            R.id.tarjeta,
            "setBackgroundResource",
            if (esOscuro) R.drawable.fondo_tarjeta_oscuro else R.drawable.fondo_tarjeta_claro
        )
        if (!forma.breve) {
            val modulo = if (esOscuro) R.drawable.fondo_modulo_oscuro else R.drawable.fondo_modulo_claro
            listOf(
                R.id.modulo_ahora, R.id.modulo_acciones, R.id.modulo_recordatorios,
                R.id.modulo_semana, R.id.modulo_partidos
            ).forEach { vistas.setInt(it, "setBackgroundResource", modulo) }
            val boton = if (esOscuro) R.drawable.fondo_boton_oscuro else R.drawable.fondo_boton_claro
            listOf(R.id.boton_hecho, R.id.boton_nuevo, R.id.boton_dia, R.id.boton_oracion)
                .forEach { vistas.setInt(it, "setBackgroundResource", boton) }
        } else {
            vistas.setInt(
                R.id.modulo_ahora,
                "setBackgroundResource",
                if (esOscuro) R.drawable.fondo_modulo_oscuro else R.drawable.fondo_modulo_claro
            )
        }

        // cabecera
        vistas.setTextViewText(R.id.texto_fecha, fechaHoy())
        vistas.setTextColor(R.id.texto_fecha, colorTexto)
        vistas.setTextViewText(R.id.texto_restante, restanteDelDia(contexto))
        vistas.setTextColor(R.id.texto_restante, colorGris)

        // La hora la pinta el codigo, no el TextClock: dentro del widget el reloj
        // del sistema no dibujaba nada (2 de enero de 2027, en el telefono de Toby
        // quedaba el hueco vacio). El proveedor refresca cada minuto.
        val reloj = Date()
        vistas.setTextViewText(R.id.hora_grande, SimpleDateFormat("h:mm", Locale("es", "ES")).format(reloj))
        vistas.setTextColor(R.id.hora_grande, colorTexto)
        vistas.setTextViewText(R.id.hora_meridiano, SimpleDateFormat("a", Locale("es", "ES")).format(reloj))
        vistas.setTextColor(R.id.hora_meridiano, colorTexto)

        // modulo AHORA
        val ahora = System.currentTimeMillis()
        val (evento, recordatorio, cuando) = proximo(
            datos.resultadoEventos.eventos, datos.resultadoRecordatorios.recordatorios, ahora
        )
        val temp = preferencias.climaTemperatura
        val emojiClima = preferencias.climaEmoji.ifEmpty { "🌡" }
        val estadoClima = preferencias.climaEstado.ifEmpty { "" }
        val lineaClima = if (temp == 0 && estadoClima.isEmpty()) {
            preferencias.climaCiudad
        } else {
            emojiClima + " " + temp + "° " + estadoClima.lowercase(Locale("es", "ES"))
        }
        vistas.setTextViewText(R.id.clima_mosaico, lineaClima)
        vistas.setTextColor(R.id.clima_mosaico, colorTexto)
        val detalle = if (preferencias.climaMaxima != 0 || preferencias.climaMinima != 0) {
            preferencias.climaCiudad + " · máx " + preferencias.climaMaxima + "° · mín " + preferencias.climaMinima + "°"
        } else {
            preferencias.climaCiudad
        }
        vistas.setTextViewText(R.id.clima_detalle, detalle)
        vistas.setTextColor(R.id.clima_detalle, colorGris)

        val textoProximo = when {
            evento != null -> "Próximo: " + ActualizadorWidgetMaiz.tituloLegible(evento.titulo, true) +
                " · " + if (evento.todoElDia) contexto.getString(R.string.todo_el_dia) else hora(evento.inicio)
            recordatorio != null -> "Próximo: " + ActualizadorWidgetMaiz.tituloLegible(recordatorio.titulo, true) +
                (if (recordatorio.fechaLimite > 0L) " · " + hora(recordatorio.fechaLimite) else "")
            else -> "Nada más por hoy"
        }
        vistas.setTextViewText(R.id.proximo_mosaico, textoProximo)
        vistas.setTextColor(R.id.proximo_mosaico, colorGris)
        // Lo que no cabe se esconde, no se corta (2 de enero de 2027). La forma
        // breve tiene su propio dibujo y no se toca.
        if (!forma.breve) {
            val lineas = lineasAhora(forma)
            vistas.setViewVisibility(R.id.clima_mosaico, if (lineas >= 2) View.VISIBLE else View.GONE)
            vistas.setViewVisibility(R.id.proximo_mosaico, if (lineas >= 3) View.VISIBLE else View.GONE)
            vistas.setViewVisibility(R.id.clima_detalle, if (lineas >= 4) View.VISIBLE else View.GONE)
        }

        if (forma.breve) return vistas

        // acciones rapidas: la segunda fila de botones solo si cabe entera
        if (altoDeFila(forma, PESO_ARRIBA) - RELLENO_Y_ROTULO < 2 * ALTO_BOTON) {
            vistas.setViewVisibility(R.id.acciones_segunda_fila, View.GONE)
        } else {
            vistas.setViewVisibility(R.id.acciones_segunda_fila, View.VISIBLE)
        }
        vistas.setOnClickPendingIntent(R.id.boton_hecho, intentHecho(contexto, evento, recordatorio))
        // El boton de Notas abre su app de Notas (la variante que tenga instalada).
        intentAbrirNotas(contexto)?.let { vistas.setOnClickPendingIntent(R.id.boton_nuevo, it) }
        vistas.setOnClickPendingIntent(R.id.boton_dia, intentAbrirCalendario(contexto, 2))
        vistas.setOnClickPendingIntent(R.id.boton_oracion, intentAbrirRecordatorio(contexto, 3))
        listOf(
            R.id.boton_hecho_icono, R.id.boton_hecho_texto,
            R.id.boton_nuevo_texto, R.id.boton_dia_icono, R.id.boton_dia_texto,
            R.id.boton_oracion_icono, R.id.boton_oracion_texto
        ).forEach { vistas.setTextColor(it, colorTexto) }

        // recordatorios
        val recordatorios = datos.resultadoRecordatorios.recordatorios
        if (recordatorios.isEmpty()) {
            vistas.setViewVisibility(R.id.modulo_recordatorios, View.GONE)
        } else {
            vistas.setViewVisibility(R.id.modulo_recordatorios, View.VISIBLE)
        }
        val topeRecordatorios = filasRecordatorios(forma)
        for (indice in idsRecFila.indices) {
            if (indice < recordatorios.size && indice < topeRecordatorios) {
                val item = recordatorios[indice]
                vistas.setViewVisibility(idsRecFila[indice], View.VISIBLE)
                vistas.setTextViewText(idsRecTitulo[indice], ActualizadorWidgetMaiz.tituloLegible(item.titulo, true))
                vistas.setTextColor(idsRecTitulo[indice], colorTexto)
                vistas.setTextViewText(idsRecHora[indice], if (item.fechaLimite > 0L) hora(item.fechaLimite) else "")
                vistas.setTextColor(idsRecHora[indice], colorGris)
                vistas.setInt(idsRecBarra[indice], "setBackgroundColor", colorBarra(indice, esOscuro))
                vistas.setOnClickPendingIntent(idsRecTitulo[indice], intentAbrirRecordatorio(contexto, 10 + indice))
            } else {
                vistas.setViewVisibility(idsRecFila[indice], View.GONE)
            }
        }

        // semana y partidos solo en la forma grande
        if (!forma.grande) {
            vistas.setViewVisibility(R.id.modulo_semana, View.GONE)
            vistas.setViewVisibility(R.id.modulo_partidos, View.GONE)
            // Con poco alto el versiculo se va: el que se achica es el, nunca los demas
            // bloques (2 de enero de 2027, la 1.1.16 los dejo sin altura).
            vistas.setViewVisibility(R.id.modulo_versiculo, View.GONE)
            // Los envoltorios tambien se van: si quedan, el peso 11 y el 10 siguen
            // repartiendo alto y dejan un hueco negro abajo (2 de enero de 2027).
            vistas.setViewVisibility(R.id.fila_partidos, View.GONE)
            vistas.setViewVisibility(R.id.fila_versiculo, View.GONE)
            return vistas
        }

        pintarSemana(contexto, vistas, datos, colorTexto, colorGris, esOscuro)
        // Si no hay partidos, el bloque se va y no deja hueco.
        if (datos.resultadoEventos.eventos.isEmpty()) {
            vistas.setViewVisibility(R.id.fila_partidos, View.GONE)
        } else {
            vistas.setViewVisibility(R.id.fila_partidos, View.VISIBLE)
            pintarPartidos(contexto, vistas, datos, colorTexto, colorGris, filasPartidos(forma))
        }
        vistas.setViewVisibility(R.id.fila_versiculo, View.VISIBLE)
        pintarVersiculo(contexto, vistas, colorAmbar)
        return vistas
    }

    private fun colorBarra(indice: Int, esOscuro: Boolean): Int = when (indice % 4) {
        0 -> 0xFFE8836B.toInt()
        1 -> 0xFF4DA3FF.toInt()
        2 -> 0xFF7E57C2.toInt()
        else -> 0xFFF5D06B.toInt()
    }

    private fun restanteDelDia(contexto: Context): String {
        val ahora = Calendar.getInstance()
        val fin = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 0)
        }
        val minutos = ((fin.timeInMillis - ahora.timeInMillis) / 60000L).coerceAtLeast(0L)
        val horas = minutos / 60
        val resto = minutos % 60
        return if (horas > 0) "faltan " + horas + " h " + resto + " min" else "faltan " + resto + " min"
    }

    private fun pintarSemana(
        contexto: Context,
        vistas: RemoteViews,
        datos: DatosWidgetMaiz,
        colorTexto: Int,
        colorGris: Int,
        esOscuro: Boolean
    ) {
        val hoy = Calendar.getInstance()
        val inicio = (hoy.clone() as Calendar).apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
        val letras = listOf("L", "M", "X", "J", "V", "S", "D")
        // Hoy siempre lleva la pastilla oscura, asi que su numero va siempre claro.
        val colorNumeroHoy = ContextCompat.getColor(contexto, R.color.texto_oscuro)
        val colorNumeroOtro = ContextCompat.getColor(
            contexto,
            if (esOscuro) R.color.texto_oscuro else R.color.texto_claro
        )
        val colorLetras = ContextCompat.getColor(
            contexto,
            if (esOscuro) R.color.gris_secundario else R.color.gris_letras_claro
        )
        val eventos = datos.resultadoEventos.eventos
        for (indice in 0..6) {
            val dia = (inicio.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, indice) }
            val inicioDia = dia.timeInMillis
            val finDia = inicioDia + 24L * 60L * 60L * 1000L
            val esHoy = dia.get(Calendar.DAY_OF_YEAR) == hoy.get(Calendar.DAY_OF_YEAR) &&
                dia.get(Calendar.YEAR) == hoy.get(Calendar.YEAR)
            val hay = eventos.any { it.inicio in inicioDia until finDia }
            vistas.setTextViewText(idsDiaLetra[indice], letras[indice])
            vistas.setTextColor(idsDiaLetra[indice], colorLetras)
            vistas.setTextViewText(idsDiaNumero[indice], dia.get(Calendar.DAY_OF_MONTH).toString())
            vistas.setTextColor(idsDiaNumero[indice], if (esHoy) colorNumeroHoy else colorNumeroOtro)
            vistas.setViewVisibility(idsDiaPunto[indice], if (hay) View.VISIBLE else View.INVISIBLE)
            if (esHoy) {
                vistas.setInt(idsDiaCelda[indice], "setBackgroundResource", R.drawable.hoy_dia)
            } else {
                vistas.setInt(idsDiaCelda[indice], "setBackgroundColor", 0)
            }
        }
        val partidosSemana = eventos.size
        val recordatoriosHoy = datos.resultadoRecordatorios.recordatorios.size
        vistas.setTextViewText(
            R.id.resumen_semana,
            partidosSemana.toString() + " partidos · " + recordatoriosHoy + " recordatorios"
        )
        vistas.setTextColor(R.id.resumen_semana, colorGris)
    }

    private fun pintarPartidos(
        contexto: Context,
        vistas: RemoteViews,
        datos: DatosWidgetMaiz,
        colorTexto: Int,
        colorGris: Int,
        tope: Int
    ) {
        val eventos = datos.resultadoEventos.eventos
        for (indice in idsPartidoFila.indices) {
            if (indice < eventos.size && indice < tope) {
                val evento = eventos[indice]
                vistas.setViewVisibility(idsPartidoFila[indice], View.VISIBLE)
                vistas.setTextViewText(idsPartidoEmoji[indice], ActualizadorWidgetMaiz.graficosDeFila(evento))
                vistas.setTextViewText(
                    idsPartidoTitulo[indice],
                    ActualizadorWidgetMaiz.tituloLegible(evento.titulo, true)
                )
                vistas.setTextColor(idsPartidoTitulo[indice], colorTexto)
                vistas.setTextViewText(
                    idsPartidoHora[indice],
                    if (evento.todoElDia) contexto.getString(R.string.todo_el_dia) else hora(evento.inicio)
                )
                vistas.setTextColor(idsPartidoHora[indice], colorGris)
                vistas.setOnClickPendingIntent(
                    idsPartidoTitulo[indice],
                    intentAbrirEvento(contexto, indice, evento)
                )
            } else {
                vistas.setViewVisibility(idsPartidoFila[indice], View.GONE)
            }
        }
    }

    private fun pintarVersiculo(
        contexto: Context,
        vistas: RemoteViews,
        colorAmbar: Int
    ) {
        val versiculo = VersiculosMaiz.delDia(contexto)
        if (versiculo == null) {
            vistas.setViewVisibility(R.id.modulo_versiculo, View.GONE)
            return
        }
        vistas.setViewVisibility(R.id.modulo_versiculo, View.VISIBLE)
        vistas.setTextViewText(
            R.id.rotulo_versiculo,
            VersiculosMaiz.referenciaBonita(versiculo.referencia) + " · " + VersiculosMaiz.VERSION
        )
        vistas.setTextColor(R.id.rotulo_versiculo, colorAmbar)
        vistas.setTextViewText(R.id.texto_versiculo, "«" + versiculo.texto + "»")
        // El fondo del versiculo es siempre la foto con el velo, en los dos temas:
        // el texto va siempre en claro para que se lea.
        vistas.setTextColor(
            R.id.texto_versiculo,
            ContextCompat.getColor(contexto, R.color.texto_oscuro)
        )
        // Toda la tarjeta del versiculo abre el pasaje en YouVersion; si la app no
        // esta, el mismo enlace lo abre el navegador en bible.com.
        vistas.setOnClickPendingIntent(
            R.id.modulo_versiculo,
            intentVersiculo(contexto, versiculo.referencia)
        )
    }

    // Enlace al pasaje del dia: https://www.bible.com/bible/1718/JHN.10.37
    // La referencia viene como "JHN 10:37" (libro, capitulo y versiculo).
    private fun urlPasaje(referencia: String): String {
        val partes = referencia.trim().split(" ")
        if (partes.size != 2) return ConstantesWidgetMaiz.URL_BIBLIA + ConstantesWidgetMaiz.VERSION_YOUVERSION
        val libro = partes[0]
        val capituloYVersiculo = partes[1].split(":")
        val capitulo = capituloYVersiculo.getOrNull(0).orEmpty()
        val versiculo = capituloYVersiculo.getOrNull(1).orEmpty()
        if (capitulo.isEmpty()) {
            return ConstantesWidgetMaiz.URL_BIBLIA + ConstantesWidgetMaiz.VERSION_YOUVERSION
        }
        val pasaje = if (versiculo.isEmpty()) libro + "." + capitulo else libro + "." + capitulo + "." + versiculo
        return ConstantesWidgetMaiz.URL_BIBLIA + ConstantesWidgetMaiz.VERSION_YOUVERSION + "/" + pasaje
    }

    private fun intentVersiculo(contexto: Context, referencia: String): PendingIntent {
        val abrir = Intent(Intent.ACTION_VIEW, Uri.parse(urlPasaje(referencia)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val enYouVersion = Intent(abrir).setPackage(ConstantesWidgetMaiz.PAQUETE_YOUVERSION)
        val elegido = if (contexto.packageManager.resolveActivity(enYouVersion, 0) != null) {
            enYouVersion
        } else {
            abrir
        }
        return PendingIntent.getActivity(
            contexto, 800, elegido,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun intentHecho(
        contexto: Context,
        evento: EventoWidgetMaiz?,
        recordatorio: RecordatorioWidgetMaiz?
    ): PendingIntent {
        val intent = Intent(contexto, ProveedorWidgetMaiz::class.java)
        when {
            evento != null -> {
                intent.action = ConstantesWidgetMaiz.ACCION_TERMINAR_EVENTO
                intent.putExtra(ConstantesWidgetMaiz.EXTRA_ID, evento.id)
                intent.putExtra(ConstantesWidgetMaiz.EXTRA_INICIO, evento.inicio)
            }
            recordatorio != null -> {
                intent.action = ConstantesWidgetMaiz.ACCION_TERMINAR_RECORDATORIO
                intent.putExtra(ConstantesWidgetMaiz.EXTRA_ID, recordatorio.id)
            }
            else -> {
                intent.action = ConstantesWidgetMaiz.ACCION_DATOS
            }
        }
        return PendingIntent.getBroadcast(
            contexto, 700, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // Abre la app de Notas. Se busca la variante instalada: la normal o la de prueba.
    private fun intentAbrirNotas(contexto: Context): PendingIntent? {
        val paquete = listOf(
            ConstantesWidgetMaiz.PAQUETE_NOTAS,
            ConstantesWidgetMaiz.PAQUETE_NOTAS_PRUEBA
        ).firstOrNull { nombre ->
            try {
                contexto.packageManager.getLaunchIntentForPackage(nombre) != null
            } catch (_: Throwable) {
                false
            }
        } ?: return null
        val intent = try {
            contexto.packageManager.getLaunchIntentForPackage(paquete)
        } catch (_: Throwable) {
            null
        } ?: return null
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            contexto, 705, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun intentAbrirRecordatorio(contexto: Context, codigo: Int): PendingIntent {
        val intent = contexto.packageManager
            .getLaunchIntentForPackage(ConstantesWidgetMaiz.PAQUETE_RECORDATORIO)
            ?: Intent(contexto, ActividadAjustes::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        return PendingIntent.getActivity(
            contexto, 710 + codigo, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun intentAbrirCalendario(contexto: Context, codigo: Int): PendingIntent {
        val intent = contexto.packageManager
            .getLaunchIntentForPackage(ConstantesWidgetMaiz.PAQUETE_CALENDARIO)
            ?: Intent(contexto, ActividadAjustes::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        return PendingIntent.getActivity(
            contexto, 720 + codigo, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun intentAbrirEvento(
        contexto: Context,
        indice: Int,
        evento: EventoWidgetMaiz
    ): PendingIntent {
        val intent = Intent().apply {
            component = ComponentName(
                ConstantesWidgetMaiz.PAQUETE_CALENDARIO,
                ConstantesWidgetMaiz.ACTIVIDAD_EVENTO_CALENDARIO
            )
            putExtra("event_id", evento.id)
            putExtra("event_occurrence_ts", evento.inicio / 1000L)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            contexto, 730 + indice, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
