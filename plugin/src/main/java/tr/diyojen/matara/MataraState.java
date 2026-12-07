package tr.diyojen.matara;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Oyuncu başına matara durumu.
 *
 * Borç: Mataradan çıkıp henüz dönmemiş su, onu harcayan yeteneğe bağlı
 * tutulur (oyuncu + yetenek grubu). Bir WaterReturn ancak aynı yeteneğin
 * borcu varsa mataraya döner; yetenek bittiğinde kalan borç silinir.
 * Böylece kaybolan su başka bir yeteneğin (göl, bitki, Torrent dalgası,
 * fırlatılamayan Surge...) dönüşüyle sonradan geri kazanılamaz.
 *
 * HealingWaters: şarjlı örnek sayısı ve bitişte cam şişe doldurulup
 * doldurulmadığı (bkz. MataraListener#onAbilityEnd).
 */
public final class MataraState {

    private static final String PK = "com.projectkorra.projectkorra.waterbending.";
    private static final String SURGE_WALL = PK + "SurgeWall";
    private static final String SURGE_WAVE = PK + "SurgeWave";

    private final Map<UUID, Map<String, Integer>> debt = new HashMap<>();
    private final Map<UUID, Integer> healPending = new HashMap<>();
    private boolean healFilled;

    /** Aynı suyu birden çok sınıfın paylaştığı yetenekler tek grup sayılır. */
    public static String group(final String className) {
        // İç/anonim sınıflar (Foo$1) dış sınıfla aynı yetenek sayılır.
        final int inner = className.indexOf('$');
        final String outer = inner < 0 ? className : className.substring(0, inner);
        if (SURGE_WALL.equals(outer) || SURGE_WAVE.equals(outer)) {
            return "Surge";
        }
        return outer;
    }

    /** Grubun PK'deki yetenek sınıfları (yetenek hâlâ aktif mi kontrolü için). */
    public static String[] classesOf(final String group) {
        if ("Surge".equals(group)) {
            return new String[] { SURGE_WALL, SURGE_WAVE };
        }
        return new String[] { group };
    }

    public void addDebt(final UUID id, final String abilityClass) {
        this.debt.computeIfAbsent(id, k -> new HashMap<>()).merge(group(abilityClass), 1, Integer::sum);
    }

    /** Bu yeteneğin borcu varsa 1 azaltır ve true döner. */
    public boolean takeDebt(final UUID id, final String abilityClass) {
        final Map<String, Integer> map = this.debt.get(id);
        if (map == null) {
            return false;
        }
        final String group = group(abilityClass);
        final Integer value = map.get(group);
        if (value == null || value <= 0) {
            return false;
        }
        if (value == 1) {
            map.remove(group);
            if (map.isEmpty()) {
                this.debt.remove(id);
            }
        } else {
            map.put(group, value - 1);
        }
        return true;
    }

    public boolean hasDebt(final UUID id, final String abilityClass) {
        final Map<String, Integer> map = this.debt.get(id);
        return map != null && map.containsKey(group(abilityClass));
    }

    public void clearDebt(final UUID id, final String abilityClass) {
        final Map<String, Integer> map = this.debt.get(id);
        if (map != null) {
            map.remove(group(abilityClass));
            if (map.isEmpty()) {
                this.debt.remove(id);
            }
        }
    }

    /** Bu yetenek grubunda borcu olan oyuncular. */
    public java.util.List<UUID> debtorsOf(final String abilityClass) {
        final String group = group(abilityClass);
        final java.util.List<UUID> out = new java.util.ArrayList<>();
        for (final Map.Entry<UUID, Map<String, Integer>> e : this.debt.entrySet()) {
            if (e.getValue().containsKey(group)) {
                out.add(e.getKey());
            }
        }
        return out;
    }

    public void addHealPending(final UUID id) {
        this.healPending.merge(id, 1, Integer::sum);
    }

    public boolean takeHealPending(final UUID id) {
        final Integer value = this.healPending.get(id);
        if (value == null || value <= 0) {
            return false;
        }
        if (value == 1) {
            this.healPending.remove(id);
        } else {
            this.healPending.put(id, value - 1);
        }
        return true;
    }

    public void setHealFilled(final boolean value) {
        this.healFilled = value;
    }

    public boolean isHealFilled() {
        return this.healFilled;
    }

    public void forget(final UUID id) {
        this.debt.remove(id);
        this.healPending.remove(id);
    }

    public void clear() {
        this.debt.clear();
        this.healPending.clear();
        this.healFilled = false;
    }
}
