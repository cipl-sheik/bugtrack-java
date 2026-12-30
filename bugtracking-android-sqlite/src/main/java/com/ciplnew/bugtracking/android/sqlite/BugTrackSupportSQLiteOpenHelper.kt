package com.ciplnew.bugtracking.android.sqlite

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper

/**
 * The BugTrack's [BugTrackSupportSQLiteOpenHelper], it will automatically add a span out of the active
 * span bound to the scope for each database query. It's a wrapper around an instance of
 * [SupportSQLiteOpenHelper].
 *
 * You can wrap your custom [SupportSQLiteOpenHelper] instance with
 * `BugTrackSupportSQLiteOpenHelper(myHelper)`. If you're using the BugTrack Android Gradle plugin, this
 * will be applied automatically.
 *
 * Usage - wrap your custom [SupportSQLiteOpenHelper] instance in [BugTrackSupportSQLiteOpenHelper]
 *
 * ```
 * val openHelper = BugTrackSupportSQLiteOpenHelper.create(myOpenHelper)
 * ```
 *
 * If you use Room you can wrap the default [FrameworkSQLiteOpenHelperFactory]:
 * ```
 * val database = Room.databaseBuilder(context, MyDatabase::class.java, "dbName")
 *     .openHelperFactory { configuration ->
 *         BugTrackSupportSQLiteOpenHelper.create(FrameworkSQLiteOpenHelperFactory().create(configuration))
 *     }
 *     ...
 *     .build()
 * ```
 *
 * @param delegate The [SupportSQLiteOpenHelper] instance to delegate calls to.
 */
public class BugTrackSupportSQLiteOpenHelper
private constructor(private val delegate: SupportSQLiteOpenHelper) :
  SupportSQLiteOpenHelper by delegate {
  private val spans = OpenHelperSpans(databaseName = delegate.databaseName)

  private val bugtrackingWritableDatabase: SupportSQLiteDatabase by lazy {
    BugTrackSupportSQLiteDatabase(delegate.writableDatabase, spans)
  }

  private val bugtrackingReadableDatabase: SupportSQLiteDatabase by lazy {
    BugTrackSupportSQLiteDatabase(delegate.readableDatabase, spans)
  }

  override val writableDatabase: SupportSQLiteDatabase
    get() = bugtrackingWritableDatabase

  override val readableDatabase: SupportSQLiteDatabase
    get() = bugtrackingReadableDatabase

  public companion object {
    // @JvmStatic is needed to let this method be accessed by our gradle plugin
    @JvmStatic
    public fun create(delegate: SupportSQLiteOpenHelper): SupportSQLiteOpenHelper =
      if (delegate is BugTrackSupportSQLiteOpenHelper) {
        delegate
      } else {
        BugTrackSupportSQLiteOpenHelper(delegate)
      }
  }
}
