package tr.diyojen.matara;

import org.bukkit.entity.Player;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;

/** Bu sınıf yalnızca PacketEvents kuruluysa yüklenir. */
final class PacketEventsSender implements PassengerSender {

    @Override
    public String name() {
        return "PacketEvents";
    }

    @Override
    public void send(final Player viewer, final int vehicleId, final int[] passengerIds) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer,
                new WrapperPlayServerSetPassengers(vehicleId, passengerIds));
    }
}
