package tr.diyojen.matara;

import org.bukkit.entity.Player;

/**
 * Bir oyuncuya "şu varlıklar şu varlığa biniyor" bilgisini (SetPassengers paketi)
 * gönderir. Sunucu tarafında gerçek bir binme olmaz; yalnızca oyuncunun ekranında
 * bel matarası karakterin üstüne bağlanır. ProtocolLib ya da PacketEvents ile çalışır.
 */
public interface PassengerSender {

    String name();

    void send(Player viewer, int vehicleId, int[] passengerIds);
}
