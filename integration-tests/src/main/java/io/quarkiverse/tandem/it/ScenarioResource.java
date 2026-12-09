package io.quarkiverse.tandem.it;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

/**
 * Runs a tier scenario and reports what the database holds afterwards, so the tests run unchanged against
 * the native executable (LLD-quarkus §13.1). The scenario's exception is reported, never rethrown.
 */
@Path("/scenarios")
public class ScenarioResource {

    /** The other order a scenario may write, under its own id. */
    public static final String OTHER = "-other";

    /** The plain tier scenarios, as the path names them. */
    public static final class Plain {

        public static final String COMMIT = "commit";
        public static final String BUSINESS_FAILURE = "business-failure";
        public static final String COLLISION = "collision";
        public static final String COLLISION_CAUGHT = "collision-caught";
        public static final String NO_TRANSACTION = "no-transaction";
        public static final String EMPTY_BATCH_NO_TRANSACTION = "empty-batch-no-transaction";
        public static final String ROLLBACK_ONLY = "rollback-only";

        private Plain() {
        }
    }

    /** The template tier scenarios, as the path names them. */
    public static final class Template {

        public static final String STARTED_COMMIT = "started-commit";
        public static final String RECORDING_ORDER = "recording-order";
        public static final String STARTED_WORK_FAILS = "started-work-fails";
        public static final String STARTED_SERIALIZATION_FAILURE = "started-serialization-failure";
        public static final String SERIALIZATION_FAILURE_CAUGHT_INSIDE = "serialization-failure-caught-inside";
        public static final String JOINED_COMMIT = "joined-commit";
        public static final String JOINED_CALLER_FAILS = "joined-caller-fails";
        public static final String JOINED_SERIALIZATION_FAILURE_CAUGHT = "joined-serialization-failure-caught";
        public static final String REQUIRES_NEW = "requires-new";

        private Template() {
        }
    }

    /** The ordering scenarios, as the path names them. */
    public static final class Ordering {

        public static final String UNSERIALIZED = "unserialized";
        public static final String LOCKED_WRITE = "locked-write";

        private Ordering() {
        }
    }

    /**
     * What the scenario left: the simple name of the exception that reached this resource ({@code null} when
     * none did), whether each order committed, and each order's outbox rows.
     */
    public record Outcome(String failure, boolean orderCommitted, List<OutboxRows.Row> rows,
            boolean otherOrderCommitted, List<OutboxRows.Row> otherRows) {
    }

    @Inject
    PlainTierScenarios plain;

    @Inject
    TemplateTierScenarios template;

    @Inject
    OrderingScenarios ordering;

    @Inject
    OutboxRows outboxRows;

    @POST
    @Path("/plain/{scenario}/{orderId}")
    @Produces(MediaType.APPLICATION_JSON)
    public Outcome plain(@PathParam("scenario") String scenario, @PathParam("orderId") String orderId) {
        return run(orderId, switch (scenario) {
            case Plain.COMMIT -> () -> plain.placeAndRecord(orderId);
            case Plain.BUSINESS_FAILURE -> () -> plain.placeRecordAndFail(orderId);
            case Plain.COLLISION -> () -> plain.placeAndRecordTwice(orderId, false);
            case Plain.COLLISION_CAUGHT -> () -> plain.placeAndRecordTwice(orderId, true);
            case Plain.NO_TRANSACTION -> () -> plain.recordWithoutTransaction(orderId);
            case Plain.EMPTY_BATCH_NO_TRANSACTION -> plain::recordEmptyBatchWithoutTransaction;
            case Plain.ROLLBACK_ONLY -> () -> plain.markRollbackOnlyThenRecord(orderId);
            default -> throw new NotFoundException(scenario);
        });
    }

    @POST
    @Path("/ordering/{scenario}/{orderId}")
    @Produces(MediaType.APPLICATION_JSON)
    public OrderingScenarios.Ordering ordering(@PathParam("scenario") String scenario,
            @PathParam("orderId") String orderId) throws Exception {
        return switch (scenario) {
            case Ordering.UNSERIALIZED -> ordering.unserialized(orderId);
            case Ordering.LOCKED_WRITE -> ordering.lockedWrite(orderId);
            default -> throw new NotFoundException(scenario);
        };
    }

    @POST
    @Path("/template/{scenario}/{orderId}")
    @Produces(MediaType.APPLICATION_JSON)
    public Outcome template(@PathParam("scenario") String scenario, @PathParam("orderId") String orderId) {
        return run(orderId, switch (scenario) {
            case Template.STARTED_COMMIT -> () -> template.placeInStartedTransaction(orderId);
            case Template.RECORDING_ORDER -> () -> template.recordOutOfSeqOrder(orderId);
            case Template.STARTED_WORK_FAILS -> () -> template.failInStartedTransaction(orderId);
            case Template.STARTED_SERIALIZATION_FAILURE -> () -> template.unserializableInStartedTransaction(orderId);
            case Template.SERIALIZATION_FAILURE_CAUGHT_INSIDE -> () -> template.unserializableCaughtInsideTheWork(orderId);
            case Template.JOINED_COMMIT -> () -> template.placeInJoinedTransaction(orderId);
            case Template.JOINED_CALLER_FAILS -> () -> template.placeInJoinedTransactionAndFail(orderId);
            case Template.JOINED_SERIALIZATION_FAILURE_CAUGHT ->
                () -> template.unserializableCaughtAroundJoinedTemplate(orderId);
            case Template.REQUIRES_NEW -> () -> template.placeThenOtherInNewTransactionAndFail(orderId, orderId + OTHER);
            default -> throw new NotFoundException(scenario);
        });
    }

    private Outcome run(String orderId, Scenario scenario) {
        String failure = null;
        try {
            scenario.run();
        } catch (Exception e) {
            failure = e.getClass().getSimpleName();
        }
        String otherOrderId = orderId + OTHER;
        return new Outcome(failure, outboxRows.orderCommitted(orderId), outboxRows.of(orderId),
                outboxRows.orderCommitted(otherOrderId), outboxRows.of(otherOrderId));
    }

    @FunctionalInterface
    interface Scenario {
        void run() throws Exception;
    }
}
