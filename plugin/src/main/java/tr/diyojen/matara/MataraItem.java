package tr.diyojen.matara;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Kataranın Su Matarası item'ının oluşturulması, tanınması ve su sayacı.
 * Su miktarı item'ın PersistentDataContainer'ında tutulur.
 */
public final class MataraItem {

    public static final Material BASE = Material.PRISMARINE_SHARD;
    public static final NamespacedKey MODEL_DOLU = new NamespacedKey("diyojen", "katara_matarasi");
    public static final NamespacedKey MODEL_BOS = new NamespacedKey("diyojen", "katara_matarasi_bos");
    public static final NamespacedKey MODEL_BEL = new NamespacedKey("diyojen", "katara_matarasi_bel");

    private final NamespacedKey chargeKey;
    private final int capacity;

    public MataraItem(final KataraMatarasiPlugin plugin, final int capacity) {
        this.chargeKey = new NamespacedKey(plugin, "su");
        this.capacity = capacity;
    }

    public int capacity() {
        return this.capacity;
    }

    public ItemStack create(final int charge) {
        final ItemStack item = new ItemStack(BASE);
        final ItemMeta meta = item.getItemMeta();
        meta.setItemName("§bKatara'nın Su Matarası");
        meta.setUnbreakable(true);
        meta.setMaxStackSize(1);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        item.setItemMeta(meta);
        this.setCharge(item, charge);
        return item;
    }

    /** Beldeki kozmetik görüntü için 3D bel modeli (matara sayılmaz). */
    public ItemStack beltModel() {
        final ItemStack item = new ItemStack(BASE);
        final ItemMeta meta = item.getItemMeta();
        meta.setItemModel(MODEL_BEL);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isMatara(final ItemStack item) {
        if (item == null || item.getType() != BASE || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().get(this.chargeKey, PersistentDataType.INTEGER) != null;
    }

    public int getCharge(final ItemStack item) {
        if (!this.isMatara(item)) {
            return 0;
        }
        final Integer value = item.getItemMeta().getPersistentDataContainer().get(this.chargeKey, PersistentDataType.INTEGER);
        return value == null ? 0 : Math.max(0, Math.min(this.capacity, value));
    }

    /** Sayaç ve açıklamayı günceller. Item'ı envantere geri yazmak çağıranın işidir. */
    public void setCharge(final ItemStack item, final int charge) {
        final int value = Math.max(0, Math.min(this.capacity, charge));
        final ItemMeta meta = item.getItemMeta();
        final PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(this.chargeKey, PersistentDataType.INTEGER, value);
        meta.setLore(this.lore(value));
        meta.setItemModel(value > 0 ? MODEL_DOLU : MODEL_BOS);
        item.setItemMeta(meta);
    }

    /**
     * Envanterdeki etkin matara: önce ana envanter (0-35) sırasıyla, sonra sol el (40).
     * Envanterde birden fazla matara olsa da yalnızca bu çalışır.
     */
    public int activeSlot(final PlayerInventory inventory) {
        for (int i = 0; i < 36; i++) {
            if (this.isMatara(inventory.getItem(i))) {
                return i;
            }
        }
        return this.isMatara(inventory.getItem(40)) ? 40 : -1;
    }

    /** Etkin mataraya 1 şişe su geri koyar. Matara yoksa ya da doluysa su kaybolur. */
    public boolean refund(final Player player) {
        final PlayerInventory inventory = player.getInventory();
        final int slot = this.activeSlot(inventory);
        if (slot < 0) {
            return false;
        }
        final ItemStack stack = inventory.getItem(slot);
        final int charge = this.getCharge(stack);
        if (charge >= this.capacity) {
            return false;
        }
        this.setCharge(stack, charge + 1);
        inventory.setItem(slot, stack);
        this.feedback(player, charge + 1);
        return true;
    }

    private void feedback(final Player player, final int charge) {
        player.playSound(player.getLocation(), Sound.ITEM_BOTTLE_FILL, 0.6f, 1.2f);
        player.sendActionBar("§3Matara " + this.bar(charge));
    }

    public String bar(final int charge) {
        final StringBuilder sb = new StringBuilder("§b");
        for (int i = 0; i < this.capacity; i++) {
            if (i == charge) {
                sb.append("§8");
            }
            sb.append('▮');
        }
        return sb.append(" §f").append(charge).append("§7/").append(this.capacity).toString();
    }

    private List<String> lore(final int charge) {
        final List<String> lore = new ArrayList<>();
        lore.add("§7Su: " + this.bar(charge));
        lore.add("");
        lore.add("§7Envanterindeyken su bükme yetenekleri");
        lore.add("§7şişe yerine önce matarayı kullanır.");
        lore.add("§7Belinde göstermek için: §f/matara göster");
        lore.add("§7Doldurmak için su kaynağına sağ tıkla.");
        lore.add("");
        lore.add("§3Yalnızca su bükücüler kullanabilir.");
        return lore;
    }
}
