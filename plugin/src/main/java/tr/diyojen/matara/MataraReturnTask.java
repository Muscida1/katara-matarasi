package tr.diyojen.matara;

import java.util.function.Consumer;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.ElementalAbility;
import com.projectkorra.projectkorra.util.TempBlock;

/**
 * PK'nin WaterReturn (Bottlebending) yeteneğinin matara versiyonu.
 * Su, bırakıldığı yerden her tick bir blok oyuncuya doğru akar; oyuncuya
 * ulaşırsa mataraya 1 şişe geri eklenir. Yolda katı bir bloğa çarparsa,
 * menzil (30 blok) aşılırsa, oyuncu bükemez hale gelirse ya da ayrılırsa
 * su kaybolur.
 */
public final class MataraReturnTask extends BukkitRunnable {

    private static final double RANGE = 30;

    private final Player player;
    private final MataraItem items;
    private final Consumer<MataraReturnTask> onFinish;
    private Location location;
    private TempBlock block;
    private boolean started;
    private boolean finished;

    public MataraReturnTask(final Player player, final Location start, final MataraItem items,
            final Consumer<MataraReturnTask> onFinish) {
        this.player = player;
        this.location = start.clone();
        this.items = items;
        this.onFinish = onFinish;
    }

    public Player player() {
        return this.player;
    }

    @Override
    public void run() {
        try {
            this.tick();
        } catch (final RuntimeException e) {
            this.finish();
            throw e;
        }
    }

    private void tick() {
        if (!this.player.isOnline() || this.player.isDead() || this.location.getWorld() != this.player.getWorld()
                || !MataraListener.canReturnWater(this.player)) {
            this.finish();
            return;
        }

        if (!this.started) {
            // Başlangıç koşulu olay anında kontrol edildi; burada sadece suyu gösteriyoruz.
            this.started = true;
            final Block startBlock = this.location.getBlock();
            if (ElementalAbility.isTransparent(this.player, startBlock) && !startBlock.isLiquid()) {
                this.block = new TempBlock(startBlock, Material.WATER);
            }
            return;
        }

        final Location eye = this.player.getEyeLocation();
        final Vector direction = GeneralMethods.getDirection(this.location, eye).normalize();
        this.location = this.location.clone().add(direction);

        if (this.block != null && this.location.getBlock().equals(this.block.getLocation().getBlock())) {
            return;
        }

        if (this.location.distanceSquared(eye) > RANGE * RANGE) {
            this.finish();
            return;
        }
        if (this.location.distanceSquared(eye) <= 1.5 * 1.5) {
            this.items.refund(this.player);
            this.finish();
            return;
        }

        final Block next = this.location.getBlock();
        if (ElementalAbility.isTransparent(this.player, next) && !next.isLiquid()) {
            if (this.block != null) {
                this.block.revertBlock();
            }
            this.block = new TempBlock(next, Material.WATER);
        } else if (ElementalAbility.isTransparent(this.player, next)) {
            next.getWorld().spawnParticle(Particle.BUBBLE, next.getLocation().add(0.5, 0.5, 0.5), 5, 0.3, 0.3, 0.3);
        } else {
            this.finish();
        }
    }

    /** Görevi durdurur ve geçici su bloğunu geri alır. Birden çok çağrı güvenlidir. */
    public void finish() {
        if (this.finished) {
            return;
        }
        this.finished = true;
        if (this.block != null) {
            this.block.revertBlock();
            this.block = null;
        }
        this.onFinish.accept(this);
        try {
            this.cancel();
        } catch (final IllegalStateException ignored) {
            // Henüz zamanlanmamış görev; sorun değil.
        }
    }
}
