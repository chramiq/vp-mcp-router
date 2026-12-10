package vpmcp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.vp.plugin.model.IAssociationEnd;
import com.vp.plugin.model.IDBForeignKey;
import com.vp.plugin.model.IEndRelationship;
import com.vp.plugin.model.IModelElement;
import java.util.Map;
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
    void modelWithoutEndsReportsEveryRequestedField() {
        IModelElement message = VpFakes.model("m1", "Message1", "Message");
        JsonObject entry = new JsonObject();

        BatchApplier.applyLinkEnds(message, op("{\"from_multiplicity\":\"1\","
                + "\"to_navigable\":false,\"identifying\":true}"), entry);

        assertFields(entry.getAsJsonArray("skipped_fields"),
                "from_multiplicity", "identifying", "to_navigable");
    }

    @Test
    void foreignKeyReportsFieldsItCannotApply() {
        IDBForeignKey foreignKey = VpFakes.of(IDBForeignKey.class, Map.of());
        JsonObject entry = new JsonObject();

        BatchApplier.applyLinkEnds(foreignKey, op("{\"from_multiplicity\":\"1\","
                + "\"identifying\":true,\"from_aggregation\":\"shared\","
                + "\"to_navigable\":true}"), entry);

        assertFields(entry.getAsJsonArray("skipped_fields"), "from_aggregation", "to_navigable");
    }

    @Test
    void identifyingIsReportedEvenWhenBothEndsAreAssociations() {
        IAssociationEnd from = VpFakes.of(IAssociationEnd.class, Map.of());
        IAssociationEnd to = VpFakes.of(IAssociationEnd.class, Map.of());
        IEndRelationship association = VpFakes.of(IEndRelationship.class,
                Map.of("getFromEnd", from, "getToEnd", to));
        JsonObject entry = new JsonObject();

        BatchApplier.applyLinkEnds(association, op("{\"identifying\":true}"), entry);

        assertFields(entry.getAsJsonArray("skipped_fields"), "identifying");
    }
}
