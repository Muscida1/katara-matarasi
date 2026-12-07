package tr.diyojen.matara;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import com.projectkorra.projectkorra.versions.IBottleFinder;
import com.projectkorra.projectkorra.waterbending.util.WaterReturn;

import sun.misc.Unsafe;

public final class KataraMatarasiPlugin extends JavaPlugin implements CommandExecutor, TabCompleter {

    private MataraItem items;
    private MataraListener listener;
    private MataraBelt belt;
    private NamespacedKey recipeKey;
    private IBottleFinder originalFinder;
    private MataraBottleFinder finder;

    @Override
    public void onEnable() {
        this.saveDefaultConfig();
        final int capacity = Math.max(1, this.getConfig().getInt("kapasite", 12));
        this.items = new MataraItem(this, capacity);
        final MataraState state = new MataraState();

        try {
            final IBottleFinder current = readFinder();
            this.originalFinder = current instanceof MataraBottleFinder ? ((MataraBottleFinder) current).original() : current;
            this.finder = new MataraBottleFinder(this.originalFinder, this.items, state);
            writeFinder(this.finder);
        } catch (final Throwable t) {
            this.getLogger().log(Level.SEVERE, "ProjectKorra şişe bulucusu değiştirilemedi; eklenti devre dışı.", t);
            this.originalFinder = null;
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        this.listener = new MataraListener(this, this.items, state);
        Bukkit.getPluginManager().registerEvents(this.listener, this);
        this.registerRecipe();

        this.belt = new MataraBelt(this, this.items, detectSender());
        Bukkit.getPluginManager().registerEvents(this.belt, this);
        this.belt.runTaskTimer(this, 1L, 1L);
        this.getLogger().info("Bel görünümü: " + (this.belt.available()
                ? this.belt.senderName() + " ile etkin." : "kapalı (ProtocolLib veya PacketEvents bulunamadı)."));

        final PluginCommand command = this.getCommand("matara");
        if (command != null) {
            command.setExecutor(this);
            command.setTabCompleter(this);
        }
        this.getLogger().info("Kataranın Su Matarası hazır (kapasite " + capacity + ").");
    }

    @Override
    public void onDisable() {
        if (this.belt != null) {
            this.belt.shutdown();
        }
        if (this.listener != null) {
            this.listener.shutdown();
        }
        if (this.recipeKey != null) {
            Bukkit.removeRecipe(this.recipeKey);
        }
        if (this.finder != null) {
            this.finder.deactivate();
        }
        if (this.originalFinder != null) {
            try {
                writeFinder(this.originalFinder);
            } catch (final Throwable t) {
                this.getLogger().log(Level.WARNING, "Orijinal şişe bulucusu geri yüklenemedi.", t);
            }
        }
    }

    private PassengerSender detectSender() {
        if (Bukkit.getPluginManager().isPluginEnabled("ProtocolLib")) {
            try {
                return new ProtocolLibSender();
            } catch (final Throwable t) {
                this.getLogger().log(Level.WARNING, "ProtocolLib bulundu ama kullanılamadı.", t);
            }
        }
        if (Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            try {
                return new PacketEventsSender();
            } catch (final Throwable t) {
                this.getLogger().log(Level.WARNING, "PacketEvents bulundu ama kullanılamadı.", t);
            }
        }
        return null;
    }

    // -------- Tarif: içinde su şişesiyle craftlanır, 1 şişe dolu çıkar --------
    private void registerRecipe() {
        this.recipeKey = new NamespacedKey(this, "katara_matarasi");
        final ShapedRecipe recipe = new ShapedRecipe(this.recipeKey, this.items.create(1));
        recipe.shape("LSL", "LWL", "LLL");
        recipe.setIngredient('L', Material.LEATHER);
        recipe.setIngredient('S', Material.STRING);
        recipe.setIngredient('W', new RecipeChoice.ExactChoice(this.originalFinder.createWaterBottle()));
        Bukkit.addRecipe(recipe);
    }

    // -------- /matara ver <oyuncu> [su] --------
    @Override
    public boolean onCommand(final CommandSender sender, final Command command, final String label, final String[] args) {
        final String sub = args.length == 0 ? "" : args[0].toLowerCase(java.util.Locale.ROOT);
        final boolean admin = sender.hasPermission("diyojen.matara.admin");
        if (sub.equals("göster") || sub.equals("goster")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("§cBu komut oyun içinde kullanılır.");
                return true;
            }
            this.belt.show((Player) sender);
            return true;
        }
        if (sub.equals("gizle")) {
            if (sender instanceof Player) {
                this.belt.hide((Player) sender);
            }
            return true;
        }
        if (sub.equals("ayar") && admin) {
            if (args.length < 2) {
                sender.sendMessage("§3Kullanım: §f/" + label + " ayar <dikey|olcek|yumusatma> <değer> §7veya §f/" + label + " ayar cevir");
                return true;
            }
            try {
                final String result = this.belt.adjust(args[1].toLowerCase(java.util.Locale.ROOT), args.length >= 3 ? args[2].replace(',', '.') : "0");
                sender.sendMessage(result == null ? "§cBilinmeyen ayar: dikey, olcek, yumusatma, cevir" : "§3Bel ayarı: §f" + result);
            } catch (final NumberFormatException e) {
                sender.sendMessage("§cDeğer sayı olmalı.");
            }
            return true;
        }
        if (sub.equals("ver") && admin && args.length >= 2) {
            return this.give(sender, args);
        }
        sender.sendMessage("§3Kullanım: §f/" + label + " göster §7| §f/" + label + " gizle");
        if (admin) {
            sender.sendMessage("§3Yönetici: §f/" + label + " ver <oyuncu> [su] §7| §f/" + label + " ayar <dikey|olcek|yumusatma|cevir> [değer]");
        }
        return true;
    }

    private boolean give(final CommandSender sender, final String[] args) {
        final Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage("§cOyuncu bulunamadı: " + args[1]);
            return true;
        }
        int charge = this.items.capacity();
        if (args.length >= 3) {
            try {
                charge = Integer.parseInt(args[2]);
            } catch (final NumberFormatException e) {
                sender.sendMessage("§cSu miktarı sayı olmalı.");
                return true;
            }
        }
        final ItemStack matara = this.items.create(charge);
        for (final ItemStack left : target.getInventory().addItem(matara).values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), left);
        }
        sender.sendMessage("§3" + target.getName() + " §7oyuncusuna Katara'nın Su Matarası verildi.");
        return true;
    }

    @Override
    public List<String> onTabComplete(final CommandSender sender, final Command command, final String alias, final String[] args) {
        final List<String> out = new ArrayList<>();
        final boolean admin = sender.hasPermission("diyojen.matara.admin");
        if (args.length == 1) {
            out.add("göster");
            out.add("gizle");
            if (admin) {
                out.add("ver");
                out.add("ayar");
            }
        } else if (args.length == 2 && admin && args[0].equalsIgnoreCase("ver")) {
            for (final Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                    out.add(p.getName());
                }
            }
        } else if (args.length == 2 && admin && args[0].equalsIgnoreCase("ayar")) {
            out.add("dikey");
            out.add("olcek");
            out.add("yumusatma");
            out.add("cevir");
        } else if (args.length == 3 && admin && args[0].equalsIgnoreCase("ver")) {
            out.add(String.valueOf(this.items.capacity()));
        }
        return out;
    }

    // -------- WaterReturn.BOTTLE_FINDER (static final) alanı --------
    private static Field finderField() throws ReflectiveOperationException {
        final Field field = WaterReturn.class.getDeclaredField("BOTTLE_FINDER");
        field.setAccessible(true);
        return field;
    }

    private static IBottleFinder readFinder() throws ReflectiveOperationException {
        return (IBottleFinder) finderField().get(null);
    }

    private static void writeFinder(final IBottleFinder finder) throws ReflectiveOperationException {
        final Field field = finderField();
        final Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        final Unsafe unsafe = (Unsafe) unsafeField.get(null);
        final Object base = unsafe.staticFieldBase(field);
        final long offset = unsafe.staticFieldOffset(field);
        unsafe.putObjectVolatile(base, offset, finder);
        if (unsafe.getObjectVolatile(base, offset) != finder) {
            throw new IllegalStateException("BOTTLE_FINDER yazılamadı");
        }
    }
}
