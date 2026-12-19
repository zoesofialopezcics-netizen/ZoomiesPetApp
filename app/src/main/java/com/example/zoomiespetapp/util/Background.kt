package com.example.zoomiespetapp.util

import android.os.Handler
import android.os.Looper
import android.os.Process
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max

// Runs slow work (image/video decoding and compression) off the main thread and delivers results back on it.
object Background {

    private val threadCount = max(4, Runtime.getRuntime().availableProcessors().coerceAtMost(6))
    private val nextId = AtomicInteger(1)

    private val executor: ExecutorService = Executors.newFixedThreadPool(
        threadCount,
        ThreadFactory { runnable ->
            Thread(
                {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                    runnable.run()
                },
                "zoomies-bg-${nextId.getAndIncrement()}"
            )
        }
    )

    private val mainHandler = Handler(Looper.getMainLooper())

    fun <T> run(work: () -> T, onResult: (Result<T>) -> Unit): Future<*> =
        executor.submit {
            val result = runCatching(work)
            mainHandler.post { onResult(result) }
        }
}
