package com.tobybuilds.widgetmaiz

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ProgramadorRefresco {

    fun programarTrabajoPeriodico(contexto: Context) {
        val peticion = PeriodicWor
kRequestBuilder<TrabajadorRefrescoWidgetMaiz>(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(contexto).enqueueUniquePeriodicWork(
            ConstantesWidgetMaiz.NOMBRE_TRABAJO_PERIODICO,
            ExistingPeriodicWorkPolicy.KEEP,
            peticion
        )
    }

    fun cancelarTrabajoPeriodico(contexto: Context) {
        WorkManager.getInstance(contexto).cancelUniqueWork(
            ConstantesWidgetMaiz.NOMBRE_TRABAJO_PERIODICO
        )
    }

    fun programarSiguienteAlarma(contexto: Context, datos: DatosWidgetMaiz) {
        val ahora = System.currentTimeMillis()
        val candidatos = mutableListOf<Long>()

        candidatos.add(calcularProximaMedianoche(ahora))

        datos.resultadoEventos.eventos.forEach { evento ->
            if (evento.inicio > ahora) candidatos.add(evento.inicio)
            if (evento.fin > ahora) candidatos.add(evento.fin)
        }

        datos.resultadoRecordatorios.recordatorios.forEach { recordatorio ->
            if (recordatorio.fechaLimite > ahora) candidatos.add(recordatorio.fechaLimite)
        }

        val siguienteMomento = candidatos.minOrNull() ?: return

        val intent = Intent(contexto, ProveedorWidgetMaiz::class.java).apply {
            action = ConstantesWidgetMaiz.ACCION_ALARMA_CAMBIO
        }
        val pendiente = PendingIntent.getBroadcast(
            contexto,
            ConstantesWidgetMaiz.CODIGO_ALARMA,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val gestorAlarmas = contexto.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        gestorAlarmas.setAndAllowWhileIdle(AlarmManager.RTC, siguienteMomento, pendiente)
    }

    fun cancelarAlarma(contexto: Context) {
        val intent = Intent(contexto, ProveedorWidgetMaiz::class.java).apply {
            action = ConstantesWidgetMaiz.ACCION_ALARMA_CAMBIO
        }
        val pendiente = PendingIntent.getBroadcast(
            contexto,
            ConstantesWidgetMaiz.CODIGO_ALARMA,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val gestorAlarmas = contexto.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        gestorAlarmas.cancel(pendiente)
    }

    private fun calcularProximaMedianoche(ahora: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = ahora
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 5)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
