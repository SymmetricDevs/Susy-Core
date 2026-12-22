package supersymmetry.common.warfare.ammunition;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import supersymmetry.api.warfare.payload.Payload;
import supersymmetry.api.warfare.payload.PayloadComponent;
import supersymmetry.api.warfare.payload.PayloadEnvelope;

/**
 * Derives item costs for payload assemblies on demand.
 * <p>
 * Costs are plain item quantities rather than registered GregTech recipes, so they can be rebuilt
 * whenever the design, envelope, or material properties change. Each component owns its associated
 * item stack and item quantity; this helper only collects those values in assembly order without
 * deduplicating component slots.
 */
public final class PayloadCostCalculator {

    private PayloadCostCalculator() {}

    /**
     * Computes the item cost of every component in a payload.
     * <p>
     * The returned list preserves component slot order and keeps duplicate components as separate
     * entries. Each entry's quantity comes from {@link PayloadComponent#getItemCost(PayloadEnvelope)}
     * and its item comes from {@link PayloadComponent#getItemStack()}.
     *
     * @param payload payload assembly to evaluate
     * @return an unmodifiable list of component cost entries in slot order
     * @throws NullPointerException if {@code payload} is {@code null}
     * @throws RuntimeException     if a component cannot resolve its item or cost
     */
    public static List<PayloadCostEntry> calculateComponentCosts(Payload payload) {
        Objects.requireNonNull(payload, "Payload must not be null");
        PayloadEnvelope envelope = payload.getEnvelope();
        List<PayloadComponent> components = payload.getComponents();
        List<PayloadCostEntry> entries = new ArrayList<>(components.size());
        for (PayloadComponent component : components) {
            int count = component.getItemCost(envelope);
            if (count <= 0) {
                // Empty cavity components have no item cost and must not produce a cost entry.
                continue;
            }
            entries.add(new PayloadCostEntry(component.getItemStack(), count));
        }
        return List.copyOf(entries);
    }
}
