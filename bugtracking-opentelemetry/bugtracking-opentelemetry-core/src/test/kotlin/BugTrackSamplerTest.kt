package com.ciplnew.bugtracking.opentelemetry

import com.google.common.truth.Truth.assertThat
import io.opentelemetry.api.OpenTelemetry
import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.SpanKind
import io.opentelemetry.api.trace.TraceFlags
import io.opentelemetry.api.trace.TraceState
import io.opentelemetry.context.Context
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import io.opentelemetry.sdk.trace.export.SpanExporter
import io.opentelemetry.sdk.trace.samplers.Sampler
import io.opentelemetry.sdk.trace.samplers.SamplingDecision
import com.ciplnew.bugtracking.DataCategory
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.SamplingContext
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.BugTrackTraceHeader
import com.ciplnew.bugtracking.SpanId
import com.ciplnew.bugtracking.TransactionContext
import com.ciplnew.bugtracking.TransactionOptions
import com.ciplnew.bugtracking.clientreport.DiscardReason
import com.ciplnew.bugtracking.protocol.BugTrackId
import kotlin.test.AfterTest
import kotlin.test.Test
import org.mockito.AdditionalAnswers.delegatesTo
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever

class BugTrackSamplerTest {
  private val onDiscard = mock<BugTrackOptions.OnDiscardCallback>()
  private val options =
    BugTrackOptions().apply {
      tracesSampleRate = 1.0
      profilesSampleRate = 1.0
      tracesSampler = BugTrackOptions.TracesSamplerCallback { throw IllegalStateException("sampler") }
      this.onDiscard = this@BugTrackSamplerTest.onDiscard
    }
  private val scopes = mock<IScopes>().also { whenever(it.options).thenReturn(options) }
  private val sampler = BugTrackSampler(scopes)

  @AfterTest
  fun tearDown() {
    BugTrackWeakSpanStorage.getInstance().clear()
  }

  @Test
  fun `throwing tracesSampler drops root and reports callback errors alongside sample rate losses`() {
    for (parentSampled in listOf(null, false, true)) {
      val traceId = BugTrackId()
      val context =
        if (parentSampled == null) Context.root()
        else
          Context.root()
            .with(
              BugTrackOtelKeys.BUGTRACK_TRACE_KEY,
              BugTrackTraceHeader(traceId, SpanId(), parentSampled),
            )
      val result =
        sampler.shouldSample(
          context,
          traceId.toString(),
          "root",
          SpanKind.INTERNAL,
          Attributes.empty(),
          emptyList(),
        ) as BugTrackSamplingResult

      assertThat(result.decision).isEqualTo(SamplingDecision.RECORD_ONLY)
      assertThat(result.bugtrackingDecision.sampled).isFalse()
      assertThat(result.bugtrackingDecision.profileSampled).isFalse()
    }

    verify(onDiscard, times(3)).execute(DiscardReason.CALLBACK_ERROR, DataCategory.Transaction, 1)
    verify(onDiscard, times(3)).execute(DiscardReason.CALLBACK_ERROR, DataCategory.Span, 1)
    verify(onDiscard, times(3)).execute(DiscardReason.SAMPLE_RATE, DataCategory.Transaction, 1)
    verify(onDiscard, times(3)).execute(DiscardReason.SAMPLE_RATE, DataCategory.Span, 1)
    verifyNoMoreInteractions(onDiscard)
  }

  @Test
  fun `children of failed sampling decisions retain sample rate accounting`() {
    val rootResult =
      sampler.shouldSample(
        Context.root(),
        BugTrackId().toString(),
        "root",
        SpanKind.INTERNAL,
        Attributes.empty(),
        emptyList(),
      ) as BugTrackSamplingResult
    val restored = OtelSamplingUtil.extractSamplingDecision(rootResult.attributes)!!
    assertThat(restored.sampled).isFalse()
    assertThat(restored.sampleRand).isEqualTo(rootResult.bugtrackingDecision.sampleRand)

    val parentContext =
      io.opentelemetry.api.trace.SpanContext.create(
        BugTrackId().toString(),
        SpanId().toString(),
        TraceFlags.getDefault(),
        TraceState.getDefault(),
      )
    val parent =
      mock<IOtelSpanWrapper>().also {
        whenever(it.samplingDecision).thenReturn(restored)
      }
    BugTrackWeakSpanStorage.getInstance().storeBugTrackSpan(parentContext, parent)
    val childResult =
      sampler.shouldSample(
        Span.wrap(parentContext).storeInContext(Context.root()),
        parentContext.traceId,
        "child",
        SpanKind.INTERNAL,
        Attributes.empty(),
        emptyList(),
      ) as BugTrackSamplingResult

    assertThat(childResult.decision).isEqualTo(SamplingDecision.RECORD_ONLY)
    assertThat(childResult.bugtrackingDecision.sampled).isFalse()
    verify(onDiscard).execute(DiscardReason.CALLBACK_ERROR, DataCategory.Transaction, 1)
    verify(onDiscard).execute(DiscardReason.CALLBACK_ERROR, DataCategory.Span, 1)
    verify(onDiscard).execute(DiscardReason.SAMPLE_RATE, DataCategory.Transaction, 1)
    verify(onDiscard, times(2)).execute(DiscardReason.SAMPLE_RATE, DataCategory.Span, 1)
    verifyNoMoreInteractions(onDiscard)
  }

  @Test
  fun `BugTrack API sampling failure reports before forwarding through span factory`() {
    val context = TransactionContext("root", "op")
    context.samplingDecision =
      options.internalTracesSampler.sample(SamplingContext(context, null, 0.0, null))
    verify(onDiscard).execute(DiscardReason.CALLBACK_ERROR, DataCategory.Transaction, 1)
    verify(onDiscard).execute(DiscardReason.CALLBACK_ERROR, DataCategory.Span, 1)
    verifyNoMoreInteractions(onDiscard)
    val recordingSampler = mock<Sampler>(defaultAnswer = delegatesTo(sampler))
    SdkTracerProvider.builder()
      .setSampler(recordingSampler)
      .addSpanProcessor(SimpleSpanProcessor.create(SpanExporter.composite()))
      .build()
      .use { provider ->
        val openTelemetry =
          mock<OpenTelemetry>().also {
            whenever(it.tracerProvider).thenReturn(provider)
          }
        OtelSpanFactory(openTelemetry)
          .createTransaction(context, scopes, TransactionOptions(), null)
        val attributes = argumentCaptor<Attributes>()
        verify(recordingSampler)
          .shouldSample(any(), any(), any(), any(), attributes.capture(), any())
        val restored = OtelSamplingUtil.extractSamplingDecision(attributes.firstValue)!!
        assertThat(restored.sampled).isFalse()
        assertThat(restored.profileSampled).isFalse()
      }

    verifyNoMoreInteractions(onDiscard)
  }

  @Test
  fun `null tracesSampler result uses normal sample rate accounting`() {
    options.tracesSampler = BugTrackOptions.TracesSamplerCallback { null }
    options.tracesSampleRate = 0.0
    val result =
      sampler.shouldSample(
        Context.root(),
        BugTrackId().toString(),
        "root",
        SpanKind.INTERNAL,
        Attributes.empty(),
        emptyList(),
      ) as BugTrackSamplingResult

    assertThat(result.bugtrackingDecision.sampled).isFalse()
    verify(onDiscard).execute(DiscardReason.SAMPLE_RATE, DataCategory.Transaction, 1)
    verify(onDiscard).execute(DiscardReason.SAMPLE_RATE, DataCategory.Span, 1)
    verifyNoMoreInteractions(onDiscard)
  }
}
