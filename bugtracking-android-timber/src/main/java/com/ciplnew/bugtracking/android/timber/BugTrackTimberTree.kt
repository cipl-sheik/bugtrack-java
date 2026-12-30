package com.ciplnew.bugtracking.android.timber

import android.util.Log
import com.ciplnew.bugtracking.Breadcrumb
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.BugTrackAttribute
import com.ciplnew.bugtracking.BugTrackAttributes
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.BugTrackLogLevel
import com.ciplnew.bugtracking.logger.BugTrackLogParameters
import com.ciplnew.bugtracking.protocol.Message
import timber.log.Timber

/** BugTrack Timber tree which is responsible to capture events via Timber */
@Suppress("TooManyFunctions") // we have to override all methods to be able to tweak logging
public class BugTrackTimberTree(
  private val scopes: IScopes,
  private val minEventLevel: BugTrackLevel,
  private val minBreadcrumbLevel: BugTrackLevel,
  private val minLogLevel: BugTrackLogLevel = BugTrackLogLevel.INFO,
) : Timber.Tree() {
  private val pendingTag = ThreadLocal<String?>()

  private fun retrieveTag(): String? {
    val tag = pendingTag.get()
    if (tag != null) {
      this.pendingTag.remove()
    }
    return tag
  }

  /** Log a verbose message with optional format args. */
  override fun v(message: String?, vararg args: Any?) {
    super.v(message, *args)
    logWithBugTrack(Log.VERBOSE, null, message, *args)
  }

  /** Log a verbose exception and a message with optional format args. */
  override fun v(t: Throwable?, message: String?, vararg args: Any?) {
    super.v(t, message, *args)
    logWithBugTrack(Log.VERBOSE, t, message, *args)
  }

  /** Log a verbose exception. */
  override fun v(t: Throwable?) {
    super.v(t)
    logWithBugTrack(Log.VERBOSE, t, null)
  }

  /** Log a debug message with optional format args. */
  override fun d(message: String?, vararg args: Any?) {
    super.d(message, *args)
    logWithBugTrack(Log.DEBUG, null, message, *args)
  }

  /** Log a debug exception and a message with optional format args. */
  override fun d(t: Throwable?, message: String?, vararg args: Any?) {
    super.d(t, message, *args)
    logWithBugTrack(Log.DEBUG, t, message, *args)
  }

  /** Log a debug exception. */
  override fun d(t: Throwable?) {
    super.d(t)
    logWithBugTrack(Log.DEBUG, t, null)
  }

  /** Log an info message with optional format args. */
  override fun i(message: String?, vararg args: Any?) {
    super.i(message, *args)
    logWithBugTrack(Log.INFO, null, message, *args)
  }

  /** Log an info exception and a message with optional format args. */
  override fun i(t: Throwable?, message: String?, vararg args: Any?) {
    super.i(t, message, *args)
    logWithBugTrack(Log.INFO, t, message, *args)
  }

  /** Log an info exception. */
  override fun i(t: Throwable?) {
    super.i(t)
    logWithBugTrack(Log.INFO, t, null)
  }

  /** Log a warning message with optional format args. */
  override fun w(message: String?, vararg args: Any?) {
    super.w(message, *args)
    logWithBugTrack(Log.WARN, null, message, *args)
  }

  /** Log a warning exception and a message with optional format args. */
  override fun w(t: Throwable?, message: String?, vararg args: Any?) {
    super.w(t, message, *args)
    logWithBugTrack(Log.WARN, t, message, *args)
  }

  /** Log a warning exception. */
  override fun w(t: Throwable?) {
    super.w(t)
    logWithBugTrack(Log.WARN, t, null)
  }

  /** Log an error message with optional format args. */
  override fun e(message: String?, vararg args: Any?) {
    super.e(message, *args)
    logWithBugTrack(Log.ERROR, null, message, *args)
  }

  /** Log an error exception and a message with optional format args. */
  override fun e(t: Throwable?, message: String?, vararg args: Any?) {
    super.e(t, message, *args)
    logWithBugTrack(Log.ERROR, t, message, *args)
  }

  /** Log an error exception. */
  override fun e(t: Throwable?) {
    super.e(t)
    logWithBugTrack(Log.ERROR, t, null)
  }

  /** Log an assert message with optional format args. */
  override fun wtf(message: String?, vararg args: Any?) {
    super.wtf(message, *args)
    logWithBugTrack(Log.ASSERT, null, message, *args)
  }

  /** Log an assert exception and a message with optional format args. */
  override fun wtf(t: Throwable?, message: String?, vararg args: Any?) {
    super.wtf(t, message, *args)
    logWithBugTrack(Log.ASSERT, t, message, *args)
  }

  /** Log an assert exception. */
  override fun wtf(t: Throwable?) {
    super.wtf(t)
    logWithBugTrack(Log.ASSERT, t, null)
  }

  /** Log at `priority` a message with optional format args. */
  override fun log(priority: Int, message: String?, vararg args: Any?) {
    super.log(priority, message, *args)
    logWithBugTrack(priority, null, message, *args)
  }

  /** Log at `priority` an exception and a message with optional format args. */
  override fun log(priority: Int, t: Throwable?, message: String?, vararg args: Any?) {
    super.log(priority, t, message, *args)
    logWithBugTrack(priority, t, message, *args)
  }

  /** Log at `priority` an exception. */
  override fun log(priority: Int, t: Throwable?) {
    super.log(priority, t)
    logWithBugTrack(priority, t, null)
  }

  override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
    pendingTag.set(tag)
  }

  private fun logWithBugTrack(
    priority: Int,
    throwable: Throwable?,
    message: String?,
    vararg args: Any?,
  ) {
    val tag = retrieveTag()

    if (message.isNullOrEmpty() && throwable == null) {
      return // Swallow message if it's null and there's no throwable
    }

    val level = getBugTrackLevel(priority)
    val logLevel = getBugTrackLogLevel(priority)
    val bugtrackingMessage =
      Message().apply {
        this.message = message
        if (!message.isNullOrEmpty() && args.isNotEmpty()) {
          this.formatted = message.format(*args)
        }
        this.params = args.map { it.toString() }
      }

    captureEvent(level, tag, bugtrackingMessage, throwable)
    addBreadcrumb(level, bugtrackingMessage, throwable)
    addLog(logLevel, message, tag, throwable, *args)
  }

  /** do not log if it's lower than min. required level. */
  private fun isLoggable(level: BugTrackLevel, minLevel: BugTrackLevel): Boolean =
    level.ordinal >= minLevel.ordinal

  /** do not log if it's lower than min. required level. */
  private fun isLoggable(level: BugTrackLogLevel, minLevel: BugTrackLogLevel): Boolean =
    level.ordinal >= minLevel.ordinal

  /** Captures an event with the given attributes */
  private fun captureEvent(
    bugtrackingLevel: BugTrackLevel,
    tag: String?,
    msg: Message,
    throwable: Throwable?,
  ) {
    if (isLoggable(bugtrackingLevel, minEventLevel)) {
      val bugtrackingEvent =
        BugTrackEvent().apply {
          level = bugtrackingLevel
          throwable?.let { setThrowable(it) }
          tag?.let { setTag("TimberTag", it) }
          message = msg
          logger = "Timber"
        }

      scopes.captureEvent(bugtrackingEvent)
    }
  }

  /** Adds a breadcrumb */
  private fun addBreadcrumb(bugtrackingLevel: BugTrackLevel, msg: Message, throwable: Throwable?) {
    // checks the breadcrumb level
    if (isLoggable(bugtrackingLevel, minBreadcrumbLevel)) {
      val throwableMsg = throwable?.message
      val breadCrumb =
        when {
          msg.message != null ->
            Breadcrumb().apply {
              level = bugtrackingLevel
              category = "Timber"
              message = msg.formatted ?: msg.message
            }
          throwableMsg != null -> Breadcrumb.error(throwableMsg).apply { category = "exception" }
          else -> null
        }

      breadCrumb?.let { scopes.addBreadcrumb(it) }
    }
  }

  /** Send a BugTrack Logs */
  private fun addLog(
    bugtrackingLogLevel: BugTrackLogLevel,
    msg: String?,
    tag: String?,
    throwable: Throwable?,
    vararg args: Any?,
  ) {
    if (!scopes.options.logs.isEnabled) {
      return
    }

    // checks the log level
    if (isLoggable(bugtrackingLogLevel, minLogLevel)) {
      val attributes = tag?.let {
        BugTrackAttributes.of(BugTrackAttribute.stringAttribute("timber.tag", tag))
      }
      val params = BugTrackLogParameters.create(attributes)
      params.origin = "auto.log.timber"

      val throwableMsg = throwable?.message
      when {
        msg != null && throwableMsg != null ->
          scopes.logger().log(bugtrackingLogLevel, params, "$msg\n$throwableMsg", *args)
        msg != null -> scopes.logger().log(bugtrackingLogLevel, params, msg, *args)
        throwableMsg != null -> scopes.logger().log(bugtrackingLogLevel, params, throwableMsg, *args)
      }
    }
  }

  /** Converts from Timber priority to BugTrackLevel. Fallback to BugTrackLevel.DEBUG. */
  private fun getBugTrackLevel(priority: Int): BugTrackLevel =
    when (priority) {
      Log.ASSERT -> BugTrackLevel.FATAL
      Log.ERROR -> BugTrackLevel.ERROR
      Log.WARN -> BugTrackLevel.WARNING
      Log.INFO -> BugTrackLevel.INFO
      Log.DEBUG -> BugTrackLevel.DEBUG
      Log.VERBOSE -> BugTrackLevel.DEBUG
      else -> BugTrackLevel.DEBUG
    }

  /** Converts from Timber priority to BugTrackLogLevel. Fallback to BugTrackLogLevel.DEBUG. */
  private fun getBugTrackLogLevel(priority: Int): BugTrackLogLevel {
    return when (priority) {
      Log.ASSERT -> BugTrackLogLevel.FATAL
      Log.ERROR -> BugTrackLogLevel.ERROR
      Log.WARN -> BugTrackLogLevel.WARN
      Log.INFO -> BugTrackLogLevel.INFO
      Log.DEBUG -> BugTrackLogLevel.DEBUG
      Log.VERBOSE -> BugTrackLogLevel.TRACE
      else -> BugTrackLogLevel.DEBUG
    }
  }
}
