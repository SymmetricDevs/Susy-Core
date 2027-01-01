package supersymmetry.common.warfare.ownership;

import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;

import org.jspecify.annotations.Nullable;

import com.feed_the_beast.ftblib.lib.data.ForgeTeam;
import com.feed_the_beast.ftblib.lib.data.NBTDataStorage;
import com.feed_the_beast.ftblib.lib.data.Universe;

/**
 * Persistent durable ownership identity for an FTB team.
 * <p>
 * FTB Library legacy does not expose a durable team UUID: {@link ForgeTeam#getUID()} is a reusable
 * 16-bit short and {@link ForgeTeam#getId()} is a legacy string identifier. This team data
 * generates and stores its own random UUID in the team's {@link NBTDataStorage}, so it survives
 * renames and world reloads while a deleted and recreated team receives a fresh identity.
 */
public class TeamIdentityData implements NBTDataStorage.Data {

    /** Key used by FTB's team data storage to store this data instance. */
    public static final String ID = "susy_team_identity";
    private static final String KEY_TEAM_ID = "teamId";

    private final ForgeTeam team;
    @Nullable private UUID teamId;

    /**
     * Creates identity data for a team. Instances are registered through {@code ForgeTeamDataEvent}
     * by {@link TeamIdentityEvents}.
     *
     * @param team
     *             team this data belongs to
     */
    public TeamIdentityData(ForgeTeam team) {
        this.team = team;
    }

    /**
     * Returns the identity data attached to a team, if it has been registered.
     *
     * @param team
     *             team to inspect, may be null
     * @return the team's identity data, or {@code null} when absent
     */
    @Nullable public static TeamIdentityData get(@Nullable ForgeTeam team) {
        if (team == null) {
            return null;
        }
        NBTDataStorage.Data data = team.getData().getRaw(ID);
        return data instanceof TeamIdentityData ? (TeamIdentityData) data : null;
    }

    @Override
    public String getId() {
        return ID;
    }

    /**
     * Returns this team's durable ownership UUID, generating and marking the team dirty if no UUID
     * exists yet.
     *
     * @return the team's durable UUID, never null
     */
    public UUID getOrCreateTeamId() {
        if (teamId == null) {
            teamId = UUID.randomUUID();
            team.markDirty();
        }
        return teamId;
    }

    /**
     * Finds the currently loaded valid team whose durable identity matches the given UUID.
     *
     * @param teamId
     *               durable team UUID to resolve, may be null
     * @return the matching team, or {@code null} when no loaded team owns the UUID
     */
    @Nullable public static ForgeTeam findTeamByUuid(@Nullable UUID teamId) {
        if (teamId == null) {
            return null;
        }
        Universe universe = Universe.get();
        if (universe == null) {
            return null;
        }
        for (ForgeTeam candidate : universe.getTeams()) {
            if (candidate == null || !candidate.isValid()) {
                continue;
            }
            TeamIdentityData data = get(candidate);
            if (data != null && teamId.equals(data.getOrCreateTeamId())) {
                return candidate;
            }
        }
        return null;
    }

    @Override
    public NBTTagCompound serializeNBT() {
        NBTTagCompound nbt = new NBTTagCompound();
        if (teamId != null) {
            nbt.setUniqueId(KEY_TEAM_ID, teamId);
        }
        return nbt;
    }

    @Override
    public void deserializeNBT(NBTTagCompound nbt) {
        teamId = nbt.hasUniqueId(KEY_TEAM_ID) ? nbt.getUniqueId(KEY_TEAM_ID) : null;
    }
}
