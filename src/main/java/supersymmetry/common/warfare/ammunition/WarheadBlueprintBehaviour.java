package supersymmetry.common.warfare.ammunition;

import gregtech.api.items.metaitem.stats.IItemBehaviour;
import gregtech.api.unification.material.Material;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import org.jspecify.annotations.Nullable;
import supersymmetry.api.util.SusyUnits;
import supersymmetry.api.warfare.payload.*;
import supersymmetry.common.warfare.payload.PayloadDerivationEngine;
import supersymmetry.common.warfare.payload.components.ConicalLinerComponent;
import supersymmetry.common.warfare.payload.components.EmptySpaceComponent;
import supersymmetry.common.warfare.payload.components.ExplosiveChargeComponent;

import java.util.List;
import java.util.Locale;

public final class WarheadBlueprintBehaviour implements IItemBehaviour {

    public WarheadBlueprintBehaviour() {}

    @Override
    public void addInformation(ItemStack stack, List<String> lines) {

        Payload payload;
        PayloadProfile profile;
        try {
            payload = WarheadBlueprintData.readPayload(stack);
            profile = PayloadDerivationEngine.derive(payload);
        } catch (RuntimeException e) {
            lines.add(TextFormatting.RED + I18n.format("susy.blueprint.tooltip.invalid_blueprint"));
            return;
        }

        lines.add(TextFormatting.GRAY + I18n.format("susy.blueprint.tooltip.shell_type",
                payload.getEnvelope().getName(),
                payload.getEnvelope().getType().getName()
        ));

        PayloadEnvelope envelope = profile.getEnvelope();
        addCasingInformation(stack, envelope, lines);

        if (envelope != null) {
            lines.add(TextFormatting.GRAY + I18n.format("susy.shell.tooltip.volume",
                    formatVolume(profile.getOccupiedVolumeCubicMetres()),
                    formatVolume(profile.getEnvelopeVolumeCubicMetres()),
                    formatVolume(profile.getVoidVolumeCubicMetres())));
        }

        List<PayloadComponent> components = payload.getComponents();
        for (int i = 0; i < components.size(); i++) {
            lines.add(TextFormatting.GRAY + I18n.format("susy.shell.tooltip.component",
                    i + 1, formatComponent(components.get(i), envelope)));
        }

        for (PayloadDiagnostic diagnostic : profile.getDiagnostics()) {
            lines.add(severityColor(diagnostic.getSeverity()) +
                    I18n.format("susy.shell.tooltip.diagnostic", diagnostic.getMessage()));
        }
    }

    private static void addCasingInformation(ItemStack stack, @Nullable PayloadEnvelope envelope,
                                               List<String> lines) {
        String casingKey = WarheadBlueprintData.getCasingMaterialKey(stack);
        if (casingKey == null) {
            lines.add(TextFormatting.RED + I18n.format("susy.shell.tooltip.casing_missing"));
            return;
        }
        Material casingMaterial = WarheadBlueprintData.getCasingMaterial(stack);
        if (casingMaterial == null) {
            lines.add(TextFormatting.RED + I18n.format("susy.shell.tooltip.casing_invalid", casingKey));
            return;
        }
        lines.add(TextFormatting.GRAY + I18n.format("susy.shell.tooltip.casing",
                casingMaterial.getLocalizedName()));
        if (envelope == null) {
            return;
        }
        return;
    }

    private static String formatComponent(PayloadComponent component, @Nullable PayloadEnvelope envelope) {
        if (component instanceof EmptySpaceComponent) {
            return I18n.format("susy.shell.tooltip.component.empty_space");
        }
        if (component instanceof ConicalLinerComponent liner) {
            return I18n.format("susy.shell.tooltip.component.conical_liner",
                    materialName(liner.getMaterial(), liner.getMaterialKey()),
                    formatResolvedVolume(component, envelope),
                    formatResolvedMass(component, envelope));
        }
        if (component instanceof ExplosiveChargeComponent charge) {
            return I18n.format("susy.shell.tooltip.component.explosive_charge",
                    materialName(charge.getMaterial(), charge.getMaterialKey()),
                    formatResolvedVolume(component, envelope),
                    formatResolvedMass(component, envelope));
        }
        return component.getType().getId().toString();
    }

    private static String materialName(@Nullable Material material, String materialKey) {
        return material != null ? material.getLocalizedName() : materialKey;
    }

    private static String formatResolvedVolume(PayloadComponent component, @Nullable PayloadEnvelope envelope) {
        try {
            return formatVolume(component.getResolvedVolumeCubicMetres(envelope));
        } catch (IllegalStateException e) {
            return "?";
        }
    }

    private static String formatResolvedMass(PayloadComponent component, @Nullable PayloadEnvelope envelope) {
        try {
            return formatNumber(component.getMassKilograms(envelope));
        } catch (IllegalStateException e) {
            return "?";
        }
    }

    private static String formatVolume(double cubicMetres) {
        return formatNumber(SusyUnits.cubicMetresToLitres(cubicMetres));
    }

    private static String formatNumber(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String severityColor(PayloadDiagnosticSeverity severity) {
        return switch (severity) {
            case ERROR -> TextFormatting.RED.toString();
            case WARNING -> TextFormatting.YELLOW.toString();
            case INFO -> TextFormatting.GRAY.toString();
        };
    }

}
