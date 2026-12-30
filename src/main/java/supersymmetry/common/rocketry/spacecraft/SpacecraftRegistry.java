package supersymmetry.common.rocketry.spacecraft;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import supersymmetry.Supersymmetry;
import supersymmetry.api.SusyLog;

/**
 * Every spacecraft on the server. There is only one registry for all dimensions, since orbits are usually unloaded but
 * the spacecraft in them must keep running.
 */
public class SpacecraftRegistry extends WorldSavedData {

    private static final String DATA_NAME = Supersymmetry.MODID + "_spacecraft";
    private static final int UPDATE_INTERVAL_TICKS = 20;

    private final Map<UUID, Spacecraft> spacecraft = new LinkedHashMap<>();

    // Needed by MapStorage
    public SpacecraftRegistry(String name) {
        super(name);
    }

    public static SpacecraftRegistry get(MinecraftServer server) {
        MapStorage storage = server.getWorld(0).getMapStorage();
        SpacecraftRegistry registry = (SpacecraftRegistry) storage.getOrLoadData(SpacecraftRegistry.class, DATA_NAME);
        if (registry == null) {
            registry = new SpacecraftRegistry(DATA_NAME);
            storage.setData(DATA_NAME, registry);
        }
        return registry;
    }

    /**
     * Called once per server tick.
     */
    public static void tickServer(MinecraftServer server) {
        if (server.getTickCounter() % UPDATE_INTERVAL_TICKS == 0) {
            get(server).update(server);
        }
    }

    private void update(MinecraftServer server) {
        if (this.spacecraft.isEmpty()) {
            return;
        }
        World overworld = server.getWorld(0);
        for (Spacecraft craft : this.spacecraft.values()) {
            boolean crewOnline = craft.getCrew().stream()
                    .anyMatch(player -> server.getPlayerList().getPlayerByUUID(player) != null);
            craft.update(UPDATE_INTERVAL_TICKS / 20.0, overworld.getWorldTime(), crewOnline);
            SpacecraftTransport.updateCrew(server, craft);
            sendNotifications(server, craft);
        }
        this.spacecraft.values().removeIf(Spacecraft::isDeorbited);
        markDirty();
    }

    private static void sendNotifications(MinecraftServer server, Spacecraft craft) {
        List<ITextComponent> notifications = craft.takeNotifications();
        if (notifications.isEmpty()) {
            return;
        }
        Set<UUID> recipients = new HashSet<>(craft.getCrew());
        if (craft.getOwnership().getPlayerId() != null) {
            recipients.add(craft.getOwnership().getPlayerId());
        }
        for (UUID id : recipients) {
            EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(id);
            if (player != null) {
                notifications.forEach(player::sendMessage);
            }
        }
    }

    public void add(Spacecraft craft) {
        this.spacecraft.put(craft.getId(), craft);
        markDirty();
    }

    public @Nullable Spacecraft remove(UUID id) {
        markDirty();
        return this.spacecraft.remove(id);
    }

    public @Nullable Spacecraft getSpacecraft(UUID id) {
        return this.spacecraft.get(id);
    }

    public Collection<Spacecraft> getAll() {
        return Collections.unmodifiableCollection(this.spacecraft.values());
    }

    @Override
    public void readFromNBT(@NonNull NBTTagCompound tag) {
        this.spacecraft.clear();
        NBTTagList list = tag.getTagList("spacecraft", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            Spacecraft craft = Spacecraft.fromNBT(list.getCompoundTagAt(i));
            this.spacecraft.put(craft.getId(), craft);
        }
        SusyLog.logger.info("Loaded {} spacecraft", this.spacecraft.size());
    }

    @Override
    public @NonNull NBTTagCompound writeToNBT(@NonNull NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (Spacecraft craft : this.spacecraft.values()) {
            list.appendTag(craft.writeToNBT());
        }
        tag.setTag("spacecraft", list);
        return tag;
    }
}
