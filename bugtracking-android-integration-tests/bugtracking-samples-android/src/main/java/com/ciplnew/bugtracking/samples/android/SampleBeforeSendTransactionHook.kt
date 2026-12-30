package com.ciplnew.bugtracking.samples.android

import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.protocol.BugTrackTransaction
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Owns the single global beforeSendTransaction hook used by sample screens that inspect finished
 * transactions.
 *
 * Multiple sample activities can overlap briefly during configuration changes or relaunches. If
 * each screen installs and restores its own callback, a later uninstall can resurrect a stale
 * wrapper callback that still retains dead state and drops the original callback chain.
 *
 * Keep one stable callback installed and let sample screens register lightweight listeners against
 * it instead.
 */
internal object SampleBeforeSendTransactionHook {

  private val listeners = CopyOnWriteArrayList<(BugTrackTransaction, String?) -> Unit>()

  @Volatile private var installedCallback: BugTrackOptions.BeforeSendTransactionCallback? = null
  @Volatile private var previousCallback: BugTrackOptions.BeforeSendTransactionCallback? = null

  fun installIfNeeded(options: BugTrackOptions) {
    if (installedCallback != null) {
      return
    }

    synchronized(this) {
      if (installedCallback != null) {
        return
      }

      previousCallback = options.beforeSendTransaction
      val callback = BugTrackOptions.BeforeSendTransactionCallback { transaction, hint ->
        val previous = previousCallback

        val processedTransaction =
          if (previous == null) {
            transaction
          } else {
            previous.execute(transaction, hint)
          }

        processedTransaction?.let { processed ->
          listeners.forEach { listener ->
            try {
              listener(processed, options.dsn)
            } catch (e: RuntimeException) {
              options.logger.log(
                com.ciplnew.bugtracking.BugTrackLevel.ERROR,
                "Sample transaction listener failed.",
                e,
              )
            }
          }
        }

        processedTransaction
      }

      installedCallback = callback
      options.beforeSendTransaction = callback
    }
  }

  fun addListener(listener: (BugTrackTransaction, String?) -> Unit) {
    listeners.addIfAbsent(listener)
  }

  fun removeListener(listener: (BugTrackTransaction, String?) -> Unit) {
    listeners.remove(listener)
  }
}
