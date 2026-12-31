package com.tobybuilds.widgetmaiz

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import java.util.Calendar

/**
 * El widget que gira: cuatro caras (agenda, foto del album, versiculo y proximo
 * partido). Cambia al desbloquear, cada hora o al tocarlo, segun lo que él escoja.
 * Sin servicios encendidos: el cambio por hora es una alarma que se reprograma sola.
 */
class ProveedorWidgetGira : AppWidgetProvider() {

    override fun onUpdate(
        contexto: Context,
        gestor: AppWidgetManager,
        ids: IntArray
    ) {
        ActualizadorGira.actualizarTodos(contexto.applicationContext)
        programarAlarma(contexto.applicationContext)
    }

    override fun onReceive(contexto: Context, intent: Intent) {
        super.onReceive(contexto, intent)
        val app = contexto.applicationContext
        when (intent.action) {
            ConstantesGira.ACCION_SIGUIENTE -> {
                ActualizadorGira.pasarALaSiguiente(app)
            }
            ConstantesGira.ACCION_ALARMA -> {
                ActualizadorGira.rotarConCriterio(app)
                programarAlarma(app)
            }
            Intent.ACTION_USER_PRESENT -> {
                if (PreferenciasGira(app).modo == ConstantesGira.MODO_DESBLOQUEO) {
                    ActualizadorGira.rotarConCriterio(app)
                }
            }
            ConstantesWidgetMaiz.ACCION_DATOS,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                ActualizadorGira.actualizarTodos(app)
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                programarAlarma(app)
                ActualizadorGira.actualizarTodos(app)
            }
        }
    }

    override fun onDisabled(contexto: Context) {
        super.onDisabled(contexto)
        cancelarAlarma(contexto.applicationContext)
    }

    companion object {
        private const val ETIQUETA = "WidgetMaizGira"

        fun hayWidget(contexto: Context): Boolean {
            val gestor = AppWidgetManager.getInstance(contexto) ?: return false
            val ids = gestor.getAppWidgetIds(ComponentName(contexto, ProveedorWidgetGira::class.java))
            return ids.isNotEmpty()
        }

        fun programarAlarma(contexto: Context) {
            val preferencias = PreferenciasGira(contexto)
            if (preferencias.modo != ConstantesGira.MODO_HORA || !hayWidget(contexto)) {
                cancelarAlarma(contexto)
                return
            }
            val gestor = contexto.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val cuando = System.currentTimeMillis() + ConstantesGira.MINUTOS_ALARMA * 60_000L
            try {
                gestor.set(AlarmManager.RTC, cuando, intentAlarma(contexto))
            } catch (t: Throwable) {
                Log.e(ETIQUETA, "No pude programar la alarma", t)
            }
        }

        fun cancelarAlarma(contexto: Context) {
            val gestor = contexto.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            try {
                gestor.cancel(intentAlarma(contexto))
            } catch (_: Throwable) {
            }
        }

        private fun intentAlarma(contexto: Context): PendingIntent {
            val intent = Intent(contexto, ProveedorWidgetGira::class.java).apply {
                action = ConstantesGira.ACCION_ALARMA
            }
            return PendingIntent.getBroadcast(
                contexto, 950, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        /** A media noche, para que el versiculo del dia cambie solo. */
        fun proximaMedianoche(): Long {
            val calendario = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 5)
                set(Calendar.SECOND, 0)
            }
            return calendario.timeInMillis
        }
    }
}
