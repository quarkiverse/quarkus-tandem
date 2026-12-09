package io.quarkiverse.tandem.producer.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import com.codingful.tandem.core.TandemContext;

import io.quarkiverse.tandem.producer.runtime.TandemProducerRecorder;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * OpenTelemetry is present and its Tandem adapter is not, but tracing is off: nothing is captured, so the
 * startup has nothing to warn about (LLD-quarkus §10.3).
 */
class MissingOtelAdapterTracingOffTest {

    private static final String CORRELATION_ID = "corr-42";
    private static final String ORDER_ID = "order-1";

    @RegisterExtension
    static final QuarkusExtensionTest APP = TestApps.liquibase(StartupOrderScenarios.class)
            .overrideConfigKey("tandem.tracing.enabled", "false")
            .overrideConfigKey("quarkus.otel.traces.exporter", "none")
            .setLogRecordPredicate(record -> record.getMessage().startsWith(TandemProducerRecorder.OTEL_ADAPTER_MISSING))
            .assertLogRecords(records -> assertThat(records).isEmpty());

    @Inject
    StartupOrderScenarios scenarios;

    @Inject
    DataSource dataSource;

    @AfterEach
    void clearContext() {
        TandemContext.clear();
    }

    @Test
    void GIVEN_tracing_off_WHEN_an_event_is_written_with_a_correlation_id_THEN_the_row_carries_no_trace_header() {
        TandemContext.setCorrelationId(CORRELATION_ID);

        scenarios.record(ORDER_ID);

        assertThat(OutboxRows.all(dataSource)).singleElement()
                .extracting(OutboxRows::headersOf)
                .satisfies(headers -> assertThat(headers).isEmpty());
    }
}
