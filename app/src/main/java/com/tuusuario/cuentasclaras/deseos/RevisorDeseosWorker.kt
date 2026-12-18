package com.tuusuario.cuentasclaras.deseos

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** 1.17: una vez al día y solo con red (ver [RevisorDeseos.programar]). */
@HiltWorker
class RevisorDeseosWorker @AssistedInject constructor(
    @Assisted ctx: Context,
    @Assisted params: WorkerParameters,
    private val revisor: RevisorDeseos,
) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result { runCatching { revisor.revisar() }; return Result.success() }
}
