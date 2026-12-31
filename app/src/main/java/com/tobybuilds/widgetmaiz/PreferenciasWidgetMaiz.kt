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
}
