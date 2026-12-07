package tr.diyojen.matara;

import org.bukkit.Sound;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import com.projectkorra.projectkorra.versions.IBottleFinder;

/**
 * ProjectKorra'nın WaterReturn.BOTTLE_FINDER alanının yerine konan sarmalayıcı.
 *
 * PK şişeyi iki yoldan arar:
 *  - WaterReturn.hasWaterBottle(): yalnızca "şişe var mı" diye bakar (index >= 0).
 *  - WaterReturn.emptyWaterBottle(): bulunan slottaki şişeyi boş şişeye çevirir.
 *
 * Envanterdeki etkin matarada (bkz. MataraItem#activeSlot) su varsa:
 *  - hasWaterBottle için mataranın slotunu döndürür: matara öncelikli,
 *  - emptyWaterBottle için matarayı 1 azaltır, borcu suyu harcayan yeteneğe
 *    yazar ve -1 döndürür;
 *    böylece PK envantere dokunmaz ve matara cam şişeye dönüşmez.
 * Çağıran tanınmıyorsa ya da matara yoksa/boşsa her şey PK'nin orijinal
 * bulucusuna devredilir (güvenli varsayılan).
 */
public final class MataraBottleFinder implements IBottleFinder {

    private static final String WATER_RETURN = "com.projectkorra.projectkorra.waterbending.util.WaterReturn";
    private static final String HEALING_WATERS = "com.projectkorra.projectkorra.waterbending.healing.HealingWaters";
    private static final StackWalker WALKER = StackWalker.getInstance();

    private final IBottleFinder original;
    private final MataraItem items;
    private final MataraState state;
    private volatile boolean active = true;

    public MataraBottleFinder(final IBottleFinder original, final MataraItem items, final MataraState state) {
        this.original = original;
        this.items = items;
        this.state = state;
    }

    public IBottleFinder original() {
        return this.original;
    }

    /** Eklenti kapanınca çağrılır; JIT alanı sabitlemiş olabileceği için kendimizi pasifleştiririz. */
    public void deactivate() {
        this.active = false;
    }

    @Override
    public int findWaterBottle(final PlayerInventory inventory) {
        if (this.active) {
            final HumanEntity holder = inventory.getHolder();
            if (holder instanceof Player) {
                final int slot = this.items.activeSlot(inventory);
                if (slot >= 0) {
                    final ItemStack matara = inventory.getItem(slot);
                    final int charge = this.items.getCharge(matara);
                    if (charge > 0) {
                        final CallInfo call = caller();
                        if (call.kind == Caller.EMPTY_HEALING) {
                            this.consume((Player) holder, inventory, slot, matara, charge);
                            this.state.addHealPending(holder.getUniqueId());
                            return -1;
                        }
                        if (call.kind == Caller.EMPTY) {
                            this.consume((Player) holder, inventory, slot, matara, charge);
                            if (call.ability != null) {
                                this.state.addDebt(holder.getUniqueId(), call.ability);
                            }
                            return -1;
                        }
                        if (call.kind == Caller.CHECK) {
                            return slot;
                        }
                    }
                }
            }
        }
        return this.original.findWaterBottle(inventory);
    }

    @Override
    public ItemStack createWaterBottle() {
        // HealingWaters bitişte suyu bir cam şişeye koyduysa bunu işaretle.
        if (this.active && calledFromHealing()) {
            this.state.setHealFilled(true);
        }
        return this.original.createWaterBottle();
    }

    private void consume(final Player player, final PlayerInventory inventory, final int slot, final ItemStack matara,
            final int charge) {
        this.items.setCharge(matara, charge - 1);
        inventory.setItem(slot, matara);
        player.playSound(player.getLocation(), Sound.ITEM_BOTTLE_EMPTY, 0.6f, 1.3f);
        player.sendActionBar("§3Matara " + this.items.bar(charge - 1));
    }

    private enum Caller { CHECK, EMPTY, EMPTY_HEALING, OTHER }

    private static final class CallInfo {
        final Caller kind;
        /** emptyWaterBottle'ı çağıran yeteneğin sınıf adı (borç bu yeteneğe yazılır). */
        final String ability;

        CallInfo(final Caller kind, final String ability) {
            this.kind = kind;
            this.ability = ability;
        }
    }

    private static CallInfo caller() {
        return WALKER.walk(frames -> {
            boolean empty = false;
            boolean check = false;
            boolean healing = false;
            boolean takeNext = false;
            String ability = null;
            for (final StackWalker.StackFrame f : (Iterable<StackWalker.StackFrame>) frames.limit(12)::iterator) {
                final String cls = f.getClassName();
                if (takeNext) {
                    ability = cls;
                    takeNext = false;
                }
                if (WATER_RETURN.equals(cls)) {
                    if ("emptyWaterBottle".equals(f.getMethodName())) {
                        empty = true;
                        takeNext = true;
                    } else if ("hasWaterBottle".equals(f.getMethodName())) {
                        check = true;
                    }
                } else if (HEALING_WATERS.equals(cls)) {
                    healing = true;
                }
            }
            if (empty) {
                return new CallInfo(healing ? Caller.EMPTY_HEALING : Caller.EMPTY, ability);
            }
            return new CallInfo(check ? Caller.CHECK : Caller.OTHER, null);
        });
    }

    private static boolean calledFromHealing() {
        return WALKER.walk(frames -> frames.limit(10).anyMatch(f -> HEALING_WATERS.equals(f.getClassName())));
    }
}
