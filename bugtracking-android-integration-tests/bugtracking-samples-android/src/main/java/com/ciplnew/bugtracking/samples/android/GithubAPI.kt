package com.ciplnew.bugtracking.samples.android

import com.ciplnew.bugtracking.HttpStatusCodeRange
import com.ciplnew.bugtracking.okhttp.BugTrackOkHttpEventListener
import com.ciplnew.bugtracking.okhttp.BugTrackOkHttpInterceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object GitHubApi {
  private val client =
    OkHttpClient.Builder()
      .eventListener(BugTrackOkHttpEventListener())
      .addInterceptor(
        BugTrackOkHttpInterceptor(
          captureFailedRequests = true,
          failedRequestStatusCodes = listOf(HttpStatusCodeRange(400, 599)),
        ),
      )
      .build()

  private val retrofit =
    Retrofit.Builder()
      .baseUrl("https://api.github.com/")
      .addConverterFactory(GsonConverterFactory.create())
      .client(client)
      .build()

  val service: GitHubService = retrofit.create(GitHubService::class.java)
}
