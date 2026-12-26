package com.example.drivesync.sync

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters

/**
 * Custom [WorkerFactory] for manual/DI injection of [DriveSyncManager] into [DriveSyncWorker].
 *
 * Manual Application setup:
 * ```kotlin
 * class App : Application(), Configuration.Provider {
 *     override val workManagerConfiguration: Configuration
 *         get() = Configuration.Builder()
 *             .setWorkerFactory(DriveSyncWorkerFactory(appContainer.driveSyncManager))
 *             .build()
 * }
 * ```
 *
 * Hilt integration alternative:
 * 1. Add `androidx.hilt:hilt-work` and `ksp("androidx.hilt:hilt-compiler:...")`.
 * 2. Annotate `DriveSyncWorker` with `@HiltWorker` and `@AssistedInject constructor(
 *    @Assisted appContext: Context, @Assisted params: WorkerParameters, syncManager: DriveSyncManager)`.
 * 3. Inject `HiltWorkerFactory` into `Application` and pass `.setWorkerFactory(workerFactory)`
 *    in `workManagerConfiguration`.
 * 4. Remove the default `WorkManagerInitializer` provider in `AndroidManifest.xml` using
 *    `tools:node="remove"` on `androidx.startup.InitializationProvider` metadata.
 */
class DriveSyncWorkerFactory(
    private val syncManager: DriveSyncManager,
) : WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? {
        return when (workerClassName) {
            DriveSyncWorker::class.java.name -> DriveSyncWorker(
                appContext = appContext,
                workerParams = workerParameters,
                syncManager = syncManager,
            )
            else -> null
        }
    }
}
