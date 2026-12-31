package supersymmetry.common.item.behavior;

import java.util.Collections;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;

import org.jetbrains.annotations.Nullable;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.factory.PlayerInventoryGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.FloatSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.cleanroommc.modularui.widgets.slot.PhantomItemSlot;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;

import dev.tianmi.sussypatches.api.item.IMui2Factory;
import supersymmetry.api.rocketry.rockets.AbstractRocketBlueprint;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.mui.widget.ProgramPanel;
import supersymmetry.common.mui.widget.ProgramSyncHandler;
import supersymmetry.common.rocketry.RocketConfiguration;
import supersymmetry.common.rocketry.spacecraft.SpacecraftInstrument;
import supersymmetry.common.rocketry.spacecraft.SpacecraftProgram;
import supersymmetry.common.warfare.ownership.OwnershipCapture;

/**
 * Writes the {@link RocketConfiguration} for a blueprint.
 */
public class RocketConfigBehavior implements IMui2Factory {

    private static final String BLUEPRINT_KEY = "blueprint";

    @Override
    public ModularPanel buildUI(PlayerInventoryGuiData guiData, PanelSyncManager syncManager, UISettings settings) {
        ItemTarget target = new ItemTarget(guiData);
        settings.canInteractWith(player -> isConfigurer(guiData.getUsedItemStack()));
        ModularPanel panel = ProgramPanel.build("rocket_config", syncManager,
                guiData.getPlayer().world.isRemote ? null : target, false);

        ItemStackHandler blueprintSlot = new ItemStackHandler(1) {

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }
        };
        blueprintSlot.setStackInSlot(0, target.blueprint);
        panel.child(new PhantomItemSlot().slot(new ModularSlot(blueprintSlot, 0)
                .filter(stack -> readBlueprint(stack) != null)
                .changeListener((stack, onlyAmountChanged, client, init) -> {
                    if (!client && !init) {
                        target.setBlueprint(stack);
                    }
                })).pos(7, 5));
        panel.child(IKey.lang("susy.gui.rocket_programmer.blueprint").alignment(Alignment.CenterLeft).scale(0.75F)
                .asWidget().pos(28, 6).size(118, 16)
                .tooltip(tooltip -> tooltip.addLine(IKey.lang("susy.gui.rocket_programmer.blueprint.tooltip"))));

        panel.child(IKey.lang("susy.gui.rocket_programmer.turn_altitude.label").alignment(Alignment.CenterLeft)
                .scale(0.75F).asWidget().pos(154, 6).size(75, 16)
                .tooltip(tooltip -> tooltip.addLine(IKey.lang("susy.gui.rocket_programmer.turn_altitude"))));
        FloatSyncValue turnAltitude = new FloatSyncValue(target.configuration::getTurnAltitude, value -> {
            target.configuration.setTurnAltitude(value);
            target.save();
        });
        panel.child(new TextFieldWidget().setNumbersDouble(value -> Math.clamp(value, 0, 1000)).value(turnAltitude)
                .pos(231, 7).size(38, 14));
        return panel;
    }

    private static boolean isConfigurer(ItemStack stack) {
        return stack.isItemEqual(SuSyMetaItems.ROCKET_CONFIGURER.getStackForm());
    }

    /**
     * @return null if the item is not a finished blueprint
     */
    private static @Nullable AbstractRocketBlueprint readBlueprint(ItemStack stack) {
        AbstractRocketBlueprint blueprint = AbstractRocketBlueprint.fromItem(stack);
        return blueprint != null && blueprint.isFullBlueprint() ? blueprint : null;
    }

    private static final class ItemTarget implements ProgramSyncHandler.Target {

        private final PlayerInventoryGuiData guiData;
        private final RocketConfiguration configuration;
        /** Only remembered to show it again, so this is not a part of what rockets are told. */
        private ItemStack blueprint;

        private ItemTarget(PlayerInventoryGuiData guiData) {
            this.guiData = guiData;
            NBTTagCompound tag = guiData.getUsedItemStack().getTagCompound();
            this.configuration = RocketConfiguration.fromNBT(tag == null ? new NBTTagCompound() : tag);
            this.blueprint = tag == null || !tag.hasKey(BLUEPRINT_KEY) ? ItemStack.EMPTY :
                    new ItemStack(tag.getCompoundTag(BLUEPRINT_KEY));
        }

        private void setBlueprint(ItemStack stack) {
            AbstractRocketBlueprint read = readBlueprint(stack);
            this.blueprint = ItemHandlerHelper.copyStackWithSize(stack, 1);
            this.configuration.setInstruments(
                    read == null ? Collections.emptyList() : SpacecraftInstrument.listNames(read));
            onEdited(this.guiData.getPlayer());
        }

        private void save() {
            ItemStack stack = this.guiData.getUsedItemStack();
            // The player might have just moved it somewhere else
            if (!this.guiData.getPlayer().world.isRemote && isConfigurer(stack)) {
                NBTTagCompound tag = this.configuration.writeToNBT();
                if (!this.blueprint.isEmpty()) {
                    tag.setTag(BLUEPRINT_KEY, this.blueprint.serializeNBT());
                }
                stack.setTagCompound(tag);
            }
        }

        @Override
        public List<String> getInstruments() {
            return this.configuration.getInstruments();
        }

        @Override
        public SpacecraftProgram getProgram() {
            return this.configuration.getProgram();
        }

        @Override
        public void onEdited(EntityPlayer player) {
            this.configuration.setOwnership(OwnershipCapture.captureForPlayer(player));
            save();
        }
    }
}
