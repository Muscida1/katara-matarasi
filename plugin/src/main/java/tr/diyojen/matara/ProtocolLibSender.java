package tr.diyojen.matara;

import org.bukkit.entity.Player;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.PacketContainer;

/** Bu sınıf yalnızca ProtocolLib kuruluysa yüklenir. */
final class ProtocolLibSender implements PassengerSender {

    private final ProtocolManager manager = ProtocolLibrary.getProtocolManager();

    @Override
    public String name() {
        return "ProtocolLib";
    }

    @Override
    public void send(final Player viewer, final int vehicleId, final int[] passengerIds) {
        final PacketContainer packet = this.manager.createPacket(PacketType.Play.Server.MOUNT);
        packet.getIntegers().write(0, vehicleId);
        packet.getIntegerArrays().write(0, passengerIds);
        this.manager.sendServerPacket(viewer, packet);
    }
}
