package technology.lse.godotscrcpy.scrcpy

import android.util.Log
import kotlinx.coroutines.delay
import kotlin.coroutines.cancellation.CancellationException

private const val DEFAULT_RETRY_INTERVAL = 500L // ms

suspend fun <R> retry(
    onRetry: () -> Unit = {},
    retryInterval: Long = DEFAULT_RETRY_INTERVAL,
    block: suspend () -> R
): R {
    while (true) {
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onRetry()
            Log.w(LOG_TAG, "got exception, retrying...", e)
        }
        delay(retryInterval)
    }
}
