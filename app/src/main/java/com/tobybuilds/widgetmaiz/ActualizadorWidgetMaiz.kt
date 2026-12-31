package com.tobybuilds.widgetmaiz

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ActualizadorWidgetMaiz {

    private const val ETIQUETA = "WidgetMaiz"

    // Reglas de Toby: nunca menos de tres recordatorios si hay tres o mas y caben,
    // y como mucho cinco partidos a la vista.
    private const val MINIMO_RECORDATORIOS = 3
    private const val MAXIMO_EVENTOS = 5

    // Por debajo de este ancho, una sola columna.
    private const val ANCHO_MINIMO_DOS_COLUMNAS = 420

    data class FilasWidget(
        val eventos: Int,
        val recordatorios: Int,
        val altoFila: Float,
        val bandaEsEvento: Boolean,
        val bandaEsRecordatorio: Boolean,
        val dosColumnas: Boolean
    )

    private val idsFilasEventos = intArrayOf(
        R.id.fila_evento_0, R.id.fila_evento_1, R.id.fila_evento_2,
        R.id.fila_evento_3, R.id.fila_evento_4
    )
    private val idsBarrasEventos = intArrayOf(
        R.id.barra_evento_0, R.id.barra_evento_1, R.id.barra_evento_2,
        R.id.barra_evento_3, R.id.barra_evento_4
    )
    private val idsEmojisEventos = intArrayOf(
        R.id.emoji_evento_0, R.id.emoji_evento_1, R.id.emoji_evento_2,
        R.id.emoji_evento_3, R.id.emoji_evento_4
    )
    private val idsTitulosEventos = intArrayOf(
        R.id.titulo_evento_0, R.id.titulo_evento_1, R.id.titulo_evento_2,
        R.id.titulo_evento_3, R.id.titulo_evento_4
    )
    private val idsHorasEventos = intArrayOf(
        R.id.hora_evento_0, R.id.hora_evento_1, R.id.hora_evento_2,
        R.id.hora_evento_3, R.id.hora_evento_4
    )
    private val idsBotonesTerminarEventos = intArrayOf(
        R.id.boton_terminar_evento_0, R.id.boton_terminar_evento_1, R.id.boton_terminar_evento_2,
        R.id.boton_terminar_evento_3, R.id.boton_terminar_evento_4
    )
    private val idsFilasRecordatorios = intArrayOf(
        R.id.fila_recordatorio_0, R.id.fila_recordatorio_1,
        R.id.fila_recordatorio_2, R.id.fila_recordatorio_3
    )
    private val idsCasillasRecordatorios = intArrayOf(
        R.id.casilla_recordatorio_0, R.id.casilla_recordatorio_1,
        R.id.casilla_recordatorio_2, R.id.casilla_recordatorio_3
    )
    private val idsTitulosRecordatorios = intArrayOf(
        R.id.titulo_recordatorio_0, R.id.titulo_recordatorio_1,
        R.id.titulo_recordatorio_2, R.id.titulo_recordatorio_3
    )
    private val idsHorasRecordatorios = intArrayOf(
        R.id.hora_recordatorio_0, R.id.hora_recordatorio_1,
        R.id.hora_recordatorio_2, R.id.hora_recordatorio_3
    )

    fun actualizarTodos(contexto: Context) {
        val gestor = AppWidgetManager.getInstance(contexto)
        val ids = gestor.getAppWidgetIds(ComponentName(contexto, ProveedorWidgetMaiz::class.java))
        if (ids.isEmpty()) return

        val repositorio = RepositorioWidgetMaiz(contexto)
        val datos = repositorio.cargarDatos()
        val preferencias = PreferenciasWidgetMaiz(contexto)

        try {
            ClienteClima.actualizarSiToca(contexto)
        } catch (t: Throwable) {
            Log.e(ETIQUETA, "Fallo el clima; sigo con el ultimo dato guardado", t)
        }
        val clima = preferencias.climaTexto

        ids.forEach { id ->
            val limites = limitesPara(contexto, gestor, id, datos, clima)
            val vistas = try {
                construirVistas(contexto, datos, preferencias, limites, clima)
            } catch (t: Throwable) {
                Log.e(ETIQUETA, "No se pudo construir el widget; uso la vista de respaldo", t)
                vistasDeRespaldo(contexto)
            }
            gestor.updateAppWidget(id, vistas)
        }

        ProgramadorRefresco.programarSiguienteAlarma(contexto, datos)
    }

    private fun dp(contexto: Context, recurso: Int): Int =
        (contexto.resources.getDimensionPixelSize(recurso) /
            contexto.resources.displayMetrics.density).toInt()

    private fun proximo(
        eventos: List<EventoWidgetMaiz>,
        recordatorios: List<RecordatorioWidgetMaiz>,
        ahora: Long
    ): Pair<EventoWidgetMaiz?, RecordatorioWidgetMaiz?> {
        val evento = eventos.filter { it.fin >= ahora }.minByOrNull { it.inicio }
        val recordatorio = recordatorios
            .filter { it.fechaLimite == 0L || it.fechaLimite >= ahora }
            .minByOrNull { if (it.fechaLimite == 0L) Long.MAX_VALUE else it.fechaLimite }
        val usaEvento = evento != null && (
            recordatorio == null || recordatorio.fechaLimite == 0L || evento.inicio <= recordatorio.fechaLimite
            )
        return if (usaEvento) Pair(evento, null) else Pair(null, recordatorio)
    }

    private fun limitesPara(
        contexto: Context,
        gestor: AppWidgetManager,
        id: Int,
        datos: DatosWidgetMaiz,
        clima: String
    ): FilasWidget {
        val opciones = gestor.getAppWidgetOptions(id)
        val altoMin = opciones.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
        val altoMax = opciones.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, altoMin)
        val alto = if (altoMax > altoMin) altoMax else altoMin
        val ancho = opciones.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)

        // A poco ancho, una sola columna: los nombres caben completos.
        val dosColumnas = ancho >= ANCHO_MINIMO_DOS_COLUMNAS

        val (eventoProximo, recordatorioProximo) = proximo(
            datos.resultadoEventos.eventos,
            datos.resultadoRecordatorios.recordatorios,
            System.currentTimeMillis()
        )
        val hayProximo = eventoProximo != null || recordatorioProximo != null

        val altoFilaEvento = dp(contexto, R.dimen.alto_fila_evento)
        val altoFilaRecordatorio = dp(contexto, R.dimen.alto_fila_recordatorio)

        var base = 2 * dp(contexto, R.dimen.margen_exterior) +
            2 * dp(contexto, R.dimen.relleno_vertical) +
            dp(contexto, R.dimen.alto_linea_fecha)
        if (clima.isNotEmpty()) base += dp(contexto, R.dimen.alto_clima)
        // En dos columnas los rotulos van uno al lado del otro; en una, uno sobre otro.
        base += if (dosColumnas) {
            dp(contexto, R.dimen.aire_rotulo_arriba) + dp(contexto, R.dimen.alto_rotulo)
        } else {
            2 * (dp(contexto, R.dimen.aire_rotulo_arriba) + dp(contexto, R.dimen.alto_rotulo))
        }

        val altoBanda = dp(contexto, R.dimen.alto_banda) + dp(contexto, R.dimen.aire_banda)
        val filaMedia = minOf(altoFilaEvento, altoFilaRecordatorio).coerceAtLeast(1)
        // La banda solo entra si con ella siguen cabiendo al menos seis filas:
        // si se come el alto, estorba mas que ayuda.
        val usarBanda = hayProximo && (alto - base - altoBanda) / filaMedia >= 6
        val fijo = base + if (usarBanda) altoBanda else 0
        val disponible = (alto - fijo).coerceAtLeast(0)

        val eventosColumna = datos.resultadoEventos.eventos.filter { it.id != eventoProximo?.id }.size
        val recordatoriosColumna =
            datos.resultadoRecordatorios.recordatorios.filter { it.id != recordatorioProximo?.id }.size

        val topeEventos = MAXIMO_EVENTOS - if (eventoProximo != null) 1 else 0
        val topeRecordatorios = ConstantesWidgetMaiz.MAX_FILAS_RECORDATORIOS -
            if (recordatorioProximo != null) 1 else 0

        val filasQueCaben = disponible / filaMedia

        var eventos = minOf(eventosColumna, topeEventos, filasQueCaben)
        var recordatorios = minOf(recordatoriosColumna, topeRecordatorios, filasQueCaben - eventos)

        // Minimo de recordatorios contando el de la banda.
        val recordatoriosVisibles = recordatorios + if (recordatorioProximo != null) 1 else 0
        if (recordatoriosVisibles < MINIMO_RECORDATORIOS &&
            datos.resultadoRecordatorios.recordatorios.size >= MINIMO_RECORDATORIOS
        ) {
            val hacenFalta = MINIMO_RECORDATORIOS - (if (recordatorioProximo != null) 1 else 0)
            val eventosMenos = (filasQueCaben - hacenFalta).coerceAtLeast(0)
            if (eventosMenos < eventos && eventosMenos >= 3) {
                eventos = eventosMenos
                recordatorios = minOf(recordatoriosColumna, topeRecordatorios, filasQueCaben - eventos)
            }
        }
        if (recordatorios < 0) recordatorios = 0
        if (recordatorios == 0 && recordatoriosColumna > 0 && eventos > 1) {
            eventos -= 1
            recordatorios = 1
        }

        val filas = eventos + recordatorios
        val altoFila = if (filas > 0) (disponible.toFloat() / filas) else 0f
        Log.i(
            ETIQUETA,
            "widget " + id + " alto=" + alto + "dp fijo=" + fijo + "dp disponible=" + disponible +
                "dp filas=" + filas + " (eventos=" + eventos + " recordatorios=" + recordatorios +
                " banda=" + (if (hayBanda) "si" else "no") + " clima=" + (if (clima.isEmpty()) "no" else "si") +
                ") altoFila=" + altoFila.toInt() + "dp"
        )
        return FilasWidget(
            eventos,
            recordatorios,
            altoFila,
            usarBanda && eventoProximo != null,
            usarBanda && recordatorioProximo != null,
            dosColumnas
        )
    }

    private fun formatearHora(millis: Long): String =
        SimpleDateFormat("h:mm a", Locale("es", "ES")).format(Date(millis))

    private fun vistasDeRespaldo(contexto: Context): RemoteViews =
        RemoteViews(contexto.packageName, R.layout.widget_minimo)

    private fun construirVistas(
        contexto: Context,
        datos: DatosWidgetMaiz,
        preferencias: PreferenciasWidgetMaiz,
        limites: FilasWidget,
        clima: String
    ): RemoteViews {
        val layout = if (limites.dosColumnas) R.layout.widget_panel else R.layout.widget_compacto
        val vistas = RemoteViews(contexto.packageName, layout)

        val esOscuro = when (preferencias.tema) {
            ConstantesWidgetMaiz.TEMA_CLARO -> false
            ConstantesWidgetMaiz.TEMA_OSCURO -> true
            else -> (contexto.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }

        val colorTexto = ContextCompat.getColor(
            contexto,
            if (esOscuro) R.color.texto_oscuro else R.color.texto_claro
        )
        val colorSecundario = ContextCompat.getColor(contexto, R.color.gris_secundario)
        val colorDivisor = ContextCompat.getColor(
            contexto,
            if (esOscuro) R.color.divisor_oscuro else R.color.divisor_claro
        )

        val esGrande = preferencias.tamanoTexto == ConstantesWidgetMaiz.TAMANO_GRANDE
        val factor = if (esGrande) 1.2f else 1.0f

        val tamFecha = contexto.resources.getDimension(R.dimen.texto_fecha) * factor
        val tamRotulo = contexto.resources.getDimension(R.dimen.texto_rotulo) * factor
        val tamTitulo = contexto.resources.getDimension(R.dimen.texto_titulo) * factor
        val tamHora = contexto.resources.getDimension(R.dimen.texto_hora) * factor
        val tamVacio = contexto.resources.getDimension(R.dimen.texto_vacio) * factor

        vistas.setInt(
            R.id.tarjeta,
            "setBackgroundResource",
            if (esOscuro) R.drawable.fondo_tarjeta_oscuro else R.drawable.fondo_tarjeta_claro
        )
        vistas.setInt(
            R.id.banda_ahora,
            "setBackgroundResource",
            if (esOscuro) R.drawable.fondo_destacado_oscuro else R.drawable.fondo_destacado_claro
        )
        vistas.setInt(R.id.separador_vertical, "setBackgroundColor", colorDivisor)

        vistas.setTextViewText(R.id.texto_fecha, formatearFechaHoy())
        vistas.setTextColor(R.id.texto_fecha, colorTexto)
        vistas.setTextViewTextSize(R.id.texto_fecha, TypedValue.COMPLEX_UNIT_PX, tamFecha)

        if (clima.isEmpty()) {
            vistas.setViewVisibility(R.id.texto_clima, View.GONE)
        } else {
            vistas.setViewVisibility(R.id.texto_clima, View.VISIBLE)
            vistas.setTextViewText(R.id.texto_clima, clima)
            vistas.setTextColor(R.id.texto_clima, colorSecundario)
            vistas.setTextViewTextSize(R.id.texto_clima, TypedValue.COMPLEX_UNIT_PX, tamVacio)
        }

        vistas.setTextColor(R.id.rotulo_proximos, colorSecundario)
        vistas.setTextViewTextSize(R.id.rotulo_proximos, TypedValue.COMPLEX_UNIT_PX, tamRotulo)
        vistas.setTextColor(R.id.rotulo_recordatorios, colorSecundario)
        vistas.setTextViewTextSize(R.id.rotulo_recordatorios, TypedValue.COMPLEX_UNIT_PX, tamRotulo)

        if (limites.bandaEsEvento || limites.bandaEsRecordatorio) {
            pintarBanda(contexto, vistas, datos, colorTexto, tamRotulo, tamTitulo, tamHora)
        } else {
            vistas.setViewVisibility(R.id.banda_ahora, View.GONE)
        }
        poblarEventos(
            contexto, vistas, datos.resultadoEventos, limites, colorTexto,
            colorSecundario, tamTitulo, tamHora, tamVacio, esOscuro
        )
        poblarRecordatorios(
            contexto, vistas, datos.resultadoRecordatorios, limites, colorTexto,
            colorSecundario, tamTitulo, tamHora, tamVacio, esOscuro
        )

        return vistas
    }

    private fun pintarBanda(
        contexto: Context,
        vistas: RemoteViews,
        datos: DatosWidgetMaiz,
        colorTexto: Int,
        tamRotulo: Float,
        tamTitulo: Float,
        tamHora: Float
    ) {
        val ahora = System.currentTimeMillis()
        val (evento, recordatorio) = proximo(
            datos.resultadoEventos.eventos,
            datos.resultadoRecordatorios.recordatorios,
            ahora
        )
        if (evento == null && recordatorio == null) {
            vistas.setViewVisibility(R.id.banda_ahora, View.GONE)
            return
        }

        val cuando = if (evento != null) evento.inicio else recordatorio?.fechaLimite ?: 0L
        val titulo = if (evento != null) evento.titulo else recordatorio?.titulo ?: ""
        val todoElDia = if (evento != null) evento.todoElDia else recordatorio?.todoElDia ?: false

        val rotulo = if (cuando <= ahora) {
            contexto.getString(R.string.ahora_mismo)
        } else {
            val minutosTotales = ((cuando - ahora) / 60000L).toInt()
            val horas = minutosTotales / 60
            val minutos = minutosTotales % 60
            if (horas >= 1) {
                contexto.getString(R.string.en_horas_minutos, horas, minutos)
            } else {
                contexto.getString(R.string.en_minutos, minutos.toString())
            }
        }

        vistas.setViewVisibility(R.id.banda_ahora, View.VISIBLE)
        vistas.setTextViewText(R.id.rotulo_ahora, contexto.getString(R.string.ahora_sigue) + " · " + rotulo)
        vistas.setTextColor(R.id.rotulo_ahora, ContextCompat.getColor(contexto, R.color.texto_destacado))
        vistas.setTextViewTextSize(R.id.rotulo_ahora, TypedValue.COMPLEX_UNIT_PX, tamRotulo)
        vistas.setTextViewText(R.id.titulo_ahora, titulo)
        vistas.setTextColor(R.id.titulo_ahora, colorTexto)
        vistas.setTextViewTextSize(R.id.titulo_ahora, TypedValue.COMPLEX_UNIT_PX, tamTitulo)
        val textoHora = when {
            todoElDia -> contexto.getString(R.string.todo_el_dia)
            cuando <= 0L -> ""
            else -> formatearHora(cuando)
        }
        vistas.setTextViewText(R.id.hora_ahora, textoHora)
        vistas.setTextViewTextSize(R.id.hora_ahora, TypedValue.COMPLEX_UNIT_PX, tamHora)
        vistas.setViewVisibility(R.id.banda_ahora, View.VISIBLE)
    }

    private fun poblarEventos(
        contexto: Context,
        vistas: RemoteViews,
        resultado: ResultadoEventos,
        limites: FilasWidget,
        colorTexto: Int,
        colorSecundario: Int,
        tamTitulo: Float,
        tamHora: Float,
        tamVacio: Float,
        esOscuro: Boolean
    ) {
        val visibles = resultado.eventos.filter { evento ->
            !(limites.bandaEsEvento && esElProximoEvento(resultado.eventos, evento))
        }

        if (!resultado.tienePermiso) {
            vistas.setViewVisibility(R.id.mensaje_eventos, View.VISIBLE)
            vistas.setTextViewText(
                R.id.mensaje_eventos,
                contexto.getString(R.string.falta_permiso_calendario)
            )
            vistas.setTextColor(R.id.mensaje_eventos, colorSecundario)
            vistas.setTextViewTextSize(R.id.mensaje_eventos, TypedValue.COMPLEX_UNIT_PX, tamVacio)
            vistas.setOnClickPendingIntent(
                R.id.mensaje_eventos,
                crearIntentAbrirAjustes(contexto, ConstantesWidgetMaiz.CODIGO_BASE_ABRIR_AJUSTES + 1)
            )
            idsFilasEventos.forEach { vistas.setViewVisibility(it, View.GONE) }
            return
        }

        if (visibles.isEmpty()) {
            vistas.setViewVisibility(R.id.mensaje_eventos, View.VISIBLE)
            vistas.setTextViewText(R.id.mensaje_eventos, contexto.getString(R.string.sin_eventos))
            vistas.setTextColor(R.id.mensaje_eventos, colorSecundario)
            vistas.setTextViewTextSize(R.id.mensaje_eventos, TypedValue.COMPLEX_UNIT_PX, tamVacio)
            idsFilasEventos.forEach { vistas.setViewVisibility(it, View.GONE) }
            return
        }

        vistas.setViewVisibility(R.id.mensaje_eventos, View.GONE)
        val recursoCheck = if (esOscuro) R.drawable.icono_terminar_oscuro else R.drawable.icono_terminar_claro

        for (indice in idsFilasEventos.indices) {
            if (indice < visibles.size && indice < limites.eventos) {
                val evento = visibles[indice]
                vistas.setViewVisibility(idsFilasEventos[indice], View.VISIBLE)
                if (limites.altoFila > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    vistas.setViewLayoutHeight(
                        idsFilasEventos[indice], limites.altoFila, TypedValue.COMPLEX_UNIT_DIP
                    )
                }
                vistas.setInt(idsBarrasEventos[indice], "setBackgroundColor", evento.color)
                vistas.setTextViewText(idsEmojisEventos[indice], evento.emojis)
                vistas.setTextViewText(idsTitulosEventos[indice], evento.titulo)
                vistas.setTextColor(idsTitulosEventos[indice], colorTexto)
                vistas.setTextViewTextSize(idsTitulosEventos[indice], TypedValue.COMPLEX_UNIT_PX, tamTitulo)
                val textoHora = if (evento.todoElDia) {
                    contexto.getString(R.string.todo_el_dia)
                } else {
                    formatearHora(evento.inicio)
                }
                vistas.setTextViewText(idsHorasEventos[indice], textoHora)
                vistas.setTextColor(idsHorasEventos[indice], colorSecundario)
                vistas.setTextViewTextSize(idsHorasEventos[indice], TypedValue.COMPLEX_UNIT_PX, tamHora)
                vistas.setImageViewResource(idsBotonesTerminarEventos[indice], recursoCheck)
                vistas.setOnClickPendingIntent(
                    idsTitulosEventos[indice],
                    crearIntentAbrirEvento(contexto, indice, evento)
                )
                vistas.setOnClickPendingIntent(
                    idsBotonesTerminarEventos[indice],
                    crearIntentTerminarEvento(contexto, indice, evento)
                )
            } else {
                vistas.setViewVisibility(idsFilasEventos[indice], View.GONE)
            }
        }
    }

    private fun esElProximoEvento(
        eventos: List<EventoWidgetMaiz>,
        evento: EventoWidgetMaiz
    ): Boolean {
        val ahora = System.currentTimeMillis()
        val proximo = eventos.filter { it.fin >= ahora }.minByOrNull { it.inicio }
        return proximo?.id == evento.id
    }

    private fun poblarRecordatorios(
        contexto: Context,
        vistas: RemoteViews,
        resultado: ResultadoRecordatorios,
        limites: FilasWidget,
        colorTexto: Int,
        colorSecundario: Int,
        tamTitulo: Float,
        tamHora: Float,
        tamVacio: Float,
        esOscuro: Boolean
    ) {
        val ahora = System.currentTimeMillis()
        val proximoRecordatorio = resultado.recordatorios
            .filter { it.fechaLimite == 0L || it.fechaLimite >= ahora }
            .minByOrNull { if (it.fechaLimite == 0L) Long.MAX_VALUE else it.fechaLimite }

        val visibles = resultado.recordatorios.filter { recordatorio ->
            !(limites.bandaEsRecordatorio && proximoRecordatorio?.id == recordatorio.id)
        }

        if (!resultado.tienePermiso) {
            vistas.setViewVisibility(R.id.mensaje_recordatorios, View.VISIBLE)
            vistas.setTextViewText(
                R.id.mensaje_recordatorios,
                contexto.getString(R.string.falta_permiso_recordatorios)
            )
            vistas.setTextColor(R.id.mensaje_recordatorios, colorSecundario)
            vistas.setTextViewTextSize(R.id.mensaje_recordatorios, TypedValue.COMPLEX_UNIT_PX, tamVacio)
            vistas.setOnClickPendingIntent(
                R.id.mensaje_recordatorios,
                crearIntentAbrirAjustes(contexto, ConstantesWidgetMaiz.CODIGO_BASE_ABRIR_AJUSTES + 2)
            )
            idsFilasRecordatorios.forEach { vistas.setViewVisibility(it, View.GONE) }
            return
        }

        if (visibles.isEmpty()) {
            vistas.setViewVisibility(R.id.mensaje_recordatorios, View.VISIBLE)
            vistas.setTextViewText(
                R.id.mensaje_recordatorios,
                contexto.getString(R.string.sin_recordatorios)
            )
            vistas.setTextColor(R.id.mensaje_recordatorios, colorSecundario)
            vistas.setTextViewTextSize(R.id.mensaje_recordatorios, TypedValue.COMPLEX_UNIT_PX, tamVacio)
            idsFilasRecordatorios.forEach { vistas.setViewVisibility(it, View.GONE) }
            return
        }

        vistas.setViewVisibility(R.id.mensaje_recordatorios, View.GONE)
        val recursoCasilla =
            if (esOscuro) R.drawable.casilla_circular_oscuro else R.drawable.casilla_circular_claro

        for (indice in idsFilasRecordatorios.indices) {
            if (indice < visibles.size && indice < limites.recordatorios) {
                val recordatorio = visibles[indice]
                vistas.setViewVisibility(idsFilasRecordatorios[indice], View.VISIBLE)
                if (limites.altoFila > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    vistas.setViewLayoutHeight(
                        idsFilasRecordatorios[indice], limites.altoFila, TypedValue.COMPLEX_UNIT_DIP
                    )
                }
                vistas.setImageViewResource(idsCasillasRecordatorios[indice], recursoCasilla)
                vistas.setTextViewText(idsTitulosRecordatorios[indice], recordatorio.titulo)
                vistas.setTextColor(idsTitulosRecordatorios[indice], colorTexto)
                vistas.setTextViewTextSize(idsTitulosRecordatorios[indice], TypedValue.COMPLEX_UNIT_PX, tamTitulo)
                val textoHora = when {
                    recordatorio.fechaLimite == 0L -> ""
                    recordatorio.todoElDia -> contexto.getString(R.string.todo_el_dia)
                    else -> formatearHora(recordatorio.fechaLimite)
                }
                vistas.setTextViewText(idsHorasRecordatorios[indice], textoHora)
                vistas.setTextColor(idsHorasRecordatorios[indice], colorSecundario)
                vistas.setTextViewTextSize(idsHorasRecordatorios[indice], TypedValue.COMPLEX_UNIT_PX, tamHora)
                vistas.setOnClickPendingIntent(
                    idsTitulosRecordatorios[indice],
                    crearIntentAbrirRecordatorio(contexto, indice)
                )
                vistas.setOnClickPendingIntent(
                    idsCasillasRecordatorios[indice],
                    crearIntentTerminarRecordatorio(contexto, indice, recordatorio)
                )
            } else {
                vistas.setViewVisibility(idsFilasRecordatorios[indice], View.GONE)
            }
        }
    }

    private fun formatearFechaHoy(): String {
        val formato = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "ES"))
        val texto = formato.format(Date())
        return texto.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("es", "ES")) else it.toString() }
    }

    private fun crearIntentAbrirAjustes(contexto: Context, codigoPeticion: Int): PendingIntent {
        val intent = Intent(contexto, ActividadAjustes::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            contexto, codigoPeticion, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun crearIntentAbrirEvento(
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
            contexto, ConstantesWidgetMaiz.CODIGO_BASE_ABRIR_EVENTO + indice, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun crearIntentTerminarEvento(
        contexto: Context,
        indice: Int,
        evento: EventoWidgetMaiz
    ): PendingIntent {
        val intent = Intent(contexto, ProveedorWidgetMaiz::class.java).apply {
            action = ConstantesWidgetMaiz.ACCION_TERMINAR_EVENTO
            putExtra(ConstantesWidgetMaiz.EXTRA_ID, evento.id)
            putExtra(ConstantesWidgetMaiz.EXTRA_INICIO, evento.inicio)
        }
        return PendingIntent.getBroadcast(
            contexto, ConstantesWidgetMaiz.CODIGO_BASE_TERMINAR_EVENTO + indice, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun crearIntentAbrirRecordatorio(contexto: Context, indice: Int): PendingIntent {
        val intentLanzamiento = contexto.packageManager
            .getLaunchIntentForPackage(ConstantesWidgetMaiz.PAQUETE_RECORDATORIO)
            ?: Intent(contexto, ActividadAjustes::class.java)
        intentLanzamiento.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        return PendingIntent.getActivity(
            contexto, ConstantesWidgetMaiz.CODIGO_BASE_ABRIR_RECORDATORIO + indice, intentLanzamiento,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun crearIntentTerminarRecordatorio(
        contexto: Context,
        indice: Int,
        recordatorio: RecordatorioWidgetMaiz
    ): PendingIntent {
        val intent = Intent(contexto, ProveedorWidgetMaiz::class.java).apply {
            action = ConstantesWidgetMaiz.ACCION_TERMINAR_RECORDATORIO
            putExtra(ConstantesWidgetMaiz.EXTRA_ID, recordatorio.id)
        }
        return PendingIntent.getBroadcast(
            contexto, ConstantesWidgetMaiz.CODIGO_BASE_TERMINAR_RECORDATORIO + indice, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
