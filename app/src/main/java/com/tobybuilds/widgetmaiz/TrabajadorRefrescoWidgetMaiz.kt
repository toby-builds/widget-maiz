package com.tobybuilds.widgetmaiz

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class TrabajadorRefrescoWidgetMaiz(
    contexto: Context,
    parametros: WorkerParameters
) : Worker(contexto, parametros) {

    override fun doWork(): Result {
        ActualizadorWidgetMaiz.actualizarTodos(applicationContext)
        return Result.success()
    }
}
