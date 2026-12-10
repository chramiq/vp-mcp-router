package vpmcp.write;

import static org.junit.jupiter.api.Assertions.assertSame;

import com.vp.plugin.diagram.IDiagramElement;
import com.vp.plugin.model.IModelElement;
import java.util.Map;
import org.junit.jupiter.api.Test;
import vpmcp.VpFakes;

class ViewFirstPlacementTest {

    @Test
    void onlyTheViewFirstFallbackUsesTheViewsModel() {
        IModelElement created = VpFakes.model("m-created", "Alice", "LifeLine");
        IModelElement viewModel = VpFakes.model("m-view", "InteractionLifeLine1", "LifeLine");
        IDiagramElement view = VpFakes.of(IDiagramElement.class,
                Map.of("getModelElement", viewModel));

        assertSame(viewModel, BatchApplier.placedModel(created, view, true),
                "the applied id and name must belong to the visible lifeline");
        assertSame(created, BatchApplier.placedModel(created, view, false),
                "model-first placement must keep the model VP was given");
    }
}
