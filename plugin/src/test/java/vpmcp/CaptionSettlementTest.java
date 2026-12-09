package vpmcp;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.vp.plugin.diagram.ICaptionUIModel;
import com.vp.plugin.diagram.IConnectorUIModel;
import com.vp.plugin.diagram.IDiagramElement;
import com.vp.plugin.diagram.IShapeUIModel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import vpmcp.write.BatchApplier;

/**
 * A view created through the API keeps a 0x0 caption and renders without its
 * name (observed live on VP 18.1 for components on a deployment diagram, while
 * VP-authored shapes of the same kind draw theirs). The fix is a caption
 * recompute: size before content, and no change to how the shape looks.
 */
class CaptionSettlementTest {

    private final List<String> calls = new ArrayList<>();

    private IDiagramElement element(Class<? extends IDiagramElement> iface) {
        return iface.cast(VpFakes.of(iface, new HashMap<>(), (method, args) -> {
            calls.add(method.getName());
            return null;
        }));
    }

    @Test
    void captionIsResizedBeforeItIsRecomputed() {
        BatchApplier.settleCaption(element(IShapeUIModel.class));

        assertEquals(List.of("resetCaptionSize", "resetCaption"), calls,
                "VP keeps the old caption box unless the size is reset first");
    }

    @Test
    void connectorCaptionsAreSettledToo() {
        BatchApplier.settleCaption(element(IDiagramElement.class));

        assertEquals(List.of("resetCaptionSize", "resetCaption"), calls,
                "link labels are captions as well and are laid out the same way");
    }

    @Test
    void presentationOptionIsNeverTouched() {
        BatchApplier.settleCaption(element(IShapeUIModel.class));

        assertTrue(calls.stream().noneMatch(c -> c.startsWith("setPresentationOption")),
                "forcing the presentation option would override the diagram's icon/keyword look;"
                        + " every VP-authored shape keeps FOLLOW_DIAGRAM and still draws its name: "
                        + calls);
    }

    @Test
    void nullViewIsIgnored() {
        // Null-safety is the contract here: a caller that passes no view must not crash
        // the batch. Nothing can be asserted about calls because no fake is involved.
        assertDoesNotThrow(() -> BatchApplier.settleCaption(null));
    }

    @Test
    void connectorLabelSitsOnTheMiddleSegment() {
        java.awt.Point[] route = {new java.awt.Point(0, 0), new java.awt.Point(60, 0),
                new java.awt.Point(60, 80), new java.awt.Point(140, 80),
                new java.awt.Point(140, 160)};
        int[] bounds = new int[4];
        ICaptionUIModel caption = VpFakes.of(ICaptionUIModel.class, new HashMap<>(), (m, a) -> {
            if (m.getName().equals("setBounds")) {
                for (int k = 0; k < 4; k++) {
                    bounds[k] = (Integer) a[k];
                }
            }
            return null;
        });
        Map<String, Object> values = new HashMap<>();
        values.put("getPoints", route);
        values.put("getCaptionUIModel", caption);
        IConnectorUIModel connector = VpFakes.of(IConnectorUIModel.class, values);

        BatchApplier.placeConnectorCaption(connector);

        // middle segment of 5 points is p2->p3 (60,80)->(140,80): centre 100,80,
        // the label sits just above the line with a minimum 120x16 box
        assertEquals(100 - 60, bounds[0], "centred on the middle segment, got " + bounds[0]);
        assertEquals(80 - 16 - 6, bounds[1], "just above the line, got " + bounds[1]);
        assertEquals(120, bounds[2]);
        assertEquals(16, bounds[3]);
    }
}
