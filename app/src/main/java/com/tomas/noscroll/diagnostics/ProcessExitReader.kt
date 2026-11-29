package com.tomas.noscroll.diagnostics

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi

internal enum class ExitRecordState { CHECKING, AVAILABLE, NO_RECORDS, UNSUPPORTED, UNAVAILABLE }

internal enum class ProcessExitReason {
    UNKNOWN, SELF_EXIT, SIGNAL, LOW_MEMORY, JAVA_CRASH, NATIVE_CRASH, ANR,
    INITIALIZATION_FAILURE, PERMISSION_CHANGE, EXCESSIVE_RESOURCES, STOP_REQUESTED,
    USER_STOPPED, DEPENDENCY_DIED, OTHER, FREEZER, PACKAGE_CHANGED, PACKAGE_UPDATED,
}

/**
 * Sólo categoría y fecha: nunca transportar el objeto del sistema, trazas o descripciones.
 * NoScroll no persiste este resultado ni conoce quién ordenó una detención.
 *
 * EN: Category and timestamp only: never transport the system object, traces or descriptions.
 * NoScroll does not persist this result or know who requested a termination.
 */
internal data class ProcessExitStatus(
    val state: ExitRecordState = ExitRecordState.CHECKING,
    val reason: ProcessExitReason = ProcessExitReason.UNKNOWN,
    val recordedAt: Long? = null,
)

/**
 * Consulta puntual del propio paquete. Llamar fuera del hilo de interfaz: Binder puede tardar.
 * Un resultado vacío no demuestra ausencia de fallos y no explica un proceso aún congelado.
 *
 * EN: One-off query for this package only. Call off the UI thread: Binder may take time.
 * An empty result does not establish that no failure occurred or explain a still-frozen process.
 */
internal class ProcessExitReader(context: Context) {
    private val appContext = context.applicationContext

    fun read(): ProcessExitStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return ProcessExitStatus(ExitRecordState.UNSUPPORTED)
        }
        return try {
            readSupported()
        } catch (_: RuntimeException) {
            // Un error del diagnóstico no debe derribar el servicio que intentamos investigar.
            // EN: A diagnostic failure must not bring down the service being investigated.
            ProcessExitStatus(ExitRecordState.UNAVAILABLE)
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun readSupported(): ProcessExitStatus {
        val manager = appContext.getSystemService(ActivityManager::class.java)
            ?: return ProcessExitStatus(ExitRecordState.UNAVAILABLE)
        val record = manager.getHistoricalProcessExitReasons(appContext.packageName, 0, 1)
            .firstOrNull() ?: return ProcessExitStatus(ExitRecordState.NO_RECORDS)
        return ProcessExitStatus(
            state = ExitRecordState.AVAILABLE,
            reason = classify(record.reason),
            recordedAt = record.timestamp.takeIf { it > 0 },
        )
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun classify(reason: Int): ProcessExitReason {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            when (reason) {
                ApplicationExitInfo.REASON_PACKAGE_UPDATED -> return ProcessExitReason.PACKAGE_UPDATED
                ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> return ProcessExitReason.PACKAGE_CHANGED
            }
        }
        return when (reason) {
            ApplicationExitInfo.REASON_EXIT_SELF -> ProcessExitReason.SELF_EXIT
            ApplicationExitInfo.REASON_SIGNALED -> ProcessExitReason.SIGNAL
            ApplicationExitInfo.REASON_LOW_MEMORY -> ProcessExitReason.LOW_MEMORY
            ApplicationExitInfo.REASON_CRASH -> ProcessExitReason.JAVA_CRASH
            ApplicationExitInfo.REASON_CRASH_NATIVE -> ProcessExitReason.NATIVE_CRASH
            ApplicationExitInfo.REASON_ANR -> ProcessExitReason.ANR
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> ProcessExitReason.INITIALIZATION_FAILURE
            ApplicationExitInfo.REASON_PERMISSION_CHANGE -> ProcessExitReason.PERMISSION_CHANGE
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> ProcessExitReason.EXCESSIVE_RESOURCES
            ApplicationExitInfo.REASON_USER_REQUESTED -> ProcessExitReason.STOP_REQUESTED
            ApplicationExitInfo.REASON_USER_STOPPED -> ProcessExitReason.USER_STOPPED
            ApplicationExitInfo.REASON_DEPENDENCY_DIED -> ProcessExitReason.DEPENDENCY_DIED
            ApplicationExitInfo.REASON_OTHER -> ProcessExitReason.OTHER
            ApplicationExitInfo.REASON_FREEZER -> ProcessExitReason.FREEZER
            else -> ProcessExitReason.UNKNOWN
        }
    }
}
