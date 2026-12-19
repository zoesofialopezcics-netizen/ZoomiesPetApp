package com.example.zoomiespetapp.util

import android.os.Handler
import android.os.Looper
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

// Runs slow work (image decoding/compression) off the main thread and delivers the result back on it.
object Background {

    private val executor: ExecutorService = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun <T> run(work: () -> T, onResult: (Result<T>) -> Unit) {
        executor.execute {
            val result = runCatching(work)
            mainHandler.post { onResult(result) }
        }
    }
}
