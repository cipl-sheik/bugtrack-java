package com.ciplnew.bugtracking.samples.ktorClient

import io.ktor.client.*
import io.ktor.client.engine.java.*
import io.ktor.client.request.*
import com.ciplnew.bugtracking.HttpStatusCodeRange
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.TransactionOptions
import com.ciplnew.bugtracking.ktorClient.BugTrackKtorClientPlugin
import kotlinx.coroutines.runBlocking

fun main() {
  BugTrack.init { options ->
    options.dsn = "https://502f25099c204a2fbf4cb16edc5975d1@o447951.ingest.bugtracking.io/5428563"
    options.isDebug = true
    options.isSendDefaultPii = true
    options.tracesSampleRate = 1.0
    options.addInAppInclude("com.ciplnew.bugtracking.samples")
    options.isGlobalHubMode = true
  }

  val client =
    HttpClient(Java) {
      install(BugTrackKtorClientPlugin) {
        captureFailedRequests = true
        failedRequestTargets = listOf(".*")
        failedRequestStatusCodes = listOf(HttpStatusCodeRange(500, 599))
      }
    }

  val opts = TransactionOptions().apply { isBindToScope = true }
  val tx = BugTrack.startTransaction("My Transaction", "test", opts)

  runBlocking { makeRequests(client) }

  BugTrack.captureMessage("Ktor client sample done")
  tx.finish()
}

suspend fun makeRequests(client: HttpClient) {
  // Should create breadcrumbs
  client.get("https://httpbin.org/get")
  client.get("https://httpbin.org/status/404")

  // Should create breadcrumbs and errors
  client.get("https://httpbin.org/status/500?lol=test") // no tags
  BugTrack.setTag("lol", "test")
  client.get("https://httpbin.org/status/502") // lol: test
  BugTrack.removeTag("lol")
  client.get("https://httpbin.org/status/503?lol=test") // no tags

  // Should create breadcrumb
  client.post("https://httpbin.org/post") {
    setBody("{ \"message\": \"Hello from BugTrack Ktor Client!\" }")
    headers {
      append("Content-Type", "application/json")
      append("X-Custom-Header", "BugTrack-Ktor-Sample")
    }
  }
}
