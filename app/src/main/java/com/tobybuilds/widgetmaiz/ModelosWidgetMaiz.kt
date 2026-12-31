package com.tobybuilds.widgetmaiz

data class EventoWidgetMaiz(
    val id: Long,
    val titulo: String,
    val inicio: Long,
    val fin: Long,
    val todoElDia: Boolean,
    val color: Int,
    val categoria: String,
    val emojis: String,
    val terminado: Boolean,
    val lugar: String
)

data class RecordatorioWidgetMaiz(
    val id: Long,
    val titulo: String,
    val fechaLimite: Long,
    val todoElDia: Boolean,
    val prioridad: Int,
    val idLista: Long,
    val soloLectura: Boolean
)

data class ResultadoEventos(
    val tienePermiso: Boolean,
    val eventos: List<EventoWidgetMaiz>
)

data class ResultadoRecordatorios(
    val tienePermiso: Boolean,
    val recordatorios: List<RecordatorioWidgetMaiz>
)

data class DatosWidgetMaiz(
    val resultadoEventos: ResultadoEventos,
    val resultadoRecordatorios: ResultadoRecordatorios
)
