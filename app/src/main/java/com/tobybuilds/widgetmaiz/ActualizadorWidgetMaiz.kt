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

    // Regla de Toby: si hay tres o mas recordatorios, siempre se ven al menos tres.
    private const val MINIMO_RECORDATORIOS = 3

    // Regla de Toby: como mucho cinco partidos a la vista, para que no se vea apinado.
    private const val MAXIMO_EVENTOS = 5

    private data class FilasWidget(
        val eventos: Int,
        val recordatorios: Int,
        val altoFila: Float
    )

    private fun dp(contexto: Context, recurso: Int): Int =
        (contexto.resources.getDimensionPixelSize(recurso) /
            contexto.resources.displayMetrics.density).toInt()

    private fun limitesPara(
        contexto: Context,
        gestor: AppWidgetManager,
        id: Int,
        eventosDisponibles: Int,
        recordatoriosDisponibles: Int
    ): FilasWidget {
        val opciones = gestor.getAppWidgetOptions(id)
        val altoMin = opciones.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
        val altoMax = opciones.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, altoMin)
        val alto = if (altoMax > altoMin) altoMax else altoMin

        val altoFilaEvento = dp(contexto, R.dimen.alto_fila_evento)
        val altoFilaRecordatorio = dp(contexto, R.dimen.alto_fila_recordatorio)
        val fijo = 2 * dp(contexto, R.dimen.margen_exterior) +
            2 * dp(contexto, R.dimen.relleno_vertical) +
            dp(contexto, R.dimen.alto_linea_fecha) +
            2 * (dp(contexto, R.dimen.aire_rotulo_arriba) + dp(contexto, R.dimen.alto_rotulo)) +
            dp(contexto, R.dimen.raya_separadora_alto) +
            2 * dp(contexto, R.dimen.aire_raya)
        val disponible = (alto - fijo).coerceAtLeast(0)

        // Reparto: primero los partidos (hasta MAXIMO_EVENTOS), despues los recordatorios.
        // Si asi no entran MINIMO_RECORDATORIOS y quitando partidos si entran, se quitan.
        val filaMedia = minOf(altoFilaEvento, altoFilaRecordatorio).coerceAtLeast(1)
        val filasQueCaben = disponible / filaMedia
        var eventos = minOf(eventosDisponibles, MAXIMO_EVENTOS, filasQueCaben)
        var recordatorios = minOf(recordatoriosDisponibles, filasQueCaben - eventos)
        if (recordatorios < MINIMO_RECORDATORIOS && recordatoriosDisponibles >= MINIMO_RECORDATORIOS) {
            val eventosMenos = (filasQueCaben - MINIMO_RECORDATORIOS).coerceAtLeast(0)
            if (eventosMenos < eventos && eventosMenos >= 3) {
                eventos = eventosMenos
                recordatorios = minOf(recordatoriosDisponibles, filasQueCaben - eventos)
            }
        }
        if (recordatorios < 0) recordatorios = 0
        // Si hay recordatorios y el espacio no dio para ninguno, se sacrifica un partido
        // para que al menos uno se vea: la seccion nunca desaparece.
        if (recordatorios == 0 && recordatoriosDisponibles > 0 && eventos > 1) {
            eventos -= 1
            recordatorios = 1
        }

        val filas = eventos + recordatorios
        val altoFila = if (filas > 0) (disponible.toFloat() / filas) else 0f
        Log.i(
            ETIQUETA,
            "widget " + id + " alto=" + alto + "dp fijo=" + fijo + "dp disponible=" + disponible +
                "dp filas=" + filas + " (eventos=" + eventos + " recordatorios=" + recordatorios + ")" +
                " altoFila=" + altoFila.toInt() + "dp"
        )
        return FilasWidget(eventos, recordatorios, altoFila)
    }

    private fun formatearHora(millis: Long): String =
        SimpleDateFormat("h:mm a", Locale("es", "ES")).format(Date(millis))

    private fun vistasDeRespaldo(contexto: Context): RemoteViews {
        val vistas = RemoteViews(contexto.packageName, R.layout.widget_minimo)
        return vistas
    }

    private val idsFilasEventos = intArrayOf(
        R.id.fila_evento_0,
        R.id.fila_evento_1,
        R.id.fila_evento_2,
        R.id.fila_evento_3,
        R.id.fila_evento_4,
        R.id.fila_evento_5
    )

    private val idsBarrasEventos = intArrayOf(
        R.id.barra_evento_0,
        R.id.barra_evento_1,
        R.id.barra_evento_2,
        R.id.barra_evento_3,
        R.id.barra_evento_4,
        R.id.barra_evento_5
    )

    private val idsEmojisEventos = intArrayOf(
        R.id.emoji_evento_0,
        R.id.emoji_evento_1,
        R.id.emoji_evento_2,
        R.id.emoji_evento_3,
        R.id.emoji_evento_4,
        R.id.emoji_evento_5
    )

    private val idsTitulosEventos = intArrayOf(
        R.id.titulo_evento_0,
        R.id.titulo_evento_1,
        R.id.titulo_evento_2,
        R.id.titulo_evento_3,
        R.id.titulo_evento_4,
        R.id.titulo_evento_5
    )

    private val idsHorasEventos = intArrayOf(
        R.id.hora_evento_0,
        R.id.hora_evento_1,
        R.id.hora_evento_2,
        R.id.hora_evento_3,
        R.id.hora_evento_4,
        R.id.hora_evento_5
    )

    private val idsBotonesTerminarEventos = intArrayOf(
        R.id.boton_terminar_evento_0,
        R.id.boton_terminar_evento_1,
        R.id.boton_terminar_evento_2,
        R.id.boton_terminar_evento_3,
        R.id.boton_terminar_evento_4,
        R.id.boton_terminar_evento_5
    )

    private val idsFilasRecordatorios = intArrayOf(
        R.id.fila_recordatorio_0,
        R.id.fila_recordatorio_1,
        R.id.fila_recordatorio_2,
        R.id.fila_recordatorio_3,
        R.id.fila_recordatorio_4,
        R.id.fila_recordatorio_5
    )

    private val idsCasillasRecordatorios = intArrayOf(
        R.id.casilla_recordatorio_0,
        R.id.casilla_recordatorio_1,
        R.id.casilla_recordatorio_2,
        R.id.casilla_recordatorio_3,
        R.id.casilla_recordatorio_4,
        R.id.casilla_recordatorio_5
    )

    private val idsTitulosRecordatorios = intArrayOf(
        R.id.titulo_recordatorio_0,
        R.id.titulo_recordatorio_1,
        R.id.titulo_recordatorio_2,
        R.id.titulo_recordatorio_3,
        R.id.titulo_recordatorio_4,
        R.id.titulo_recordatorio_5
    )

    private val idsHorasRecordatorios = intArrayOf(
        R.id.hora_recordatorio_0,
        R.id.hora_recordatorio_1,
        R.id.hora_recordatorio_2,
        R.id.hora_recordatorio_3,
        R.id.hora_recordatorio_4,
        R.id.hora_recordatorio_5
    )

    fun actualizarTodos(contexto: Context) {
        val gestor = AppWidgetManager.getInstance(contexto)
        val ids = gestor.getAppWidgetIds(ComponentName(contexto, ProveedorWidgetMaiz::class.java))
        if (ids.isEmpty()) return

        val repositorio = RepositorioWidgetMaiz(contexto)
        val datos = repositorio.cargarDatos()
        val preferencias = PreferenciasWidgetMaiz(contexto)

        ids.forEach { id ->
            val eventos = datos.resultadoEventos.eventos.size
            val recordatorios = datos.resultadoRecordatorios.recordatorios.size
            val limites = limitesPara(contexto, gestor, id, eventos, recordatorios)
            val vistas = try {
                construirVistas(contexto, datos, preferencias, limites)
            } catch (t: Throwable) {
                Log.e(ETIQUETA, "No se pudo construir el widget; uso la vista de respaldo", t)
                vistasDeRespaldo(contexto)
            }
            gestor.updateAppWidget(id, vistas)
        }

        ProgramadorRefresco.programarSiguienteAlarma(contexto, datos)
    }

    private fun construirVistas(
        contexto: Context,
        datos: DatosWidgetMaiz,
        preferencias: PreferenciasWidgetMaiz,
        limites: FilasWidget
    ): RemoteViews {
        val vistas = RemoteViews(contexto.packageName, R.layout.widget_panel)

        val esOscuro = when (preferencias.tema) {
            ConstantesWidgetMaiz.TEMA_CLARO -> false
            ConstantesWidgetMaiz.TEMA_OSCURO -> true
            else -> (contexto.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }

        val colorFondo = ContextCompat.getColor(
            contexto,
            if (esOscuro) R.color.fondo_oscuro else R.color.fondo_claro
        )
        val colorTexto = ContextCompat.getColor(
            contexto,
            if (esOscuro) R.color.texto_oscuro else R.color.texto_claro
        )
        val colorSecundario = ContextCompat.getColor(
            contexto,
            R.color.gris_secundario
        )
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
        vistas.setTextViewText(R.id.texto_fecha, formatearFechaHoy())
        vistas.setTextColor(R.id.texto_fecha, colorTexto)
        vistas.setTextViewTextSize(R.id.texto_fecha, TypedValue.COMPLEX_UNIT_PX, tamFecha)

        vistas.setTextColor(R.id.rotulo_proximos, colorSecundario)
        vistas.setTextViewTextSize(R.id.rotulo_proximos, TypedValue.COMPLEX_UNIT_PX, tamRotulo)

        vistas.setInt(R.id.linea_divisoria, "setBackgroundColor", colorDivisor)

        vistas.setTextColor(R.id.rotulo_recordatorios, colorSecundario)
        vistas.setTextViewTextSize(R.id.rotulo_recordatorios, TypedValue.COMPLEX_UNIT_PX, tamRotulo)

        poblarEventos(contexto, vistas, datos.resultadoEventos, colorTexto, colorSecundario, tamTitulo, tamHora, tamVacio, esOscuro, limites)
        poblarRecordatorios(contexto, vistas, datos.resultadoRecordatorios, colorTexto, colorSecundario, tamTitulo, tamHora, tamVacio, esOscuro, limites)

        return vistas
    }

    private fun poblarEventos(
        contexto: Context,
        vistas: RemoteViews,
        resultado: ResultadoEventos,
        colorTexto: Int,
        colorSecundario: Int,
        tamTitulo: Float,
        tamHora: Float,
        tamVacio: Float,
        esOscuro: Boolean,
        limites: FilasWidget
    ) {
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

        if (resultado.eventos.isEmpty()) {
            vistas.setViewVisibility(R.id.mensaje_eventos, View.VISIBLE)
            vistas.setTextViewText(
                R.id.mensaje_eventos,
                contexto.getString(R.string.sin_eventos)
            )
            vistas.setTextColor(R.id.mensaje_eventos, colorSecundario)
            vistas.setTextViewTextSize(R.id.mensaje_eventos, TypedValue.COMPLEX_UNIT_PX, tamVacio)
            idsFilasEventos.forEach { vistas.setViewVisibility(it, View.GONE) }
            return
        }

        vistas.setViewVisibility(R.id.mensaje_eventos, View.GONE)
        val recursoCheck = if (esOscuro) R.drawable.icono_terminar_oscuro else R.drawable.icono_terminar_claro

        for (indice in 0 until ConstantesWidgetMaiz.MAX_FILAS_EVENTOS) {
            if (indice < resultado.eventos.size && indice < limites.eventos) {
                val evento = resultado.eventos[indice]
                vistas.setViewVisibility(idsFilasEventos[indice], View.VISIBLE)
                if (limites.altoFila > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    vistas.setViewLayoutHeight(idsFilasEventos[indice], limites.altoFila, TypedValue.COMPLEX_UNIT_DIP)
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

    private fun poblarRecordatorios(
        contexto: Context,
        vistas: RemoteViews,
        resultado: ResultadoRecordatorios,
        colorTexto: Int,
        colorSecundario: Int,
        tamTitulo: Float,
        tamHora: Float,
        tamVacio: Float,
        esOscuro: Boolean,
        limites: FilasWidget
    ) {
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

        if (resultado.recordatorios.isEmpty()) {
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
        val recursoCasilla = if (esOscuro) R.drawable.casilla_circular_oscuro else R.drawable.casilla_circular_claro

        for (indice in 0 until ConstantesWidgetMaiz.MAX_FILAS_RECORDATORIOS) {
            if (indice < resultado.recordatorios.size && indice < limites.recordatorios) {
                val recordatorio = resultado.recordatorios[indice]
                vistas.setViewVisibility(idsFilasRecordatorios[indice], View.VISIBLE)
                if (limites.altoFila > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    vistas.setViewLayoutHeight(idsFilasRecordatorios[indice], limites.altoFila, TypedValue.COMPLEX_UNIT_DIP)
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

    private fun crearIntentAbrirAjustes(contexto: Context, codigoPeticion: Int): PendingIntent {
        val intent = Intent(contexto, ActividadAjustes::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            contexto,
            codigoPeticion,
            intent,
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
            contexto,
            ConstantesWidgetMaiz.CODIGO_BASE_ABRIR_EVENTO + indice,
            intent,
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
            contexto,
            ConstantesWidgetMaiz.CODIGO_BASE_TERMINAR_EVENTO + indice,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun crearIntentAbrirRecordatorio(contexto: Context, indice: Int): PendingIntent {
        val intentLanzamiento = contexto.packageManager
            .getLaunchIntentForPackage(ConstantesWidgetMaiz.PAQUETE_RECORDATORIO)
            ?: Intent(contexto, ActividadAjustes::class.java)
        intentLanzamiento.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        return PendingIntent.getActivity(
            contexto,
            ConstantesWidgetMaiz.CODIGO_BASE_ABRIR_RECORDATORIO + indice,
            intentLanzamiento,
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
            contexto,
            ConstantesWidgetMaiz.CODIGO_BASE_TERMINAR_RECORDATORIO + indice,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun formatearFechaHoy(): String {
        val formato = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "ES"))
        return formato.format(Date())
    }
}
