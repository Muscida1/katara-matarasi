package tr.diyojen.matara;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.Crafter;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.ElementalAbility;
import com.projectkorra.projectkorra.event.AbilityEndEvent;
import com.projectkorra.projectkorra.event.AbilityStartEvent;
import com.projectkorra.projectkorra.util.TempBlock;
import com.projectkorra.projectkorra.waterbending.util.WaterReturn;

public final class MataraListener implements Listener {

    private static final String HEALING_WATERS = "com.projectkorra.projectkorra.waterbending.healing.HealingWaters";
    private static final String WATER_RETURN = "com.projectkorra.projectkorra.waterbending.util.WaterReturn";
    private static final StackWalker WALKER = StackWalker.getInstance();

    private final KataraMatarasiPlugin plugin;
    private final MataraItem items;
    private final MataraState state;
    private final Set<MataraReturnTask> tasks = new HashSet<>();
    private final Map<UUID, Long> lastRefill = new HashMap<>();

    public MataraListener(final KataraMatarasiPlugin plugin, final MataraItem items, final MataraState state) {
        this.plugin = plugin;
        this.items = items;
        this.state = state;
    }

    // ---------------------------------------------------------------
    // Su dönüşü: PK suyu geri göndermeye başladığında, dönüşü başlatan
    // yeteneğin mataradan aldığı ve henüz dönmemiş suyu (borç) varsa dönüşü
    // biz devralırız ve su mataraya akar. Borç yoksa su matarayla ilgisizdir
    // (göl, bitki, normal şişe, Torrent dalgası...); PK kendi bildiği gibi
    // devam eder.
    // ---------------------------------------------------------------
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAbilityStart(final AbilityStartEvent event) {
        if (!(event.getAbility() instanceof WaterReturn)) {
            return;
        }
        final WaterReturn waterReturn = (WaterReturn) event.getAbility();
        final Player player = waterReturn.getPlayer();
        final Location start = waterReturn.getLocation();
        if (player == null || start == null) {
            return;
        }
        final String source = returnSource();
        if (source == null || !this.state.takeDebt(player.getUniqueId(), source)) {
            // Matarayla ilgisiz dönüş. PK bir oyuncuya aynı anda tek dönüş izin
            // verir; mataraya akan su da "dönüş" sayılır, bu yüzden aynı kuralı
            // uygularız (aksi halde aynı yetenekten gelen ikinci dönüş boş cam
            // şişeyi bedavaya doldururdu).
            if (this.hasActiveReturn(player)) {
                event.setCancelled(true);
            }
            return;
        }

        event.setCancelled(true);
        if (!canReturnWater(player)) {
            return; // PK de bu durumda suyu döndürmez; su kaybolur.
        }
        // PK WaterReturn ile aynı başlangıç koşulu, olay anında.
        final Block startBlock = start.getBlock();
        if (!ElementalAbility.isTransparent(player, startBlock)
                || !((TempBlock.isTempBlock(startBlock) && startBlock.isLiquid()) || !startBlock.isLiquid())) {
            return; // Su kaybolur.
        }
        final MataraReturnTask task = new MataraReturnTask(player, start, this.items, this.tasks::remove);
        this.tasks.add(task);
        task.runTaskTimer(this.plugin, 1L, 1L); // Bir tick sonra suyu göstermeye başla.
    }

    private boolean hasActiveReturn(final Player player) {
        for (final MataraReturnTask task : this.tasks) {
            if (task.player().getUniqueId().equals(player.getUniqueId())) {
                return true;
            }
        }
        return false;
    }

    /** Çağrı yığınında new WaterReturn(...) diyen yeteneğin sınıfı. */
    private static String returnSource() {
        return WALKER.walk(frames -> {
            boolean takeNext = false;
            for (final StackWalker.StackFrame f : (Iterable<StackWalker.StackFrame>) frames.limit(64)::iterator) {
                if (takeNext) {
                    return f.getClassName();
                }
                if (WATER_RETURN.equals(f.getClassName()) && "<init>".equals(f.getMethodName())) {
                    takeNext = true;
                }
            }
            return null;
        });
    }

    // ---------------------------------------------------------------
    // Yetenek bitişi:
    //  - Borçlu bir yetenek bittiğinde ve oyuncuda o yetenekten başka örnek
    //    kalmadığında kalan borç silinir (o su kaybolmuştur).
    //  - HealingWaters: şarjlı bir örnek bittiğinde PK suyu boş cam şişeye
    //    koymadıysa su mataraya geri döner.
    // ---------------------------------------------------------------
    @EventHandler(priority = EventPriority.MONITOR)
    public void onAbilityEnd(final AbilityEndEvent event) {
        final Ability ability = event.getAbility();
        final Player player = ability.getPlayer();
        final String cls = ability.getClass().getName();

        if (HEALING_WATERS.equals(cls)) {
            final boolean filledGlass = this.state.isHealFilled();
            this.state.setHealFilled(false);
            if (player != null && isCharged(ability) && this.state.takeHealPending(player.getUniqueId()) && !filledGlass) {
                this.items.refund(player);
            }
            return;
        }

        if (this.state.debtorsOf(cls).isEmpty()) {
            return;
        }
        // PK dönüşleri yetenek biterken aynı çağrıda başlar; bir tick sonra
        // hâlâ duran borç kaybolmuş sudur.
        final UUID owner = player == null ? null : player.getUniqueId();
        new BukkitRunnable() {
            @Override
            public void run() {
                for (final UUID id : MataraListener.this.state.debtorsOf(cls)) {
                    final Player p = Bukkit.getPlayer(id);
                    // Biten yeteneğin sahibi: koşulsuz sil. Diğerleri (su başkasına
                    // yönlendirilmiş olabilir): o gruptan aktif yeteneği yoksa sil.
                    if (id.equals(owner) || p == null || !stillActive(p, cls)) {
                        MataraListener.this.state.clearDebt(id, cls);
                    }
                }
            }
        }.runTaskLater(this.plugin, 1L);
    }

    private static boolean stillActive(final Player player, final String abilityClass) {
        for (final String name : MataraState.classesOf(MataraState.group(abilityClass))) {
            try {
                final Class<?> c = Class.forName(name, false, WaterReturn.class.getClassLoader());
                if (CoreAbility.class.isAssignableFrom(c) && CoreAbility.hasAbility(player, c.asSubclass(CoreAbility.class))) {
                    return true;
                }
            } catch (final ClassNotFoundException ignored) {
                // Bilinmeyen sınıf: aktif sayma.
            }
        }
        return false;
    }

    private static boolean isCharged(final Ability ability) {
        try {
            return ability.getClass().getField("charged").getBoolean(ability);
        } catch (final ReflectiveOperationException e) {
            return true;
        }
    }

    // ---------------------------------------------------------------
    // Doldurma: matara eldeyken su kaynağına sağ tık.
    // RIGHT_CLICK_AIR olayları varsayılan olarak iptal gelir, bu yüzden
    // ignoreCancelled kullanmıyoruz.
    // ---------------------------------------------------------------
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(final PlayerInteractEvent event) {
        final Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        final ItemStack item = event.getItem();
        if (!this.items.isMatara(item)) {
            return;
        }
        final Player player = event.getPlayer();
        final Block target = player.getTargetBlockExact(5, FluidCollisionMode.SOURCE_ONLY);
        if (target == null || target.getType() != Material.WATER || TempBlock.isTempBlock(target)) {
            return; // Bükülen su (geçici blok) kaynak sayılmaz.
        }
        if (GeneralMethods.isRegionProtectedFromBuild(player, target.getLocation())) {
            return; // Korunan bölgedeki sudan doldurulamaz.
        }

        final long now = System.currentTimeMillis();
        final Long last = this.lastRefill.get(player.getUniqueId());
        if (last != null && now - last < 300) {
            return; // Ana el + sol el çift olayını yut.
        }
        this.lastRefill.put(player.getUniqueId(), now);

        if (!isWaterbender(player)) {
            player.sendActionBar("§cBu matarayı yalnızca su bükücüler kullanabilir.");
            return;
        }
        // İki eldeki dolu olmayan mataraları birlikte doldur.
        final ItemStack main = player.getInventory().getItemInMainHand();
        final ItemStack off = player.getInventory().getItemInOffHand();
        boolean filled = false;
        if (this.items.isMatara(main) && this.items.getCharge(main) < this.items.capacity()) {
            this.items.setCharge(main, this.items.capacity());
            player.getInventory().setItemInMainHand(main);
            filled = true;
        }
        if (this.items.isMatara(off) && this.items.getCharge(off) < this.items.capacity()) {
            this.items.setCharge(off, this.items.capacity());
            player.getInventory().setItemInOffHand(off);
            filled = true;
        }
        if (!filled) {
            player.sendActionBar("§3Matara zaten dolu " + this.items.bar(this.items.capacity()));
            return;
        }
        event.setCancelled(true);
        player.playSound(player.getLocation(), Sound.ITEM_BOTTLE_FILL, 1f, 1f);
        target.getWorld().spawnParticle(Particle.SPLASH, target.getLocation().add(0.5, 1.0, 0.5), 12, 0.3, 0.1, 0.3);
        player.sendActionBar("§3Matara dolduruldu " + this.items.bar(this.items.capacity()));
    }

    // Matara, prizmarin parçası yerine tariflerde kullanılamaz.
    @EventHandler
    public void onPrepareCraft(final PrepareItemCraftEvent event) {
        for (final ItemStack stack : event.getInventory().getMatrix()) {
            if (this.items.isMatara(stack)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onQuit(final PlayerQuitEvent event) {
        final UUID id = event.getPlayer().getUniqueId();
        this.lastRefill.remove(id);
        this.state.forget(id);
        for (final MataraReturnTask task : new ArrayList<>(this.tasks)) {
            if (task.player().getUniqueId().equals(id)) {
                task.finish(); // Uçuştaki su kaybolur.
            }
        }
    }

    // "Kırılmaz": yere düşen matara ateş, lav, kaktüs, patlama vb. ile yok olmaz.
    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(final EntityDamageEvent event) {
        if (event.getEntity() instanceof Item && this.items.isMatara(((Item) event.getEntity()).getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemCombust(final EntityCombustEvent event) {
        if (event.getEntity() instanceof Item && this.items.isMatara(((Item) event.getEntity()).getItemStack())) {
            event.setCancelled(true);
        }
    }

    // Crafter bloğu da matarayı prizmarin parçası gibi harcayamaz.
    @EventHandler(ignoreCancelled = true)
    public void onCrafter(final CrafterCraftEvent event) {
        if (!(event.getBlock().getState() instanceof Crafter)) {
            return;
        }
        for (final ItemStack stack : ((Crafter) event.getBlock().getState()).getInventory().getContents()) {
            if (this.items.isMatara(stack)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    /** PK'nin Bottlebending için yaptığı bükme izni kontrolü (chi engeli, bükme kapalı vb.). */
    public static boolean canReturnWater(final Player player) {
        final BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
        final CoreAbility ability = CoreAbility.getAbility(WaterReturn.class);
        if (bPlayer == null) {
            return false;
        }
        return ability == null || bPlayer.canBendIgnoreBindsCooldowns(ability);
    }

    public static boolean isWaterbender(final Player player) {
        final BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
        return bPlayer != null && bPlayer.hasElement(Element.WATER);
    }

    public void shutdown() {
        for (final MataraReturnTask task : new ArrayList<>(this.tasks)) {
            task.finish();
        }
        this.tasks.clear();
        this.state.clear();
    }
}
