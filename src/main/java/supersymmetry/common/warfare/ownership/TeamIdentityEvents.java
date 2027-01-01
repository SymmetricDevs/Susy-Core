package supersymmetry.common.warfare.ownership;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import com.feed_the_beast.ftblib.events.team.ForgeTeamDataEvent;

import supersymmetry.Supersymmetry;

/**
 * Registers the durable team identity data on every FTB team, following the same pattern used by
 * {@code TeamHateData} in the faction package.
 */
@Mod.EventBusSubscriber(modid = Supersymmetry.MODID)
public final class TeamIdentityEvents {

    private TeamIdentityEvents() {}

    /**
     * Attaches {@link TeamIdentityData} to newly created or loaded FTB teams.
     *
     * @param event
     *              team data event fired during team construction
     */
    @SubscribeEvent
    public static void onTeamData(ForgeTeamDataEvent event) {
        event.register(new TeamIdentityData(event.getTeam()));
    }
}
