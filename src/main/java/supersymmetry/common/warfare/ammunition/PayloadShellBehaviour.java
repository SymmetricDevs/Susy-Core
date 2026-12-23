package supersymmetry.common.warfare.ammunition;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;

import org.jspecify.annotations.Nullable;

import gregtech.api.items.metaitem.stats.IItemBehaviour;
import gregtech.api.unification.material.Material;
import supersymmetry.api.util.SusyUnits;
import supersymmetry.api.warfare.payload.Payload;
import supersymmetry.api.warfare.payload.PayloadComponent;
import supersymmetry.api.warfare.payload.PayloadDiagnostic;
import supersymmetry.api.warfare.payload.PayloadDiagnosticSeverity;
import supersymmetry.api.warfare.payload.PayloadEnvelope;
import supersymmetry.api.warfare.payload.PayloadProfile;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.warfare.payload.PayloadDerivationEngine;
import supersymmetry.common.warfare.payload.components.BallastComponent;
import supersymmetry.common.warfare.payload.components.ConicalLinerComponent;
import supersymmetry.common.warfare.payload.components.EmptySpaceComponent;
import supersymmetry.common.warfare.payload.components.ExplosiveChargeComponent;

/**
 * Item behaviour for assembled shell metaitems.
 * <p>
 * The behaviour bound to a shell metaitem records the envelope that item represents. Its tooltip
 * reconstructs the payload from the item's NBT and derives the current profile on demand; derived
 * values are never stored on the stack.
 */
public final class PayloadShellBehaviour implements IItemBehaviour {

    private final ResourceLocation expectedEnvelopeId;

    /**
     * Creates a behaviour for shells of a fixed envelope size class.
     *
     * @param expectedEnvelopeId stable identifier of the envelope the shell item represents
     * @throws NullPointerException if {@code expectedEnvelopeId} is {@code null}
     */
    public PayloadShellBehaviour(ResourceLocation expectedEnvelopeId) {
        this.expectedEnvelopeId = Objects.requireNonNull(expectedEnvelopeId,
                "Expected shell envelope id must not be null");
    }

    @Override
    public void addInformation(ItemStack stack, List<String> lines) {
        Objects.requireNonNull(stack, "Shell item stack must not be null");
        Objects.requireNonNull(lines, "Tooltip lines must not be null");

        Payload payload;
        PayloadProfile profile;
        try {
            payload = ShellItemData.readPayload(stack);
            profile = PayloadDerivationEngine.derive(payload);
        } catch (RuntimeException e) {
            lines.add(TextFormatting.RED + I18n.format("susy.shell.tooltip.invalid_payload"));
            return;
        }

        if (!expectedEnvelopeId.equals(payload.getEnvelopeId())) {
            lines.add(TextFormatting.RED + I18n.format("susy.shell.tooltip.envelope_mismatch"));
        }

        PayloadEnvelope envelope = profile.getEnvelope();
        double casingMassKilograms = addCasingInformation(stack, envelope, lines);
        addFuzeInformation(stack, lines);

        if (envelope != null) {
            lines.add(TextFormatting.AQUA + I18n.format("susy.shell.tooltip.volume",
                    formatVolume(profile.getOccupiedVolumeCubicMetres()),
                    formatVolume(profile.getEnvelopeVolumeCubicMetres()),
                    formatVolume(profile.getVoidVolumeCubicMetres())));
        }

        // Total mass includes the casing mass, added to the payload component mass.
        double totalMassKilograms = profile.getTotalMassKilograms() + casingMassKilograms;
        lines.add(TextFormatting.GOLD + I18n.format("susy.shell.tooltip.mass",
                formatNumber(totalMassKilograms)));

        List<PayloadComponent> components = payload.getComponents();
        for (int i = 0; i < components.size(); i++) {
            lines.add(TextFormatting.GREEN + I18n.format("susy.shell.tooltip.component",
                    i + 1, formatComponent(components.get(i), envelope)));
        }

        for (PayloadDiagnostic diagnostic : profile.getDiagnostics()) {
            lines.add(severityColor(diagnostic.getSeverity()) +
                    I18n.format("susy.shell.tooltip.diagnostic", diagnostic.getMessage()));
        }
    }

    private static double addCasingInformation(ItemStack stack, @Nullable PayloadEnvelope envelope,
                                               List<String> lines) {
        String casingKey = ShellItemData.getCasingMaterialKey(stack);
        if (casingKey == null) {
            lines.add(TextFormatting.RED + I18n.format("susy.shell.tooltip.casing_missing"));
            return 0.0D;
        }
        Material casingMaterial = ShellItemData.getCasingMaterial(stack);
        if (casingMaterial == null) {
            lines.add(TextFormatting.RED + I18n.format("susy.shell.tooltip.casing_invalid", casingKey));
            return 0.0D;
        }
        lines.add(TextFormatting.AQUA + I18n.format("susy.shell.tooltip.casing",
                casingMaterial.getLocalizedName()));
        if (envelope == null) {
            return 0.0D;
        }
        try {
            return ShellItemData.getCasingMassKilograms(envelope, casingMaterial);
        } catch (IllegalStateException e) {
            lines.add(TextFormatting.RED + I18n.format("susy.shell.tooltip.casing_invalid_density"));
            return 0.0D;
        }
    }

    private static void addFuzeInformation(ItemStack stack, List<String> lines) {
        ItemStack fuze = ShellItemData.getFuze(stack);
        if (fuze == null) {
            lines.add(TextFormatting.WHITE + I18n.format("susy.shell.tooltip.fuze_none"));
            return;
        }
        String fuzeName = I18n.format(fuze.getTranslationKey() + ".name");
        int fuzeValue = ShellItemData.getFuzeValue(stack);
        if (SuSyMetaItems.DISTANCE_FUZE.getStackForm().isItemEqual(fuze) ||
                SuSyMetaItems.ALTITUDE_FUZE.getStackForm().isItemEqual(fuze)) {
            lines.add(TextFormatting.YELLOW + I18n.format("susy.shell.tooltip.fuze.metres",
                    fuzeName, fuzeValue));
        } else if (SuSyMetaItems.DELAYED_FUZE.getStackForm().isItemEqual(fuze)) {
            lines.add(TextFormatting.YELLOW + I18n.format("susy.shell.tooltip.fuze.milliseconds",
                    fuzeName, fuzeValue));
        } else {
            lines.add(TextFormatting.YELLOW + I18n.format("susy.shell.tooltip.fuze", fuzeName));
        }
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
        if (component instanceof BallastComponent ballast) {
            return I18n.format("susy.shell.tooltip.component.ballast",
                    materialName(ballast.getMaterial(), ballast.getMaterialKey()),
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
            case INFO -> TextFormatting.AQUA.toString();
        };
    }
}
