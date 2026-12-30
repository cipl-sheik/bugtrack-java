package com.ciplnew.bugtracking.sqlite

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.SupportSQLiteDriver
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.BugTrackTracer
import com.ciplnew.bugtracking.SpanDataConvention
import com.ciplnew.bugtracking.TransactionContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.junit.Before
import org.mockito.Mockito
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class BugTrackSQLiteDriverTest {

  private class Fixture {

    val mockDriver = mock<SQLiteDriver>()
    val mockConnection = mock<SQLiteConnection>()

    fun getSut(fileName: String): BugTrackSQLiteDriver {
      whenever(mockDriver.open(fileName)).thenReturn(mockConnection)
      return BugTrackSQLiteDriver.create(mockDriver) as BugTrackSQLiteDriver
    }
  }

  private val fixture = Fixture()

  @Before
  fun setup() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
  }

  @Test
  fun `create registers SQLiteDriver integration`() {
    assertFalse(BugTrackIntegrationPackageStorage.getInstance().integrations.contains("SQLiteDriver"))
    BugTrackSQLiteDriver.create(fixture.mockDriver)
    assertTrue(BugTrackIntegrationPackageStorage.getInstance().integrations.contains("SQLiteDriver"))
  }

  @Test
  fun `create with non-wrapped driver returns BugTrackSQLiteDriver`() {
    val result = BugTrackSQLiteDriver.create(fixture.mockDriver)
    assertIs<BugTrackSQLiteDriver>(result)
  }

  @Test
  fun `create with already-wrapped driver returns same instance without re-wrapping`() {
    val wrapped = BugTrackSQLiteDriver.create(fixture.mockDriver)
    val doubleWrapped = BugTrackSQLiteDriver.create(wrapped)
    assertSame(wrapped, doubleWrapped)
  }

  @Test
  fun `create with SupportSQLiteDriver bridge returns same instance without wrapping`() {
    val bridge = SupportSQLiteDriver()

    val result = BugTrackSQLiteDriver.create(bridge)

    assertSame(bridge, result)
    assertFalse(result is BugTrackSQLiteDriver)
  }

  @Test
  fun `hasConnectionPool forwards delegate value when supported`() {
    whenever(fixture.mockDriver.hasConnectionPool).thenReturn(true)
    val sut = BugTrackSQLiteDriver.create(fixture.mockDriver) as BugTrackSQLiteDriver
    assertTrue(sut.hasConnectionPool)
  }

  @Test
  fun `hasConnectionPool returns false when delegate throws LinkageError`() {
    whenever(fixture.mockDriver.hasConnectionPool).thenThrow(AbstractMethodError())
    val sut = BugTrackSQLiteDriver.create(fixture.mockDriver) as BugTrackSQLiteDriver
    assertFalse(sut.hasConnectionPool)
  }

  @Test
  fun `hasConnectionPool does not catch non-LinkageErrors`() {
    whenever(fixture.mockDriver.hasConnectionPool).thenThrow(IllegalStateException())
    val sut = BugTrackSQLiteDriver.create(fixture.mockDriver) as BugTrackSQLiteDriver
    assertFailsWith<IllegalStateException> { sut.hasConnectionPool }
  }

  @Test
  fun `open returns BugTrackSQLiteConnection wrapping delegate if wrapping succeeds`() {
    val driver = fixture.getSut("myapp.db")
    val connection = driver.open("myapp.db")
    assertIs<BugTrackSQLiteConnection>(connection)
  }

  @Test
  fun `open returns the unwrapped delegate if wrapping fails`() {
    val brokenScopes = mock<IScopes>()
    val validOptions = BugTrackOptions().apply { dsn = "https://key@bugtracking.io/proj" }
    whenever(brokenScopes.options)
      .thenThrow(RuntimeException("BugTrack options unavailable"))
      .thenReturn(validOptions)

    Mockito.mockStatic(BugTrack::class.java).use { mockedBugTrack ->
      mockedBugTrack.`when`<Any> { BugTrack.getCurrentScopes() }.thenReturn(brokenScopes)

      val driver = fixture.getSut("myapp.db")
      val result = driver.open("myapp.db")

      assertSame(fixture.mockConnection, result)
      verify(fixture.mockDriver).open("myapp.db")
    }
  }

  // Smoke test ensuring all layers are properly wired up.
  @Test
  fun `full stack produces a span with correct metadata`() {
    val scopes = mock<IScopes>()
    val options = BugTrackOptions().apply { dsn = "https://key@bugtracking.io/proj" }
    whenever(scopes.options).thenReturn(options)
    val tracer = BugTrackTracer(TransactionContext("name", "op"), scopes)
    whenever(scopes.span).thenReturn(tracer)

    val mockStatement = mock<SQLiteStatement>()
    whenever(fixture.mockConnection.prepare("SELECT * FROM users")).thenReturn(mockStatement)
    whenever(mockStatement.step()).thenReturn(true, false)

    Mockito.mockStatic(BugTrack::class.java).use { mockedBugTrack ->
      mockedBugTrack.`when`<Any> { BugTrack.getCurrentScopes() }.thenReturn(scopes)

      val driver = fixture.getSut("/data/data/com.example/databases/myapp.db")
      val connection = driver.open("/data/data/com.example/databases/myapp.db")
      val statement = connection.prepare("SELECT * FROM users")

      assertIs<BugTrackSQLiteConnection>(connection)
      assertIs<BugTrackSQLiteStatement>(statement)

      statement.step()
      statement.step()

      val span = tracer.children.firstOrNull()
      assertNotNull(span)
      assertEquals("myapp.db", span.data[SpanDataConvention.DB_NAME_KEY])
    }
  }
}
