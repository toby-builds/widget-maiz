package com.tobybuilds.widgetmaiz

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.util.Log
import java.util.concurrent.Executors

class ProveedorWidgetMaiz : AppWidgetProvider() {

    private val ejecutor = Executors.newSingleThreadExecutor()

    override fun onEnabled(contexto: Context) {
        super.onEnabled(contexto)
        ProgramadorRefresco.programarTrabajoPeriodico(contexto)
    }

    override fun onDisabled(contexto: Context) {
        super.onDisabled(contexto)
        ProgramadorRefresco.cancelarTrabajoPeriodico(contexto)
        ProgramadorRefresco.cancelarAlarma(contexto)
    }

    override fun onUpdate(
        contexto: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val resultadoPendiente = goAsync()
        ejecutor.execute {
            try {
                refrescarSeguro(contexto.applicationContext)
            } finally {
                resultadoPendiente.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        contexto: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        nuevasOpciones: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(contexto, appWidgetManager, appWidgetId, nuevasOpciones)
        refrescarSeguro(contexto.applicationContext)
    }

    override fun onReceive(contexto: Context, intent: Intent) {
        super.onReceive(contexto, intent)

        when (intent.action) {
            ConstantesWidgetMaiz.ACCION_DATOS,
            ConstantesWidgetMaiz.ACCION_ALARMA_CAMBIO,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val resultadoPendiente = goAsync()
                ejecutor.execute {
                    try {
                        ProgramadorRefresco.programarTrabajoPeriodico(contexto.applicationContext)
                        refrescarSeguro(contexto.applicationContext)
                    } finally {
                        resultadoPendiente.finish()
                    }
                }
            }

            ConstantesWidgetMaiz.ACCION_TERMINAR_EVENTO -> {
                val id = intent.getLongExtra(ConstantesWidgetMaiz.EXTRA_ID, -1L)
                val inicio = intent.getLongExtra(ConstantesWidgetMaiz.EXTRA_INICIO, 0L)
                val resultadoPendiente = goAsync()
                ejecutor.execute {
                    try {
                        if (id >= 0L) {
                            RepositorioWidgetMaiz(contexto.applicationContext).terminarEvento(id, inicio)
                        }
                        refrescarSeguro(contexto.applicationContext)
                    } finally {
                        resultadoPendiente.finish()
                    }
                }
            }

            ConstantesWidgetMaiz.ACCION_TERMINAR_RECORDATORIO -> {
                val id = intent.getLongExtra(ConstantesWidgetMaiz.EXTRA_ID, -1L)
                val resultadoPendiente = goAsync()
                ejecutor.execute {
                    try {
                        if (id >= 0L) {
                            RepositorioWidgetMaiz(contexto.applicationContext).terminarRecordatorio(id)
                        }
                        refrescarSeguro(contexto.applicationContext)
                    } finally {
                        resultadoPendiente.finish()
                    }
                }
            }
        }
    }
}

private fun ProveedorWidgetMaiz.refrescarSeguro(contexto: Context) {
    try {
        ActualizadorWidgetMaiz.actualizarTodos(contexto)
    } catch (t: Throwable) {
        Log.e("WidgetMaiz", "Fallo el refresco del widget", t)
    }
}
