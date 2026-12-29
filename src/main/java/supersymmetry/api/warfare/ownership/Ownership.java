package supersymmetry.api.warfare.ownership;

import java.util.Objects;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.Constants;

import org.jspecify.annotations.Nullable;

/**
 * Immutable, serializable ownership reference for warfare objects and machines.
 * <p>
 * The kind of ownership determines which identity fields are used:
 * <ul>
 * <li>{@link Kind#TEAM} stores a durable FTB team UUID and optionally the owning player's UUID for
 * attribution. The team is authoritative for friend/foe checks; the player is a fallback and
 * record of who placed or fired the object.</li>
 * <li>{@link Kind#PLAYER} stores a player UUID for owners that do not belong to an FTB team.</li>
 * <li>{@link Kind#FACTION} stores a bot faction key matching the {@code susy.faction} entity
 * tag and {@code TeamHateData} keys.</li>
 * <li>{@link Kind#NONE} represents an unowned or environmental object.</li>
 * </ul>
 * <p>
 * This class is pure data and never resolves FTB state. Resolution must happen server-side at query
 * time so the value remains safe to load before the FTB {@code Universe} is available.
 */
public final class Ownership {

    /**
     * Discriminator describing which kind of identity this ownership carries.
     */
    public enum Kind {
        /** Owned by an FTB team, identified by the durable UUID in {@code TeamIdentityData}. */
        TEAM,
        /** Owned by a player without an FTB team. */
        PLAYER,
        /** Owned by a bot faction identified by its faction key. */
        FACTION,
        /** Unowned or environmental. Never treated as friendly. */
        NONE
    }

    private static final String KEY_KIND = "kind";
    private static final String KEY_TEAM = "teamId";
    private static final String KEY_PLAYER = "playerId";
    private static final String KEY_FACTION = "factionId";

    /** Shared unowned ownership instance. */
    public static final Ownership NONE = new Ownership(Kind.NONE, null, null, null);

    private final Kind kind;
    @Nullable private final UUID teamId;
    @Nullable private final UUID playerId;
    @Nullable private final String factionId;

    private Ownership(Kind kind, @Nullable UUID teamId, @Nullable UUID playerId, @Nullable String factionId) {
        this.kind = kind;
        this.teamId = teamId;
        this.playerId = playerId;
        this.factionId = factionId;
    }

    /**
     * Creates a team-owned reference.
     *
     * @param teamId
     *                 durable FTB team identity UUID, must not be null
     * @param playerId
     *                 optional UUID of the player responsible for the object
     * @return a team ownership reference
     */
    public static Ownership team(UUID teamId, @Nullable UUID playerId) {
        Objects.requireNonNull(teamId, "teamId");
        return new Ownership(Kind.TEAM, teamId, playerId, null);
    }

    /**
     * Creates a team-owned reference without player attribution.
     *
     * @param teamId
     *               durable FTB team identity UUID, must not be null
     * @return a team ownership reference
     */
    public static Ownership team(UUID teamId) {
        return team(teamId, null);
    }

    /**
     * Creates a player-owned reference for a player without a valid FTB team.
     *
     * @param playerId
     *                 player UUID, must not be null
     * @return a player ownership reference
     */
    public static Ownership player(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");
        return new Ownership(Kind.PLAYER, null, playerId, null);
    }

    /**
     * Creates a bot-faction-owned reference.
     *
     * @param factionId
     *                  non-empty faction key matching the existing {@code susy.faction} tags
     * @return a faction ownership reference
     */
    public static Ownership faction(String factionId) {
        if (factionId == null || factionId.isEmpty()) {
            throw new IllegalArgumentException("factionId must not be null or empty");
        }
        return new Ownership(Kind.FACTION, null, null, factionId);
    }

    /**
     * Returns which identity kind this ownership represents.
     *
     * @return the ownership kind
     */
    public Kind getKind() {
        return kind;
    }

    /**
     * Returns the durable FTB team UUID, or {@code null} when this is not a team owner.
     *
     * @return the team UUID, if present
     */
    @Nullable public UUID getTeamId() {
        return teamId;
    }

    /**
     * Returns the owning or attributing player UUID, or {@code null} when no player is recorded.
     *
     * @return the player UUID, if present
     */
    @Nullable public UUID getPlayerId() {
        return playerId;
    }

    /**
     * Returns the bot faction key, or {@code null} when this is not a faction owner.
     *
     * @return the faction key, if present
     */
    @Nullable public String getFactionId() {
        return factionId;
    }

    /**
     * Returns whether this ownership refers to any actual owner.
     *
     * @return {@code true} unless this is {@link #NONE}
     */
    public boolean isPresent() {
        return kind != Kind.NONE;
    }

    /**
     * Serializes this ownership into a new NBT compound tag.
     *
     * @return a compound tag describing this ownership
     */
    public NBTTagCompound toNBT() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(KEY_KIND, kind.name());
        if (teamId != null) {
            tag.setUniqueId(KEY_TEAM, teamId);
        }
        if (playerId != null) {
            tag.setUniqueId(KEY_PLAYER, playerId);
        }
        if (factionId != null) {
            tag.setString(KEY_FACTION, factionId);
        }
        return tag;
    }

    /**
     * Reads ownership from a compound tag previously produced by {@link #toNBT()}. Missing,
     * empty, or malformed data is treated as {@link #NONE} so corrupt saves never grant friendly
     * status.
     *
     * @param tag
     *            serialized ownership compound, may be null
     * @return the decoded ownership, never null
     */
    public static Ownership fromNBT(@Nullable NBTTagCompound tag) {
        if (tag == null) {
            return NONE;
        }

        Kind decodedKind;
        try {
            decodedKind = Kind.valueOf(tag.getString(KEY_KIND));
        } catch (IllegalArgumentException exception) {
            return NONE;
        }

        switch (decodedKind) {
            case TEAM: {
                UUID decodedTeam = tag.hasUniqueId(KEY_TEAM) ? tag.getUniqueId(KEY_TEAM) : null;
                if (decodedTeam == null) {
                    return NONE;
                }
                UUID decodedPlayer = tag.hasUniqueId(KEY_PLAYER) ? tag.getUniqueId(KEY_PLAYER) : null;
                return team(decodedTeam, decodedPlayer);
            }
            case PLAYER: {
                UUID decodedPlayer = tag.hasUniqueId(KEY_PLAYER) ? tag.getUniqueId(KEY_PLAYER) : null;
                return decodedPlayer == null ? NONE : player(decodedPlayer);
            }
            case FACTION: {
                String decodedFaction = tag.getString(KEY_FACTION);
                return decodedFaction.isEmpty() ? NONE : faction(decodedFaction);
            }
            case NONE:
            default:
                return NONE;
        }
    }

    /**
     * Writes ownership under a key in a parent compound tag. Unowned references remove the key so
     * stale data is not left behind.
     *
     * @param ownership
     *                  ownership to write, may be null
     * @param parent
     *                  compound tag to write into
     * @param key
     *                  key under which to store the ownership compound
     */
    public static void writeToNBT(@Nullable Ownership ownership, NBTTagCompound parent, String key) {
        if (ownership == null || !ownership.isPresent()) {
            parent.removeTag(key);
        } else {
            parent.setTag(key, ownership.toNBT());
        }
    }

    /**
     * Reads ownership stored under a key in a parent compound tag.
     *
     * @param parent
     *               compound tag to read from
     * @param key
     *               key holding the ownership compound
     * @return the decoded ownership, or {@link #NONE} when absent or malformed
     */
    public static Ownership readFromNBT(NBTTagCompound parent, String key) {
        if (!parent.hasKey(key, Constants.NBT.TAG_COMPOUND)) {
            return NONE;
        }
        return fromNBT(parent.getCompoundTag(key));
    }

    @Override
    public boolean equals(@Nullable Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Ownership)) {
            return false;
        }
        Ownership other = (Ownership) obj;
        return kind == other.kind && Objects.equals(teamId, other.teamId) && Objects.equals(playerId, other.playerId) &&
                Objects.equals(factionId, other.factionId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, teamId, playerId, factionId);
    }

    @Override
    public String toString() {
        switch (kind) {
            case TEAM:
                return playerId == null ? "TEAM[teamId=" + teamId + "]" :
                        "TEAM[teamId=" + teamId + ", playerId=" + playerId + "]";
            case PLAYER:
                return "PLAYER[playerId=" + playerId + "]";
            case FACTION:
                return "FACTION[factionId=" + factionId + "]";
            case NONE:
            default:
                return "NONE";
        }
    }
}
