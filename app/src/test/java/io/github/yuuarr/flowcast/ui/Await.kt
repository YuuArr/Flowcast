package io.github.yuuarr.flowcast.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Room answers on its own thread, so wait in real time (not the test's virtual time). */
suspend fun <T> Flow<T>.awaitReal(predicate: (T) -> Boolean): T =
    withContext(Dispatchers.Default.limitedParallelism(1)) { withTimeout(5_000) { first(predicate) } }
