package tr.diyojen.matara;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import io.papermc.paper.event.player.PlayerTrackEntityEvent;

/**
 * /matara göster ile açılan kozmetik bel matarası.
 *
 * Sunucuda kalıcı olmayan gerçek bir ItemDisplay oluşturulur ve her tick oyuncunun
 * yanına taşınır. Oyunculara ayrıca (ProtocolLib ya da PacketEvents ile) bu
 * varlığın oyuncuya "bindiği" bilgisi gönderilir; böylece istemcide karakterin
 * gövdesine yapışık durur. Sunucu bunu gerçek binme saymadığı için ışınlanmalar
 * etkilenmez. Sol el kullanılmaz.
 */
public final class MataraBelt extends BukkitRunnable implements Listener {

    /** Oyuncu modeli pikseli (1/16 blok * 0.9375 oyuncu ölçeği). */
    private static final double PX = 0.9375 / 16.0;
    /** Bel modelinin tasarlandığı ölçek (bel_kemer.py: SC). */
    private static final double MODEL_SCALE = 0.72;
    /** Model merkezinin oyuncu modelindeki yeri (piksel; x sol, y boyundan aşağı, z arka). */
    private static final double P0_LEFT = 5.7;
    private static final double P0_DOWN = 16.4;
    private static final double P0_BACK = 0.4;

    private final KataraMatarasiPlugin plugin;
    private final MataraItem items;
    private final PassengerSender sender;
    private final NamespacedKey prefKey;
    private final Map<UUID, ItemDisplay> displays = new HashMap<>();
    private final Map<UUID, Float> lastYaw = new HashMap<>();
    private final Map<UUID, Double> lastHeight = new HashMap<>();
    private int tick;

    double vertical;
    boolean flip;
    double scaleFactor;
    int smoothing;

    public MataraBelt(final KataraMatarasiPlugin plugin, final MataraItem items, final PassengerSender sender) {
        this.plugin = plugin;
        this.items = items;
        this.sender = sender;
        this.prefKey = new NamespacedKey(plugin, "bel_goster");
        this.vertical = plugin.getConfig().getDouble("bel.dikey", 0.0);
        this.flip = plugin.getConfig().getBoolean("bel.cevir", false);
        this.scaleFactor = plugin.getConfig().getDouble("bel.olcek", 1.0);
        this.smoothing = Math.max(0, Math.min(3, plugin.getConfig().getInt("bel.yumusatma", 1)));
    }

    public boolean available() {
        return this.sender != null;
    }

    public String senderName() {
        return this.sender == null ? "yok" : this.sender.name();
    }

    // ------------------------------------------------------------------ komutlar

    public void show(final Player player) {
        if (this.sender == null) {
            player.sendMessage("§cBel görünümü bu sunucuda kullanılamıyor (ProtocolLib veya PacketEvents gerekli).");
            return;
        }
        if (this.items.activeSlot(player.getInventory()) < 0) {
            player.sendMessage("§cBelinde göstermek için üzerinde Katara'nın Su Matarası olmalı.");
            return;
        }
        player.getPersistentDataContainer().set(this.prefKey, PersistentDataType.BYTE, (byte) 1);
        player.sendMessage("§3Matara artık belinde görünüyor. §7Kaldırmak için: §f/matara gizle");
    }

    public void hide(final Player player) {
        player.getPersistentDataContainer().remove(this.prefKey);
        this.remove(player.getUniqueId());
        player.sendMessage("§3Bel görünümü kaldırıldı.");
    }

    private boolean wants(final Player player) {
        final Byte value = player.getPersistentDataContainer().get(this.prefKey, PersistentDataType.BYTE);
        return value != null && value == 1;
    }

    // ------------------------------------------------------------------ her tick

    @Override
    public void run() {
        this.tick++;
        final Set<UUID> seen = new HashSet<>();
        for (final Player player : Bukkit.getOnlinePlayers()) {
            if (!this.wants(player)) {
                continue;
            }
            final UUID id = player.getUniqueId();
            if (this.items.activeSlot(player.getInventory()) < 0) {
                player.getPersistentDataContainer().remove(this.prefKey);
                this.remove(id);
                player.sendMessage("§7Matara artık üzerinde değil, bel görünümü kaldırıldı.");
                continue;
            }
            if (!this.visible(player)) {
                this.remove(id);
                continue;
            }
            seen.add(id);
            ItemDisplay display = this.displays.get(id);
            if (display == null || !display.isValid() || display.getWorld() != player.getWorld()) {
                this.remove(id);
                display = this.spawn(player);
                this.displays.put(id, display);
                this.syncLater(player, display, 1L);
                this.syncLater(player, display, 10L);
            }
            display.teleport(this.anchor(player));
            final float yaw = player.getBodyYaw();
            final double height = player.getHeight();
            final Float last = this.lastYaw.get(id);
            final Double lastH = this.lastHeight.get(id);
            if (last == null || Math.abs(last - yaw) > 0.05f || lastH == null || Math.abs(lastH - height) > 0.01) {
                display.setInterpolationDelay(0);
                display.setInterpolationDuration(this.smoothing);
                display.setTransformation(this.transformation(player));
                this.lastYaw.put(id, yaw);
                this.lastHeight.put(id, height);
            }
            if (this.tick % 40 == 0) {
                this.sync(player, display);
            }
        }
        final Iterator<Map.Entry<UUID, ItemDisplay>> it = this.displays.entrySet().iterator();
        while (it.hasNext()) {
            final Map.Entry<UUID, ItemDisplay> e = it.next();
            if (!seen.contains(e.getKey())) {
                e.getValue().remove();
                this.lastYaw.remove(e.getKey());
                this.lastHeight.remove(e.getKey());
                it.remove();
            }
        }
    }

    private boolean visible(final Player player) {
        return !player.isDead()
                && player.getGameMode() != GameMode.SPECTATOR
                && !player.isInvisible()
                && !player.isGliding()
                && !player.isSwimming()
                && !player.isSleeping();
    }

    /** İstemcide binen varlığın durduğu yer: oyuncunun ayakları + boyu. */
    private Location anchor(final Player player) {
        final Location loc = player.getLocation();
        loc.setYaw(0f);
        loc.setPitch(0f);
        return loc.add(0, player.getHeight(), 0);
    }

    private ItemDisplay spawn(final Player player) {
        return player.getWorld().spawn(this.anchor(player), ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setItemStack(this.items.beltModel());
            d.setTeleportDuration(1);
            d.setInterpolationDuration(this.smoothing);
            d.setTransformation(this.transformation(player));
        });
    }

    Transformation transformation(final Player player) {
        final double yaw = Math.toRadians(player.getBodyYaw());
        // yaw 0 = güney (+Z). Oyuncunun önü f, solu l.
        final double fx = -Math.sin(yaw);
        final double fz = Math.cos(yaw);
        final double lx = Math.cos(yaw);
        final double lz = Math.sin(yaw);
        final double left = P0_LEFT * PX;
        final double forward = -P0_BACK * PX;
        final double up = (24.0 - P0_DOWN) * PX - player.getHeight() + this.vertical;
        final Vector3f translation = new Vector3f(
                (float) (lx * left + fx * forward),
                (float) up,
                (float) (lz * left + fz * forward));
        // Model ekseni: x -> ön, y -> yukarı, z -> sağ. ItemDisplay modeli Y ekseninde
        // 180° çevirerek çizdiği için açı 90° - yaw olur (bel.cevir ile 180° eklenir).
        final double angle = Math.PI / 2 - yaw + (this.flip ? Math.PI : 0);
        final Quaternionf rotation = new Quaternionf().rotateY((float) angle);
        final float s = (float) (MODEL_SCALE * 0.9375 * this.scaleFactor);
        return new Transformation(translation, rotation, new Vector3f(s, s, s), new Quaternionf());
    }

    // ------------------------------------------------------------------ binme paketi

    private void syncLater(final Player owner, final ItemDisplay display, final long delay) {
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (owner.isOnline() && display.isValid()) {
                this.sync(owner, display);
            }
        }, delay);
    }

    /** Oyuncunun kendisine ve onu gören herkese binme bilgisini gönderir. */
    private void sync(final Player owner, final ItemDisplay display) {
        this.sendTo(owner, owner, display);
        for (final Player viewer : owner.getTrackedBy()) {
            this.sendTo(viewer, owner, display);
        }
    }

    private void sendTo(final Player viewer, final Player owner, final ItemDisplay display) {
        try {
            this.sender.send(viewer, owner.getEntityId(), new int[] { display.getEntityId() });
        } catch (final RuntimeException e) {
            this.plugin.getLogger().log(Level.FINE, "Binme paketi gönderilemedi", e);
        }
    }

    /** Biri bel matarası olan bir oyuncuyu ya da onun matarasını görmeye başlayınca. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrack(final PlayerTrackEntityEvent event) {
        if (this.sender == null) {
            return;
        }
        final Entity entity = event.getEntity();
        for (final Map.Entry<UUID, ItemDisplay> e : this.displays.entrySet()) {
            final ItemDisplay display = e.getValue();
            final Player owner = Bukkit.getPlayer(e.getKey());
            if (owner == null) {
                continue;
            }
            if (entity.getEntityId() == display.getEntityId() || entity.getEntityId() == owner.getEntityId()) {
                final Player viewer = event.getPlayer();
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                    if (viewer.isOnline() && owner.isOnline() && display.isValid()) {
                        this.sendTo(viewer, owner, display);
                    }
                }, 2L);
            }
        }
    }

    @EventHandler
    public void onQuit(final PlayerQuitEvent event) {
        this.remove(event.getPlayer().getUniqueId());
    }

    private void remove(final UUID id) {
        final ItemDisplay display = this.displays.remove(id);
        this.lastYaw.remove(id);
        this.lastHeight.remove(id);
        if (display != null) {
            display.remove();
        }
    }

    public void shutdown() {
        for (final ItemDisplay display : this.displays.values()) {
            display.remove();
        }
        this.displays.clear();
        try {
            this.cancel();
        } catch (final IllegalStateException ignored) {
            // zamanlanmamış
        }
    }

    // ------------------------------------------------------------------ yönetici ayarı

    /** /matara ayar <dikey|olcek|yumusatma|cevir> [değer] — oyunda ince ayar, config'e kaydedilir. */
    public String adjust(final String key, final String value) {
        switch (key) {
            case "dikey":
                this.vertical = Double.parseDouble(value);
                this.plugin.getConfig().set("bel.dikey", this.vertical);
                break;
            case "olcek":
                this.scaleFactor = Double.parseDouble(value);
                this.plugin.getConfig().set("bel.olcek", this.scaleFactor);
                break;
            case "yumusatma":
                this.smoothing = Math.max(0, Math.min(3, (int) Double.parseDouble(value)));
                this.plugin.getConfig().set("bel.yumusatma", this.smoothing);
                break;
            case "cevir":
                this.flip = !this.flip;
                this.plugin.getConfig().set("bel.cevir", this.flip);
                break;
            default:
                return null;
        }
        this.plugin.saveConfig();
        this.lastYaw.clear();
        return "dikey=" + this.vertical + " olcek=" + this.scaleFactor + " cevir=" + this.flip + " yumusatma=" + this.smoothing;
    }
}
