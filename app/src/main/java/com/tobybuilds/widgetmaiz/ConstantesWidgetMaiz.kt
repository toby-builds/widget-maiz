package com.tobybuilds.widgetmaiz

object ConstantesWidgetMaiz {
    const val PAQUETE_CALENDARIO = "com.calendario.propio.clon.debug"
    const val ACTIVIDAD_EVENTO_CALENDARIO = "org.fossify.calendar.activities.EventActivity"
    const val AUTORIDAD_CALENDARIO = "org.fossify.calendar.widget"
    const val URI_EVENTOS = "content://org.fossify.calendar.widget/v1/eventos"
    const val URI_LLAMADA_CALENDARIO = "content://org.fossify.calendar.widget"

    // La app de Notas de él: se busca la variante que tenga instalada.
    const val PAQUETE_NOTAS = "com.toby.notas"
    const val PAQUETE_NOTAS_PRUEBA = "com.toby.notas.prueba"

    const val PAQUETE_RECORDATORIO = "com.tobybuilds.recordatorio"
    const val URI_RECORDATORIOS = "content://com.tobybuilds.recordatorio.api/v0/tasks"

    const val PERMISO_LEER_EVENTOS = "org.fossify.calendar.permission.READ_WIDGET"
    const val PERMISO_ESCRIBIR_EVENTOS = "org.fossify.calendar.permission.WRITE_WIDGET"
    const val PERMISO_LEER_RECORDATORIOS = "com.tobybuilds.recordatorio.permission.READ_TASKS"
    const val PERMISO_ESCRIBIR_RECORDATORIOS = "com.tobybuilds.recordatorio.permission.WRITE_TASKS"

    // YouVersion (la app de Biblia de Toby) y la version Reina Valera 1909 en bible.com.
    // El id 1718 es el de la RVR09; el enlace abre el pasaje y, si la app esta
    // instalada, Android lo manda a ella.
    const val PAQUETE_YOUVERSION = "com.sirma.mobile.bible.android"
    const val VERSION_YOUVERSION = "1718"
    const val URL_BIBLIA = "https://www.bible.com/bible/"

    const val ACCION_DATOS = "com.tobybuilds.widgetmaiz.DATOS"
    const val ACCION_TERMINAR_EVENTO = "com.tobybuilds.widgetmaiz.ACCION_TERMINAR_EVENTO"
    const val ACCION_TERMINAR_RECORDATORIO = "com.tobybuilds.widgetmaiz.ACCION_TERMINAR_RECORDATORIO"
    const val ACCION_ALARMA_CAMBIO = "com.tobybuilds.widgetmaiz.ALARMA_CAMBIO"

    const val EXTRA_ID = "id"
    const val EXTRA_INICIO = "inicio"

    // Ciudad de fabrica: Santa Rita, estado Zulia, Venezuela.
    const val CIUDAD_POR_DEFECTO = "Santa Rita, Zulia"
    const val LATITUD_POR_DEFECTO = 10.53642
    const val LONGITUD_POR_DEFECTO = -71.51104

    const val CLAVE_CIUDAD = "clima_ciudad"
    const val CLAVE_LATITUD = "clima_latitud"
    const val CLAVE_LONGITUD = "clima_longitud"
    const val CLAVE_CLIMA_TEXTO = "clima_texto"
    const val CLAVE_CLIMA_ACTUALIZADO = "clima_actualizado"
    const val CLAVE_CLIMA_TEMPERATURA = "clima_temperatura"
    const val CLAVE_CLIMA_ESTADO = "clima_estado"
    const val CLAVE_CLIMA_MAXIMA = "clima_maxima"
    const val CLAVE_CLIMA_MINIMA = "clima_minima"
    const val CLAVE_CLIMA_EMOJI = "clima_emoji"

    const val MAX_FILAS_EVENTOS = 5
    const val MAX_FILAS_RECORDATORIOS = 4
    const val LIMITE_CONSULTA_EVENTOS = 12
    const val LIMITE_CONSULTA_RECORDATORIOS = 20

    const val NOMBRE_TRABAJO_PERIODICO = "trabajo_refresco_widget_maiz"

    const val PREFS_NOMBRE = "ajustes_widget_maiz"
    const val CLAVE_TEMA = "tema"
    const val CLAVE_TAMANO_TEXTO = "tamano_texto"

    const val TEMA_AUTOMATICO = "automatico"
    const val TEMA_CLARO = "claro"
    const val TEMA_OSCURO = "oscuro"

    const val TAMANO_NORMAL = "normal"
    const val TAMANO_GRANDE = "grande"

    const val CODIGO_BASE_ABRIR_AJUSTES = 100
    const val CODIGO_BASE_ABRIR_EVENTO = 200
    const val CODIGO_BASE_TERMINAR_EVENTO = 300
    const val CODIGO_BASE_ABRIR_RECORDATORIO = 400
    const val CODIGO_BASE_TERMINAR_RECORDATORIO = 500
    const val CODIGO_ALARMA = 900
}
