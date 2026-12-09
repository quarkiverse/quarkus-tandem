package io.quarkiverse.tandem.producer.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.logging.Level;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.codingful.tandem.core.TandemContext;
import com.codingful.tandem.core.TandemHeaders;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import io.quarkiverse.tandem.producer.runtime.TandemProducerRecorder;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * OpenTelemetry is present and its Tandem adapter is not: with tracing on, the row carries the correlation id
 * only, even inside a span, and the startup says so once (LLD-quarkus §10.3). The deployment module's test
 * classpath has {@code quarkus-opentelemetry} and not {@code tandem-tracing-otel} (LLD-quarkus §13.2).
 */
class MissingOtelAdapterTest {

    private static final String CORRELATION_ID = "corr-42";
    private static final String ORDER_ID = "order-1";
    private static final String SPAN_NAME = "place-order";

    @RegisterExtension
    static final QuarkusExtensionTest APP = TestApps.liquibase(StartupOrderScenarios.class)
            .overrideConfigKey("tandem.tracing.enabled", "true")
            .overrideConfigKey("quarkus.otel.traces.exporter", "none")
            .setLogRecordPredicate(record -> record.getLevel().intValue() >= Level.WARNING.intValue()
                    && record.getMessage().startsWith(TandemProducerRecorder.OTEL_ADAPTER_MISSING))
            .assertLogRecords(records -> assertThat(records).hasSize(1));

    @Inject
    StartupOrderScenarios scenarios;

    @Inject
    Tracer tracer;

    @Inject
    DataSource dataSource;

    @AfterEach
    void clearContext() {
        TandemContext.clear();
    }

    @Test
    void GIVEN_opentelemetry_without_its_tandem_adapter_WHEN_an_event_is_written_inside_a_span_THEN_the_row_carries_the_correlation_id_and_no_trace_context() {
        Span span = tracer.spanBuilder(SPAN_NAME).startSpan();
        try (Scope ignored = span.makeCurrent()) {
            assertThat(span.getSpanContext().isValid()).isTrue();
            TandemContext.setCorrelationId(CORRELATION_ID);

            scenarios.record(ORDER_ID);
        } finally {
            span.end();
        }

        assertThat(OutboxRows.all(dataSource)).singleElement()
                .extracting(OutboxRows::headersOf)
                .isEqualTo(Map.of(TandemHeaders.CORRELATION_ID, CORRELATION_ID));
    }
}
