package com.tobybuilds.widgetmaiz

import android.content.Context

class PreferenciasWidgetMaiz(contexto: Context) {
    private val preferencias = contexto.getSharedPreferences(
        ConstantesWidgetMaiz.PREFS_NOMBRE,
        Context.MODE_PRIVATE
    )

    var tema: String
        get() = preferencias.getString(
            ConstantesWidgetMaiz.CLAVE_TEMA,
            ConstantesWidgetMaiz.TEMA_AUTOMATICO
        ) ?: ConstantesWidgetMaiz.TEMA_AUTOMATICO
        set(valor) {
            preferencias.edit().putString(ConstantesWidgetMaiz.CLAVE_TEMA, valor).apply()
        }

    var tamanoTexto: String
        get() = preferencias.getString(
            ConstantesWidgetMaiz.CLAVE_TAMANO_TEXTO,
            ConstantesWidgetMaiz.TAMANO_NORMAL
        ) ?: ConstantesWidgetMaiz.TAMANO_NORMAL
        set(valor) {
            preferencias.edit().putString(ConstantesWidgetMaiz.CLAVE_TAMANO_TEXTO, valor).apply()
        }

    var climaCiudad: String
        get() = preferencias.getString(
            ConstantesWidgetMaiz.CLAVE_CIUDAD,
            ConstantesWidgetMaiz.CIUDAD_POR_DEFECTO
        ) ?: ConstantesWidgetMaiz.CIUDAD_POR_DEFECTO
        set(valor) {
            preferencias.edit().putString(ConstantesWidgetMaiz.CLAVE_CIUDAD, valor).apply()
        }

    var climaLatitud: Double
        get() = preferencias.getFloat(
            ConstantesWidgetMaiz.CLAVE_LATITUD,
            ConstantesWidgetMaiz.LATITUD_POR_DEFECTO.toFloat()
        ).toDouble()
        set(valor) {
            preferencias.edit().putFloat(ConstantesWidgetMaiz.CLAVE_LATITUD, valor.toFloat()).apply()
        }

    var climaLongitud: Double
        get() = preferencias.getFloat(
            ConstantesWidgetMaiz.CLAVE_LONGITUD,
            ConstantesWidgetMaiz.LONGITUD_POR_DEFECTO.toFloat()
        ).toDouble()
        set(valor) {
            preferencias.edit().putFloat(ConstantesWidgetMaiz.CLAVE_LONGITUD, valor.toFloat()).apply()
        }

    var climaTexto: String
        get() = preferencias.getString(ConstantesWidgetMaiz.CLAVE_CLIMA_TEXTO, "") ?: ""
        set(valor) {
            preferencias.edit().putString(ConstantesWidgetMaiz.CLAVE_CLIMA_TEXTO, valor).apply()
        }

    var climaTemperatura: Int
        get() = preferencias.getInt(ConstantesWidgetMaiz.CLAVE_CLIMA_TEMPERATURA, 0)
        set(valor) {
            preferencias.edit().putInt(ConstantesWidgetMaiz.CLAVE_CLIMA_TEMPERATURA, valor).apply()
        }

    var climaEstado: String
        get() = preferencias.getString(ConstantesWidgetMaiz.CLAVE_CLIMA_ESTADO, "") ?: ""
        set(valor) {
            preferencias.edit().putString(ConstantesWidgetMaiz.CLAVE_CLIMA_ESTADO, valor).apply()
        }

    var climaMaxima: Int
        get() = preferencias.getInt(ConstantesWidgetMaiz.CLAVE_CLIMA_MAXIMA, 0)
        set(valor) {
            preferencias.edit().putInt(ConstantesWidgetMaiz.CLAVE_CLIMA_MAXIMA, valor).apply()
        }

    var climaMinima: Int
        get() = preferencias.getInt(ConstantesWidgetMaiz.CLAVE_CLIMA_MINIMA, 0)
        set(valor) {
            preferencias.edit().putInt(ConstantesWidgetMaiz.CLAVE_CLIMA_MINIMA, valor).apply()
        }

    var climaEmoji: String
        get() = preferencias.getString(ConstantesWidgetMaiz.CLAVE_CLIMA_EMOJI, "") ?: ""
        set(valor) {
            preferencias.edit().putString(ConstantesWidgetMaiz.CLAVE_CLIMA_EMOJI, valor).apply()
        }

    var climaActualizado: Long
        get() = preferencias.getLong(ConstantesWidgetMaiz.CLAVE_CLIMA_ACTUALIZADO, 0L)
        set(valor) {
            preferencias.edit().putLong(ConstantesWidgetMaiz.CLAVE_CLIMA_ACTUALIZADO, valor).apply()
        }
}
