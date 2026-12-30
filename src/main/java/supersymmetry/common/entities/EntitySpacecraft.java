package supersymmetry.common.entities;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.cleanroommc.modularui.api.IGuiHolder;
import com.cleanroommc.modularui.factory.EntityGuiData;
import com.cleanroommc.modularui.factory.GuiFactories;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;

import supersymmetry.api.space.Planetoid;
import supersymmetry.api.space.dimension.WorldProviderSpace;
import supersymmetry.common.mui.rocketry.ProgramPanel;
import supersymmetry.common.mui.rocketry.ProgramSyncHandler;
import supersymmetry.common.rocketry.spacecraft.Spacecraft;
import supersymmetry.common.rocketry.spacecraft.SpacecraftProgram;
import supersymmetry.common.rocketry.spacecraft.SpacecraftRegistry;
import supersymmetry.common.rocketry.spacecraft.SpacecraftTransport;

/**
 * Lets the crew ride a {@link Spacecraft} in its orbit dimension. This holds no state of its own, and only exists while
 * somebody is around.
 */
public class EntitySpacecraft extends Entity implements IGuiHolder<EntityGuiData> {

    private static final int SEATS = 4;
    private static final double VISIBLE_RANGE = 64;

    private @Nullable UUID spacecraftId;

    public EntitySpacecraft(World world) {
        super(world);
        setSize(3, 7.2F);
        setNoGravity(true);
        this.ignoreFrustumCheck = true;
    }

    public EntitySpacecraft(World world, UUID spacecraftId) {
        this(world);
        this.spacecraftId = spacecraftId;
    }

    @Override
    protected void entityInit() {}

    public @Nullable UUID getSpacecraftId() {
        return this.spacecraftId;
    }

    /**
     * Only works on the server.
     */
    private @Nullable Spacecraft getSpacecraft() {
        return this.spacecraftId == null || this.world.isRemote ? null :
                SpacecraftRegistry.get(this.world.getMinecraftServer()).getSpacecraft(this.spacecraftId);
    }

    public boolean isLifeSupportActive() {
        Spacecraft spacecraft = getSpacecraft();
        return spacecraft != null && spacecraft.isLifeSupportActive();
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!this.world.isRemote && this.ticksExisted % 20 == 0 && !shouldExist()) {
            setDead();
        }
    }

    private boolean shouldExist() {
        Spacecraft spacecraft = getSpacecraft();
        Planetoid body = spacecraft == null ? null : spacecraft.getBody();
        if (body == null) {
            return false;
        }
        Integer orbitDimension = WorldProviderSpace.getOrbitDimension(body.getDimension());
        return orbitDimension != null && orbitDimension == this.dimension &&
                SpacecraftTransport.claimView(spacecraft, this) && (!spacecraft.getCrew().isEmpty() ||
                        this.world.isAnyPlayerWithinRangeAt(this.posX, this.posY, this.posZ, VISIBLE_RANGE));
    }

    @Override
    public boolean processInitialInteract(@NotNull EntityPlayer player, @NotNull EnumHand hand) {
        Spacecraft spacecraft = getSpacecraft();
        if (hand != EnumHand.MAIN_HAND || spacecraft == null) {
            return this.world.isRemote;
        }
        if (player.isRidingSameEntity(this)) {
            GuiFactories.entity().open(player, this);
        } else if (player.startRiding(this)) {
            spacecraft.addCrew(player.getUniqueID());
        }
        return true;
    }

    @Override
    public ModularPanel buildUI(EntityGuiData data, PanelSyncManager syncManager, UISettings settings) {
        Spacecraft spacecraft = getSpacecraft();
        return ProgramPanel.build("spacecraft", syncManager, spacecraft == null ? null : new ProgramTarget(spacecraft),
                true);
    }

    /**
     * The crew may control their spacecraft without any restrictions.
     */
    private record ProgramTarget(Spacecraft spacecraft) implements ProgramSyncHandler.Target {

        @Override
        public List<String> getInstruments() {
            return this.spacecraft.getInstrumentNames();
        }

        @Override
        public SpacecraftProgram getProgram() {
            return this.spacecraft.getProgram();
        }

        @Override
        public Set<Integer> getSpentInstruments() {
            return IntStream.range(0, this.spacecraft.getInstruments().size())
                    .filter(i -> this.spacecraft.getInstruments().get(i).isSpent()).boxed()
                    .collect(Collectors.toSet());
        }

        @Override
        public Integer getDimension() {
            Planetoid body = this.spacecraft.getBody();
            return body == null ? null : body.getDimension();
        }

        @Override
        public int getTravelBudget() {
            return this.spacecraft.getTravelBudget();
        }

        @Override
        public ITextComponent getStatus() {
            return new TextComponentTranslation("susy.spacecraft.gui.status",
                    Math.round(100 * this.spacecraft.getEnergy() / Math.max(1, this.spacecraft.getEnergyCapacity())),
                    Math.round(this.spacecraft.getTemperature()),
                    new TextComponentTranslation("susy.spacecraft.gui.life_support." +
                            (this.spacecraft.isLifeSupportActive() ? "on" : "off")),
                    this.spacecraft.getCargo().getCurrentVolume(), this.spacecraft.getCargo().getMaxVolume());
        }

        @Override
        public void runAction(int instrument, String action, Object[] args) {
            this.spacecraft.runAction(instrument, action, args);
        }
    }

    @Override
    protected boolean canFitPassenger(@NotNull Entity passenger) {
        return getPassengers().size() < SEATS;
    }

    @Override
    protected void removePassenger(@NotNull Entity passenger) {
        super.removePassenger(passenger);
        // Anything else that removes the player, such as logging out, does not mean that they want to leave
        Spacecraft spacecraft = getSpacecraft();
        if (spacecraft != null && passenger.isSneaking()) {
            spacecraft.removeCrew(passenger.getUniqueID());
        }
    }

    @Override
    public double getMountedYOffset() {
        return 5;
    }

    @Override
    public boolean canBeCollidedWith() {
        return !this.isDead;
    }

    @Override
    public boolean canRiderInteract() {
        return true;
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    protected void readEntityFromNBT(@NotNull NBTTagCompound tag) {
        this.spacecraftId = tag.hasUniqueId("spacecraft") ? tag.getUniqueId("spacecraft") : null;
    }

    @Override
    protected void writeEntityToNBT(@NotNull NBTTagCompound tag) {
        if (this.spacecraftId != null) {
            tag.setUniqueId("spacecraft", this.spacecraftId);
        }
    }
}
