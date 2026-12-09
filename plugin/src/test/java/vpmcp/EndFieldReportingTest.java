package vpmcp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import vpmcp.write.BatchApplier;

/**
 * An end property the caller asked for must never disappear without a trace.
 * These are the fields reported back when a relationship's ends cannot carry
 * them (messages, transitions), and the filter is what keeps the entry honest.
 */
class EndFieldReportingTest {

    private static JsonObject op(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }

    /** Field names in order, without pinning gson's serialisation. */
    private static void assertFields(JsonArray actual, String... expected) {
        assertEquals(expected.length, actual.size(), actual.toString());
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], actual.get(i).getAsString(), "field " + i);
        }
    }

    @Test
    void requestedEndFieldsAreReportedInOrder() {
        JsonObject op = op("{\"from_multiplicity\":\"0..1\",\"to_multiplicity\":\"0..*\","
                + "\"from_aggregation\":\"shared\"}");

        JsonArray from = BatchApplier.requestedEndFields(op, "from");
        JsonArray to = BatchApplier.requestedEndFields(op, "to");

        assertFields(from, "from_multiplicity", "from_aggregation");
        assertFields(to, "to_multiplicity");
    }

    @Test
    void nothingIsReportedWhenNothingWasAsked() {
        JsonObject op = op("{\"rel_type\":\"Message\"}");

        // a caller who asked for nothing gets no skipped_fields noise
        assertFields(BatchApplier.requestedEndFields(op, "from"));
    }

    @Test
    void explicitNullIsNotARequest() {
        JsonObject op = op("{\"from_multiplicity\":null,\"to_navigable\":false}");

        assertFields(BatchApplier.requestedEndFields(op, "from"));
        assertFields(BatchApplier.requestedEndFields(op, "to"), "to_navigable");
    }

    @Test
    void identifyingIsReportedWithTheFromEnd() {
        JsonObject op = op("{\"identifying\":true}");

        assertFields(BatchApplier.requestedEndFields(op, "from"), "identifying");
        assertFields(BatchApplier.requestedEndFields(op, "to"));
    }
}
