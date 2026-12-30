package com.ciplnew.bugtracking.reactor;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.BugTrack;
import org.jetbrains.annotations.NotNull;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;

@Open
public class BugTrackReactorUtils {

  /**
   * Writes the current BugTrack {@link IScopes} to the {@link Context} and uses {@link
   * io.micrometer.context.ThreadLocalAccessor} to propagate it.
   *
   * <p>This requires - reactor.core.publisher.Hooks#enableAutomaticContextPropagation() to be
   * enabled - having `io.micrometer:context-propagation:1.0.2+` (provided by Spring Boot 3.0.3+) -
   * having `io.projectreactor:reactor-core:3.5.3+` (provided by Spring Boot 3.0.3+)
   */
  public static <T> Mono<T> withBugTrack(final @NotNull Mono<T> mono) {
    final @NotNull IScopes oldScopes = BugTrack.getCurrentScopes();
    final @NotNull IScopes forkedScopes = oldScopes.forkedCurrentScope("reactor.withBugTrack");
    return withBugTrackScopes(mono, forkedScopes);
  }

  /**
   * Writes a new BugTrack {@link IScopes} forked from the main scopes to the {@link Context} and uses
   * {@link io.micrometer.context.ThreadLocalAccessor} to propagate it.
   *
   * <p>This requires - reactor.core.publisher.Hooks#enableAutomaticContextPropagation() to be
   * enabled - having `io.micrometer:context-propagation:1.0.2+` (provided by Spring Boot 3.0.3+) -
   * having `io.projectreactor:reactor-core:3.5.3+` (provided by Spring Boot 3.0.3+)
   */
  public static <T> Mono<T> withBugTrackForkedRoots(final @NotNull Mono<T> mono) {
    final @NotNull IScopes scopes = BugTrack.forkedRootScopes("reactor");
    return withBugTrackScopes(mono, scopes);
  }

  /**
   * Writes the given BugTrack {@link IScopes} to the {@link Context} and uses {@link
   * io.micrometer.context.ThreadLocalAccessor} to propagate it.
   *
   * <p>This requires - reactor.core.publisher.Hooks#enableAutomaticContextPropagation() to be
   * enabled - having `io.micrometer:context-propagation:1.0.2+` (provided by Spring Boot 3.0.3+) -
   * having `io.projectreactor:reactor-core:3.5.3+` (provided by Spring Boot 3.0.3+)
   */
  public static <T> Mono<T> withBugTrackScopes(
      final @NotNull Mono<T> mono, final @NotNull IScopes scopes) {
    /*
     * WARNING: Cannot set the scopes as current. It would be used by others to clone again causing
     * shared scopes and thus leading to issues like unrelated breadcrumbs showing up in events.
     */
    // BugTrack.setCurrentScopes(forkedScopes);

    return Mono.deferContextual(ctx -> mono)
        .contextWrite(Context.of(BugTrackReactorThreadLocalAccessor.KEY, scopes));
  }

  /**
   * Writes the current BugTrack {@link IScopes} to the {@link Context} and uses {@link
   * io.micrometer.context.ThreadLocalAccessor} to propagate it.
   *
   * <p>This requires - reactor.core.publisher.Hooks#enableAutomaticContextPropagation() to be
   * enabled - having `io.micrometer:context-propagation:1.0.2+` (provided by Spring Boot 3.0.3+) -
   * having `io.projectreactor:reactor-core:3.5.3+` (provided by Spring Boot 3.0.3+)
   */
  public static <T> Flux<T> withBugTrack(final @NotNull Flux<T> flux) {
    final @NotNull IScopes oldScopes = BugTrack.getCurrentScopes();
    final @NotNull IScopes forkedScopes = oldScopes.forkedCurrentScope("reactor.withBugTrack");

    return withBugTrackScopes(flux, forkedScopes);
  }

  /**
   * Writes a new BugTrack {@link IScopes} forked from the main scopes to the {@link Context} and uses
   * {@link io.micrometer.context.ThreadLocalAccessor} to propagate it.
   *
   * <p>This requires - reactor.core.publisher.Hooks#enableAutomaticContextPropagation() to be
   * enabled - having `io.micrometer:context-propagation:1.0.2+` (provided by Spring Boot 3.0.3+) -
   * having `io.projectreactor:reactor-core:3.5.3+` (provided by Spring Boot 3.0.3+)
   */
  public static <T> Flux<T> withBugTrackForkedRoots(final @NotNull Flux<T> flux) {
    final @NotNull IScopes scopes = BugTrack.forkedRootScopes("reactor");
    return withBugTrackScopes(flux, scopes);
  }

  /**
   * Writes the given BugTrack {@link IScopes} to the {@link Context} and uses {@link
   * io.micrometer.context.ThreadLocalAccessor} to propagate it.
   *
   * <p>This requires - reactor.core.publisher.Hooks#enableAutomaticContextPropagation() to be
   * enabled - having `io.micrometer:context-propagation:1.0.2+` (provided by Spring Boot 3.0.3+) -
   * having `io.projectreactor:reactor-core:3.5.3+` (provided by Spring Boot 3.0.3+)
   */
  public static <T> Flux<T> withBugTrackScopes(
      final @NotNull Flux<T> flux, final @NotNull IScopes scopes) {
    /*
     * WARNING: Cannot set the scopes as current. It would be used by others to fork again causing
     * shared scopes and thus leading to issues like unrelated breadcrumbs showing up in events.
     */
    // BugTrack.setCurrentScopes(forkedScopes);

    return Flux.deferContextual(ctx -> flux)
        .contextWrite(Context.of(BugTrackReactorThreadLocalAccessor.KEY, scopes));
  }
}
