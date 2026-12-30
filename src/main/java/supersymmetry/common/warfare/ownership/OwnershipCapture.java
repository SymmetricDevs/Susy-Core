package supersymmetry.common.warfare.ownership;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import org.jspecify.annotations.Nullable;

import com.feed_the_beast.ftblib.lib.data.ForgeTeam;
import com.feed_the_beast.ftblib.lib.math.ChunkDimPos;
import com.feed_the_beast.ftbutilities.data.ClaimedChunks;

import supersymmetry.api.warfare.ownership.Ownership;
import supersymmetry.common.faction.FactionHateManager;

/**
 * Server-side helpers that snapshot ownership when a player places a machine.
 * <p>
 * FTB Utilities chunk claims take precedence over the placing player's team. If the chunk is not
 * claimed, the player's current valid FTB team is used; otherwise the player is recorded alone.
 * All FTB queries are lazy and must only be performed on the logical server.
 */
public final class OwnershipCapture {

    private OwnershipCapture() {}

    /**
     * Captures ownership for a player without considering chunk claims.
     *
     * @param player
     *               placing or responsible player
     * @return team ownership with player attribution when the player belongs to a valid FTB team,
     *         otherwise player ownership, or {@link Ownership#NONE} for a null player
     */
    public static Ownership captureForPlayer(@Nullable EntityPlayer player) {
        if (player == null) {
            return Ownership.NONE;
        }
        UUID playerId = player.getGameProfile().getId();
        ForgeTeam team = FactionHateManager.getTeam(player);
        if (team != null) {
            Ownership teamOwnership = ownershipForTeam(team, playerId);
            if (teamOwnership != null) {
                return teamOwnership;
            }
        }
        return Ownership.player(playerId);
    }

    /**
     * Captures ownership for a block placement. A valid FTB Utilities chunk claim owns the placed
     * block, with the placing player recorded as attribution. Unclaimed chunks fall back to the
     * placing player's team or the player alone.
     *
     * @param placer
     *               player placing the block
     * @param world
     *               world where the block is being placed
     * @param pos
     *               position of the placed block
     * @return the captured ownership, never null
     */
    public static Ownership captureForPlacement(@Nullable EntityPlayer placer, @Nullable World world,
                                                @Nullable BlockPos pos) {
        if (placer == null) {
            return Ownership.NONE;
        }
        UUID playerId = placer.getGameProfile().getId();
        if (world != null && pos != null && !world.isRemote && ClaimedChunks.isActive() &&
                ClaimedChunks.instance != null) {
            ChunkDimPos chunk = new ChunkDimPos(pos, world.provider.getDimension());
            ForgeTeam chunkTeam = ClaimedChunks.instance.getChunkTeam(chunk);
            if (chunkTeam != null && chunkTeam.isValid()) {
                Ownership teamOwnership = ownershipForTeam(chunkTeam, playerId);
                if (teamOwnership != null) {
                    return teamOwnership;
                }
            }
        }
        return captureForPlayer(placer);
    }

    @Nullable private static Ownership ownershipForTeam(ForgeTeam team, UUID playerId) {
        TeamIdentityData data = TeamIdentityData.get(team);
        if (data == null) {
            return null;
        }
        return Ownership.team(data.getOrCreateTeamId(), playerId);
    }
}
