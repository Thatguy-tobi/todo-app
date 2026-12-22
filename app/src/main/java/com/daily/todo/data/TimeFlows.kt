package com.daily.todo.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalDateTime

/** The current time, to the minute, updated at the start of each minute while watched. */
fun nowFlow(): Flow<LocalDateTime> = flow {
    while (true) {
        emit(LocalDateTime.now().withSecond(0).withNano(0))
        delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
    }
}.distinctUntilChanged()
