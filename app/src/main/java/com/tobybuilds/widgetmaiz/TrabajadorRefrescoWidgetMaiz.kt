package com.tobybuilds.widgetmaiz

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class TrabajadorRefrescoWidgetMaiz(
    contexto: Context,
    parametros: WorkerParameters
) : Worker(contexto, parametros) {

    override fun doWork(): Result {
        try {
            ClienteClima.actualizarSiToca(applicationContext)
        } catch (t: Throwable) {
            android.util.Log.e("WidgetMaiz", "Fallo el clima en el trabajador", t)
        }
        ActualizadorMosaico.actualizarTodos(applicationContext)
        ActualizadorGira.actualizarTodos(applicationContext)
        return Result.success()
    }
}
