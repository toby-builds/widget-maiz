package com.tobybuilds.widgetmaiz

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import java.util.Calendar

class RepositorioWidgetMaiz(private val contexto: Context) {

    fun tienePermiso(permiso: String): Boolean {
        return ContextCompat.checkSelfPermission(
            contexto,
            permiso
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun cargarDatos(): DatosWidgetMaiz {
        val eventos = cargarEventos()
        val recordatorios = cargarRecordatorios()
        return DatosWidgetMaiz(eventos, recordatorios)
    }

    private fun cargarEventos(): ResultadoEventos {
        if (!tienePermiso(ConstantesWidgetMaiz.PERMISO_LEER_EVENTOS)) {
            return ResultadoEventos(tienePermiso = false, eventos = emptyList())
        }

        val ahora = System.currentTimeMillis()
        val hasta = calcularFinDelDia(ahora, diasAdicionales = 7)
        // Desde el principio del dia, no desde ahora: los partidos de la mañana
        // siguen siendo los partidos de hoy y Toby los quiere ver en el mosaico.
        val desde = calcularInicioDelDia(ahora)
        val uri = Uri.parse(ConstantesWidgetMaiz.URI_EVENTOS).buildUpon()
            .appendQueryParameter("desde", desde.toString())
            .appendQueryParameter("hasta", hasta.toString())
            .appendQueryParameter("limite", ConstantesWidgetMaiz.LIMITE_CONSULTA_EVENTOS.toString())
            .build()

        val lista = mutableListOf<EventoWidgetMaiz>()
        try {
            val cursor = contexto.contentResolver.query(uri, null, null, null, null)
            cursor?.use { c ->
                val idxId = c.getColumnIndex("_id")
                val idxTitulo = c.getColumnIndex("titulo")
                val idxInicio = c.getColumnIndex("inicio")
                val idxFin = c.getColumnIndex("fin")
                val idxTodoElDia = c.getColumnIndex("todo_el_dia")
                val idxColor = c.getColumnIndex("color")
                val idxCategoria = c.getColumnIndex("categoria")
                val idxEmojis = c.getColumnIndex("emojis")
                val idxTerminado = c.getColumnIndex("terminado")
                val idxLugar = c.getColumnIndex("lugar")

                while (c.moveToNext() && lista.size < ConstantesWidgetMaiz.MAX_FILAS_EVENTOS) {
                    val terminado = if (idxTerminado >= 0) c.getInt(idxTerminado) == 1 else false
                    if (terminado) continue

                    lista.add(
                        EventoWidgetMaiz(
                            id = if (idxId >= 0) c.getLong(idxId) else 0L,
                            titulo = if (idxTitulo >= 0) c.getString(idxTitulo).orEmpty() else "",
                            inicio = if (idxInicio >= 0) c.getLong(idxInicio) else 0L,
                            fin = if (idxFin >= 0) c.getLong(idxFin) else 0L,
                            todoElDia = if (idxTodoElDia >= 0) c.getInt(idxTodoElDia) == 1 else false,
                            color = if (idxColor >= 0) c.getInt(idxColor) else 0xFF4DA3FF.toInt(),
                            categoria = if (idxCategoria >= 0) c.getString(idxCategoria).orEmpty() else "",
                            emojis = if (idxEmojis >= 0) c.getString(idxEmojis).orEmpty() else "",
                            terminado = false,
                            lugar = if (idxLugar >= 0) c.getString(idxLugar).orEmpty() else ""
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return ResultadoEventos(tienePermiso = false, eventos = emptyList())
        } catch (_: Exception) {
            return ResultadoEventos(tienePermiso = true, eventos = emptyList())
        }

        return ResultadoEventos(tienePermiso = true, eventos = lista)
    }

    private fun cargarRecordatorios(): ResultadoRecordatorios {
        if (!tienePermiso(ConstantesWidgetMaiz.PERMISO_LEER_RECORDATORIOS)) {
            return ResultadoRecordatorios(tienePermiso = false, recordatorios = emptyList())
        }

        val finDeHoy = calcularFinDelDia(System.currentTimeMillis(), diasAdicionales = 0)
        val uri = Uri.parse(ConstantesWidgetMaiz.URI_RECORDATORIOS).buildUpon()
            .appendQueryParameter("completed", "0")
            .appendQueryParameter("due_before", finDeHoy.toString())
            .appendQueryParameter("sort", "due")
            .appendQueryParameter("limit", ConstantesWidgetMaiz.LIMITE_CONSULTA_RECORDATORIOS.toString())
            .build()

        val lista = mutableListOf<RecordatorioWidgetMaiz>()
        try {
            val cursor = contexto.contentResolver.query(uri, null, null, null, null)
            cursor?.use { c ->
                val idxId = c.getColumnIndex("_id")
                val idxTitulo = c.getColumnIndex("title")
                val idxFecha = c.getColumnIndex("due_date")
                val idxTodoElDia = c.getColumnIndex("due_all_day")
                val idxPrioridad = c.getColumnIndex("priority")
                val idxLista = c.getColumnIndex("list_id")
                val idxSoloLectura = c.getColumnIndex("is_read_only")

                while (c.moveToNext() && lista.size < ConstantesWidgetMaiz.MAX_FILAS_RECORDATORIOS) {
                    lista.add(
                        RecordatorioWidgetMaiz(
                            id = if (idxId >= 0) c.getLong(idxId) else 0L,
                            titulo = if (idxTitulo >= 0) c.getString(idxTitulo).orEmpty() else "",
                            fechaLimite = if (idxFecha >= 0) c.getLong(idxFecha) else 0L,
                            todoElDia = if (idxTodoElDia >= 0) c.getInt(idxTodoElDia) == 1 else false,
                            prioridad = if (idxPrioridad >= 0) c.getInt(idxPrioridad) else 0,
                            idLista = if (idxLista >= 0) c.getLong(idxLista) else 0L,
                            soloLectura = if (idxSoloLectura >= 0) c.getInt(idxSoloLectura) == 1 else false
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return ResultadoRecordatorios(tienePermiso = false, recordatorios = emptyList())
        } catch (_: Exception) {
            return ResultadoRecordatorios(tienePermiso = true, recordatorios = emptyList())
        }

        return ResultadoRecordatorios(tienePermiso = true, recordatorios = lista)
    }

    fun terminarEvento(id: Long, inicioMillis: Long) {
        if (!tienePermiso(ConstantesWidgetMaiz.PERMISO_ESCRIBIR_EVENTOS)) return
        try {
            val argumentos = Bundle().apply {
                putLong("inicio", inicioMillis)
            }
            contexto.contentResolver.call(
                Uri.parse(ConstantesWidgetMaiz.URI_LLAMADA_CALENDARIO),
                "terminar",
                id.toString(),
                argumentos
            )
        } catch (_: Exception) {
        }
    }

    fun terminarRecordatorio(id: Long) {
        if (!tienePermiso(ConstantesWidgetMaiz.PERMISO_ESCRIBIR_RECORDATORIOS)) return
        try {
            val uri = Uri.parse("${ConstantesWidgetMaiz.URI_RECORDATORIOS}/$id")
            val valores = ContentValues().apply {
                put("completed_at", System.currentTimeMillis())
            }
            contexto.contentResolver.update(uri, valores, null, null)
        } catch (_: Exception) {
        }
    }

    private fun calcularInicioDelDia(referenciaMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = referenciaMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun calcularFinDelDia(referenciaMillis: Long, diasAdicionales: Int): Long {
        val calendario = Calendar.getInstance().apply {
            timeInMillis = referenciaMillis
            add(Calendar.DAY_OF_YEAR, diasAdicionales)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return calendario.timeInMillis
    }
}
