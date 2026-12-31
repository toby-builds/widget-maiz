package com.tobybuilds.widgetmaiz

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Pinta las cuatro caras del widget que gira. Cara 1 agenda (sin versiculo),
 * cara 2 foto del album, cara 3 versiculo grande y cara 4 el proximo partido.
 */
object ActualizadorGira {

    private const val ETIQUETA = "WidgetMaizGira"

    fun actualizarTodos(contexto: Context) {
        val gestor = AppWidgetManager.getInstance(contexto) ?: return
        val ids = gestor.getAppWidgetIds(ComponentName(contexto, ProveedorWidgetGira::class.java))
        if (ids.isEmpty()) return
        val preferencias = PreferenciasGira(contexto)
        val repositorio = RepositorioWidgetMaiz(contexto)
        val datos = try {
            repositorio.cargarDatos()
        } catch (t: Throwable) {
            Log.e(ETIQUETA, "No pude leer los datos", t)
            DatosWidgetMaiz(ResultadoEventos(false, emptyList()), ResultadoRecordatorios(false, emptyList()))
        }
        ids.forEach { id ->
            val cara = preferencias.cara
            val vistas = try {
                construir(contexto, datos, preferencias, cara)
            } catch (t: Throwable) {
                Log.e(ETIQUETA, "No pude pintar la cara " + cara, t)
                RemoteViews(contexto.packageName, R.layout.widget_gira_agenda)
            }
            ponerToques(contexto, vistas)
            gestor.updateAppWidget(id, vistas)
        }
    }

    fun pasarALaSiguiente(contexto: Context) {
        val preferencias = PreferenciasGira(contexto)
        preferencias.cara = (preferencias.cara + 1) % ConstantesGira.TOTAL_CARAS
        actualizarTodos(contexto)
    }

    /**
     * Cambio con criterio: si hay partido hoy o algo en la proxima hora se queda en
     * la agenda; despues de las 21:00 se queda en el versiculo. Si no, va rotando.
     */
    fun rotarConCriterio(contexto: Context) {
        val preferencias = PreferenciasGira(contexto)
        val datos = try {
            RepositorioWidgetMaiz(contexto).cargarDatos()
        } catch (_: Throwable) {
            DatosWidgetMaiz(ResultadoEventos(false, emptyList()), ResultadoRecordatorios(false, emptyList()))
        }
        val ahora = System.currentTimeMillis()
        val hayPartidoHoy = datos.resultadoEventos.eventos.any { esDeHoy(it.inicio, ahora) }
        val algoEnLaHora = datos.resultadoEventos.eventos.any { it.inicio in ahora..(ahora + 60L * 60_000L) } ||
            datos.resultadoRecordatorios.recordatorios.any { it.fechaLimite in ahora..(ahora + 60L * 60_000L) }
        val hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        preferencias.cara = when {
            hayPartidoHoy || algoEnLaHora -> ConstantesGira.CARA_AGENDA
            hora >= ConstantesGira.HORA_DEL_VERSICULO -> ConstantesGira.CARA_VERSICULO
            else -> (preferencias.cara + 1) % ConstantesGira.TOTAL_CARAS
        }
        actualizarTodos(contexto)
    }

    private fun esDeHoy(millis: Long, ahora: Long): Boolean {
        val a = Calendar.getInstance().apply { timeInMillis = ahora }
        val b = Calendar.getInstance().apply { timeInMillis = millis }
        return a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR) &&
            a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
    }

    private fun construir(
        contexto: Context,
        datos: DatosWidgetMaiz,
        preferencias: PreferenciasGira,
        cara: Int
    ): RemoteViews = when (cara) {
        ConstantesGira.CARA_FOTO -> caraFoto(contexto, preferencias)
        ConstantesGira.CARA_VERSICULO -> caraVersiculo(contexto, preferencias)
        ConstantesGira.CARA_PARTIDO -> caraPartido(contexto, datos)
        else -> caraAgenda(contexto, datos)
    }

    private fun esOscuro(contexto: Context): Boolean {
        return (contexto.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

    private fun colorTexto(contexto: Context): Int = ContextCompat.getColor(
        contexto,
        if (esOscuro(contexto)) R.color.texto_oscuro else R.color.texto_claro
    )

    private fun caraAgenda(contexto: Context, datos: DatosWidgetMaiz): RemoteViews {
        val vistas = RemoteViews(contexto.packageName, R.layout.widget_gira_agenda)
        val texto = colorTexto(contexto)
        val gris = ContextCompat.getColor(contexto, R.color.gris_secundario)
        vistas.setInt(
            R.id.gira_tarjeta,
            "setBackgroundResource",
            if (esOscuro(contexto)) R.drawable.fondo_tarjeta_oscuro else R.drawable.fondo_tarjeta_claro
        )
        vistas.setTextViewText(R.id.gira_fecha, fechaHoy())
        vistas.setTextColor(R.id.gira_fecha, texto)

        val ahora = System.currentTimeMillis()
        val evento = datos.resultadoEventos.eventos.firstOrNull { it.inicio >= ahora }
        val recordatorio = datos.resultadoRecordatorios.recordatorios.firstOrNull()
        val proximoTitulo = evento?.let {
            ActualizadorWidgetMaiz.tituloLegible(it.titulo, true)
        } ?: recordatorio?.let {
            ActualizadorWidgetMaiz.tituloLegible(it.titulo, true)
        } ?: "Nada más por hoy"
        val proximoHora = when {
            evento != null -> if (evento.todoElDia) contexto.getString(R.string.todo_el_dia) else hora(evento.inicio)
            recordatorio != null && recordatorio.fechaLimite > 0L -> hora(recordatorio.fechaLimite)
            else -> ""
        }
        vistas.setTextViewText(R.id.gira_proximo_titulo, proximoTitulo)
        vistas.setTextColor(R.id.gira_proximo_titulo, texto)
        vistas.setTextViewText(R.id.gira_proximo_hora, proximoHora)
        vistas.setTextColor(R.id.gira_proximo_hora, gris)

        val idsTitulo = intArrayOf(R.id.gira_rec_titulo_0, R.id.gira_rec_titulo_1, R.id.gira_rec_titulo_2)
        val idsHora = intArrayOf(R.id.gira_rec_hora_0, R.id.gira_rec_hora_1, R.id.gira_rec_hora_2)
        val idsFila = intArrayOf(R.id.gira_rec_fila_0, R.id.gira_rec_fila_1, R.id.gira_rec_fila_2)
        val recordatorios = datos.resultadoRecordatorios.recordatorios
        for (indice in idsFila.indices) {
            val item = recordatorios.getOrNull(indice)
            if (item == null) {
                vistas.setViewVisibility(idsFila[indice], View.GONE)
            } else {
                vistas.setViewVisibility(idsFila[indice], View.VISIBLE)
                vistas.setTextViewText(idsTitulo[indice], ActualizadorWidgetMaiz.tituloLegible(item.titulo, true))
                vistas.setTextColor(idsTitulo[indice], texto)
                vistas.setTextViewText(idsHora[indice], if (item.fechaLimite > 0L) hora(item.fechaLimite) else "")
                vistas.setTextColor(idsHora[indice], gris)
            }
        }
        pintarSemana(contexto, vistas, datos, texto, gris)
        return vistas
    }

    private fun pintarSemana(
        contexto: Context,
        vistas: RemoteViews,
        datos: DatosWidgetMaiz,
        texto: Int,
        gris: Int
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
        val idsLetra = intArrayOf(
            R.id.gira_dia_letra_0, R.id.gira_dia_letra_1, R.id.gira_dia_letra_2, R.id.gira_dia_letra_3,
            R.id.gira_dia_letra_4, R.id.gira_dia_letra_5, R.id.gira_dia_letra_6
        )
        val idsNumero = intArrayOf(
            R.id.gira_dia_numero_0, R.id.gira_dia_numero_1, R.id.gira_dia_numero_2, R.id.gira_dia_numero_3,
            R.id.gira_dia_numero_4, R.id.gira_dia_numero_5, R.id.gira_dia_numero_6
        )
        for (indice in 0..6) {
            val dia = (inicio.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, indice) }
            val esHoy = dia.get(Calendar.DAY_OF_YEAR) == hoy.get(Calendar.DAY_OF_YEAR) &&
                dia.get(Calendar.YEAR) == hoy.get(Calendar.YEAR)
            vistas.setTextViewText(idsLetra[indice], letras[indice])
            vistas.setTextColor(idsLetra[indice], gris)
            vistas.setTextViewText(idsNumero[indice], dia.get(Calendar.DAY_OF_MONTH).toString())
            vistas.setTextColor(idsNumero[indice], if (esHoy) texto else gris)
        }
        val partidos = datos.resultadoEventos.eventos.size
        val recordatorios = datos.resultadoRecordatorios.recordatorios.size
        vistas.setTextViewText(
            R.id.gira_resumen,
            partidos.toString() + " partidos · " + recordatorios + " recordatorios"
        )
        vistas.setTextColor(R.id.gira_resumen, gris)
    }

    private fun caraFoto(contexto: Context, preferencias: PreferenciasGira): RemoteViews {
        val vistas = RemoteViews(contexto.packageName, R.layout.widget_gira_foto)
        val foto = FotosAlbum.siguiente(contexto, preferencias.albumes, preferencias.vistas)
        if (foto != null) {
            val mapa = FotosAlbum.miniatura(contexto, foto, 900, 900)
            if (mapa != null) {
                vistas.setImageViewBitmap(R.id.gira_foto, mapa)
                preferencias.marcarVista(foto.id)
            }
        }
        vistas.setTextViewText(R.id.gira_foto_fecha, fechaHoy())
        vistas.setTextColor(R.id.gira_foto_fecha, ContextCompat.getColor(contexto, R.color.texto_oscuro))
        return vistas
    }

    private fun caraVersiculo(contexto: Context, preferencias: PreferenciasGira): RemoteViews {
        val vistas = RemoteViews(contexto.packageName, R.layout.widget_gira_versiculo)
        val foto = FotosAlbum.siguiente(contexto, preferencias.albumes, preferencias.vistas)
        var puesta = false
        if (foto != null) {
            val mapa: Bitmap? = FotosAlbum.miniatura(contexto, foto, 900, 900)
            if (mapa != null) {
                vistas.setImageViewBitmap(R.id.gira_versiculo_foto, mapa)
                preferencias.marcarVista(foto.id)
                puesta = true
            }
        }
        if (!puesta) {
            vistas.setImageViewResource(R.id.gira_versiculo_foto, R.drawable.versiculo_fondo)
        }
        val versiculo = VersiculosMaiz.delDia(contexto)
        val claro = ContextCompat.getColor(contexto, R.color.texto_oscuro)
        if (versiculo == null) {
            vistas.setTextViewText(R.id.gira_versiculo_texto, "")
        } else {
            vistas.setTextViewText(
                R.id.gira_versiculo_rotulo,
                "📖 " + VersiculosMaiz.referenciaBonita(versiculo.referencia) + " · " + VersiculosMaiz.VERSION
            )
            vistas.setTextColor(R.id.gira_versiculo_rotulo, ContextCompat.getColor(contexto, R.color.ambar))
            vistas.setTextViewText(R.id.gira_versiculo_texto, "«" + versiculo.texto + "»")
            vistas.setTextColor(R.id.gira_versiculo_texto, claro)
        }
        return vistas
    }

    private fun caraPartido(contexto: Context, datos: DatosWidgetMaiz): RemoteViews {
        val vistas = RemoteViews(contexto.packageName, R.layout.widget_gira_partido)
        val texto = colorTexto(contexto)
        val gris = ContextCompat.getColor(contexto, R.color.gris_secundario)
        vistas.setInt(
            R.id.gira_partido_tarjeta,
            "setBackgroundResource",
            if (esOscuro(contexto)) R.drawable.fondo_tarjeta_oscuro else R.drawable.fondo_tarjeta_claro
        )
        val ahora = System.currentTimeMillis()
        val partido = datos.resultadoEventos.eventos.firstOrNull { it.inicio >= ahora }
            ?: datos.resultadoEventos.eventos.firstOrNull()
        if (partido == null) {
            vistas.setTextViewText(R.id.gira_partido_local, "Sin partidos")
            vistas.setTextViewText(R.id.gira_partido_visitante, "")
            vistas.setTextViewText(R.id.gira_partido_cuando, "")
            vistas.setTextViewText(R.id.gira_partido_donde, "")
            vistas.setTextColor(R.id.gira_partido_local, texto)
            vistas.setTextColor(R.id.gira_partido_cuando, gris)
            vistas.setTextColor(R.id.gira_partido_donde, gris)
            return vistas
        }
        val nombres = nombresDelPartido(partido.titulo)
        vistas.setTextViewText(R.id.gira_partido_local, nombres.first)
        vistas.setTextColor(R.id.gira_partido_local, texto)
        vistas.setTextViewText(R.id.gira_partido_visitante, nombres.second)
        vistas.setTextColor(R.id.gira_partido_visitante, texto)
        vistas.setTextViewText(R.id.gira_partido_escudos, partido.emojis)
        val cuando = fechaLarga(partido.inicio) + " · " + if (partido.todoElDia) {
            contexto.getString(R.string.todo_el_dia)
        } else {
            hora(partido.inicio)
        }
        vistas.setTextViewText(R.id.gira_partido_cuando, cuando)
        vistas.setTextColor(R.id.gira_partido_cuando, gris)
        vistas.setTextViewText(
            R.id.gira_partido_donde,
            if (partido.lugar.isBlank()) partido.categoria else partido.lugar
        )
        vistas.setTextColor(R.id.gira_partido_donde, gris)
        return vistas
    }

    private fun nombresDelPartido(titulo: String): Pair<String, String> {
        val limpio = titulo.substringAfter("·").substringAfter("·").trim()
        val partes = limpio.split(" vs ", " v ", " - ")
        return if (partes.size >= 2) {
            partes[0].trim() to partes[1].trim()
        } else {
            limpio to ""
        }
    }

    private fun ponerToques(contexto: Context, vistas: RemoteViews) {
        val siguiente = Intent(contexto, ProveedorWidgetGira::class.java).apply {
            action = ConstantesGira.ACCION_SIGUIENTE
        }
        val pendiente = PendingIntent.getBroadcast(
            contexto, 960, siguiente,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        vistas.setOnClickPendingIntent(R.id.gira_raiz, pendiente)

        val ajustes = Intent(contexto, ActividadAjustesGira::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pendienteAjustes = PendingIntent.getActivity(
            contexto, 961, ajustes,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        vistas.setOnClickPendingIntent(R.id.gira_ajustes, pendienteAjustes)
    }

    private fun hora(millis: Long): String =
        SimpleDateFormat("h:mm a", Locale("es", "ES")).format(Date(millis))

    private fun fechaLarga(millis: Long): String =
        SimpleDateFormat("EEEE d 'de' MMMM", Locale("es", "ES")).format(Date(millis))

    private fun fechaHoy(): String {
        val formato = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "ES"))
        val texto = formato.format(Date())
        return texto.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("es", "ES")) else it.toString() }
    }
}
