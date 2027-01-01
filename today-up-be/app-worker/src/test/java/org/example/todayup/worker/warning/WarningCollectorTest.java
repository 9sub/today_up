package org.example.todayup.worker.warning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.example.todayup.worker.kma.config.KmaApiProperties;
import org.example.todayup.worker.kma.warning.CurrentWarningApiCaller;
import org.example.todayup.worker.kma.warning.KmaWarningResponseException;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

class WarningCollectorTest {

    private final CurrentWarningApiCaller apiCaller = mock(CurrentWarningApiCaller.class);
    private final WarningStore store = mock(WarningStore.class);
    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private final WarningCollector collector = new WarningCollector(
            apiCaller,
            new KmaApiProperties(null, "key", null, null, null, null, null, 0, 0),
            store,
            meterRegistry,
            Duration.ZERO
    );

    @Test
    void failedRequestNeverTouchesStoredWarnings() {
        when(apiCaller.call(any())).thenThrow(new KmaWarningResponseException("broken"));

        collector.collect();

        verify(apiCaller, times(3)).call(any());
        verify(store, never()).replaceWith(any(), any());
        assertThat(meterRegistry.counter("kma.warning.collections", "result", "failure").count()).isEqualTo(1);
        assertThat(meterRegistry.get("kma.warning.last.success.age").gauge().value()).isNaN();
    }

    @Test
    void requestIsRetriedUntilItSucceeds() {
        when(apiCaller.call(any()))
                .thenThrow(new ResourceAccessException("Read timed out"))
                .thenThrow(new KmaWarningResponseException("broken"))
                .thenReturn(List.of());
        when(store.replaceWith(any(), any())).thenReturn(Map.of());

        collector.collect();

        verify(apiCaller, times(3)).call(any());
        verify(store).replaceWith(eq(List.of()), any());
        assertThat(meterRegistry.counter("kma.warning.collections", "result", "success").count()).isEqualTo(1);
        assertThat(meterRegistry.counter("kma.warning.collections", "result", "failure").count()).isZero();
    }

    @Test
    void failedStoreIsNotRequestedAgain() {
        when(apiCaller.call(any())).thenReturn(List.of());
        when(store.replaceWith(any(), any())).thenThrow(new IllegalStateException("db down"));

        collector.collect();

        verify(apiCaller, times(1)).call(any());
        assertThat(meterRegistry.counter("kma.warning.collections", "result", "failure").count()).isEqualTo(1);
    }

    @Test
    void emptyListIsStoredAsSuccess() {
        when(apiCaller.call(any())).thenReturn(List.of());
        when(store.replaceWith(any(), any())).thenReturn(Map.of());

        collector.collect();

        verify(store).replaceWith(eq(List.of()), any());
        assertThat(meterRegistry.counter("kma.warning.collections", "result", "success").count()).isEqualTo(1);
        assertThat(meterRegistry.get("kma.warning.last.success.age").gauge().value()).isLessThan(5);
    }
}
