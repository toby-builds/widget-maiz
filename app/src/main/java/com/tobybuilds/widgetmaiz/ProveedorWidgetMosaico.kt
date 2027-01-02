package com.tobybuilds.widgetmaiz

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.util.Log
import java.util.concurrent.Executors

/**
 * El segundo widget de la app: el mosaico. Comparte datos, permisos y ajustes con el
 * widget de columnas; solo cambia como se pinta.
 */
class ProveedorWidgetMosaico : AppWidgetProvider() {

    private companion object {
        const val CODIGO_ALARMA_MINUTO = 4711
    }

    private val ejecutor = Executors.newSingleThreadExecutor()

    override fun onUpdate(
        contexto: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendiente = goAsync()
        ejecutor.execute {
            try {
                refrescar(contexto.applicationContext)
                // Al colocar el widget, el lanzador todavia no sabe el tamaño real y la
                // primera pintura sale sin semana ni partidos. Se repinta en cuanto lo sabe.
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    try {
                        ActualizadorMosaico.actualizarTodos(contexto.applicationContext)
                    } catch (t: Throwable) {
                        Log.e("WidgetMaizMosaico", "Fallo el segundo pintado", t)
                    }
                }, 2500)
            } finally {
                pendiente.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        contexto: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
        appWidgetId: Int,
        nuevasOpciones: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(contexto, appWidgetManager, appWidgetId, nuevasOpciones)
        refrescar(contexto.applicationContext)
    }

    override fun onReceive(contexto: Context, intent: Intent) {
        super.onReceive(contexto, intent)
        when (intent.action) {
            ConstantesWidgetMaiz.ACCION_DATOS,
            ConstantesWidgetMaiz.ACCION_ALARMA_CAMBIO,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val pendiente = goAsync()
                ejecutor.execute {
                    try {
                        refrescar(contexto.applicationContext)
                    } finally {
                        pendiente.finish()
                    }
                }
            }
        }
    }

    private fun refrescar(contexto: Context) {
        try {
            ActualizadorMosaico.actualizarTodos(contexto)
        } catch (t: Throwable) {
            Log.e("WidgetMaizMosaico", "Fallo el refresco del mosaico", t)
        }
        programarProximoMinuto(contexto)
    }

    // La hora del bloque AHORA la pinta el codigo, asi que hay que repintar en cada
    // minuto: si no, se queda con la hora del ultimo refresco (2 de enero de 2027).
    private fun programarProximoMinuto(contexto: Context) {
        try {
            val gestor = contexto.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val ahora = System.currentTimeMillis()
            val proximo = ahora - ahora % 60_000L + 60_000L + 500L
            val intent = Intent(contexto, ProveedorWidgetMosaico::class.java).apply {
                action = ConstantesWidgetMaiz.ACCION_ALARMA_CAMBIO
            }
            val pendiente = PendingIntent.getBroadcast(
                contexto,
                CODIGO_ALARMA_MINUTO,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            gestor.set(AlarmManager.RTC, proximo, pendiente)
        } catch (t: Throwable) {
            Log.e("WidgetMaizMosaico", "No pude programar el minuto", t)
        }
    }
}
