package com.ciplnew.bugtracking.spring.jakarta.cache

import com.ciplnew.bugtracking.IScopes
import kotlin.test.Test
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.mockito.kotlin.mock
import org.springframework.cache.CacheManager

class BugTrackCacheBeanPostProcessorTest {

  private val scopes: IScopes = mock()

  @Test
  fun `wraps CacheManager beans in BugTrackCacheManagerWrapper`() {
    val cacheManager = mock<CacheManager>()
    val processor = BugTrackCacheBeanPostProcessor()

    val result = processor.postProcessAfterInitialization(cacheManager, "cacheManager")

    assertTrue(result is BugTrackCacheManagerWrapper)
  }

  @Test
  fun `does not double-wrap BugTrackCacheManagerWrapper`() {
    val delegate = mock<CacheManager>()
    val alreadyWrapped = BugTrackCacheManagerWrapper(delegate, scopes)
    val processor = BugTrackCacheBeanPostProcessor()

    val result = processor.postProcessAfterInitialization(alreadyWrapped, "cacheManager")

    assertSame(alreadyWrapped, result)
  }

  @Test
  fun `does not wrap non-CacheManager beans`() {
    val someBean = "not a cache manager"
    val processor = BugTrackCacheBeanPostProcessor()

    val result = processor.postProcessAfterInitialization(someBean, "someBean")

    assertSame(someBean, result)
  }
}
