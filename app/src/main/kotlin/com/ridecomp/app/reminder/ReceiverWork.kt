package com.ridecomp.app.reminder

import android.content.BroadcastReceiver
import com.ridecomp.core.source.DispatcherProvider
import com.ridecomp.core.source.Logger
import com.ridecomp.core.util.runCatchingCancellable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/** Runs [work] past `onReceive`. A failure is only logged: opening the app sets the alarms again. */
internal fun <T> T.doWork(tag: String, work: suspend () -> Unit) where T : BroadcastReceiver, T : KoinComponent {
    val logger = get<Logger>()
    val pending = goAsync()
    CoroutineScope(get<DispatcherProvider>().io).launch {
        try {
            runCatchingCancellable { work() }.onFailure { logger.warn(tag, it) { "Reminder failed" } }
        } finally {
            pending.finish()
        }
    }
}
