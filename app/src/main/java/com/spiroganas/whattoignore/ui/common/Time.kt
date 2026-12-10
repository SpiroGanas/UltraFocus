package com.spiroganas.whattoignore.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.spiroganas.whattoignore.R
import com.spiroganas.whattoignore.core.Clock
import com.spiroganas.whattoignore.core.HoursMinutes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Emits the current time now and then every [period], to drive countdowns. */
fun tickerFlow(
    clock: Clock,
    period: Duration = 1.seconds,
): Flow<Long> =
    flow {
        while (true) {
            emit(clock.now())
            delay(period)
        }
    }

/** "1 h 42 m". */
@Composable
fun formatHoursMinutes(value: HoursMinutes): String =
    stringResource(R.string.duration_hours_minutes, value.hours, value.minutes)
