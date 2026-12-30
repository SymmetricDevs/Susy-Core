package supersymmetry.common.item.behavior;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.factory.PlayerInventoryGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.FloatSyncValue;
import com.cleanroommc.modularui.value.sync.InteractionSyncHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;

import dev.tianmi.sussypatches.api.item.IMui2Factory;
import supersymmetry.api.rocketry.rockets.AbstractRocketBlueprint;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.mui.rocketry.ProgramPanel;
import supersymmetry.common.mui.rocketry.ProgramSyncHandler;
import supersymmetry.common.rocketry.RocketConfiguration;
import supersymmetry.common.rocketry.spacecraft.SpacecraftInstrument;
import supersymmetry.common.rocketry.spacecraft.SpacecraftProgram;
import supersymmetry.common.warfare.ownership.OwnershipCapture;

/**
 * Writes the {@link RocketConfiguration} for a blueprint.
 */
public class RocketConfigBehavior implements IMui2Factory {

    @Override
    public ModularPanel buildUI(PlayerInventoryGuiData guiData, PanelSyncManager syncManager, UISettings settings) {
        ItemTarget target = new ItemTarget(guiData);
        settings.canInteractWith(player -> isConfigurer(guiData.getUsedItemStack()));
        ModularPanel panel = ProgramPanel.build("rocket_config", syncManager,
                guiData.getPlayer().world.isRemote ? null : target, false);

        ButtonWidget<?> blueprintButton = new ButtonWidget<>();
        panel.child(blueprintButton.pos(7, 6).size(140, 16)
                .overlay(IKey.lang("susy.gui.rocket_programmer.read_blueprint").scale(0.75F))
                .tooltip(tooltip -> tooltip.addLine(IKey.lang("susy.gui.rocket_programmer.read_blueprint.tooltip")))
                .syncHandler(new InteractionSyncHandler().setOnMousePressed(mouse -> {
                    if (!guiData.getPlayer().world.isRemote) {
                        target.readBlueprint(syncManager.getCursorItem());
                    }
                })));

        panel.child(IKey.lang("susy.gui.rocket_programmer.turn_altitude").scale(0.75F).asWidget().pos(154, 6)
                .size(75, 16));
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

    private static final class ItemTarget implements ProgramSyncHandler.Target {

        private final PlayerInventoryGuiData guiData;
        private final RocketConfiguration configuration;

        private ItemTarget(PlayerInventoryGuiData guiData) {
            this.guiData = guiData;
            NBTTagCompound tag = guiData.getUsedItemStack().getTagCompound();
            this.configuration = RocketConfiguration.fromNBT(tag == null ? new NBTTagCompound() : tag);
        }

        private void readBlueprint(ItemStack stack) {
            AbstractRocketBlueprint blueprint = AbstractRocketBlueprint.fromItem(stack);
            if (blueprint != null && blueprint.isFullBlueprint()) {
                this.configuration.setInstruments(SpacecraftInstrument.listNames(blueprint));
                onEdited(this.guiData.getPlayer());
            }
        }

        private void save() {
            ItemStack stack = this.guiData.getUsedItemStack();
            // The player might have just moved it somewhere else
            if (!this.guiData.getPlayer().world.isRemote && isConfigurer(stack)) {
                stack.setTagCompound(this.configuration.writeToNBT());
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
