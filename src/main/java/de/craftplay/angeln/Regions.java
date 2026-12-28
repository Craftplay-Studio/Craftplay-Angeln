package de.craftplay.angeln;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Zugriff auf WorldGuard-Regionen. Namen sind {@code region} oder {@code welt:region}, in Kleinbuchstaben. */
public final class Regions {
    public boolean available() {
        return Bukkit.getPluginManager().isPluginEnabled("WorldGuard");
    }

    /** Liegt der Ort in einer dieser Regionen? */
    public boolean contains(Set<String> names, Location place) {
        return !names.isEmpty() && available() && Access.contains(names, place);
    }

    /** Namen, zu denen es in keiner geladenen Welt eine Region gibt. */
    public List<String> missing(Set<String> names) {
        if (!available()) return List.copyOf(names);
        return names.stream().filter(name -> Bukkit.getWorlds().stream().noneMatch(world -> Access.exists(name, world))).sorted().toList();
    }

    private static boolean matches(Set<String> names, World world, String region) {
        String id = region.toLowerCase(Locale.ROOT);
        return names.contains(id) || names.contains(world.getName().toLowerCase(Locale.ROOT) + ":" + id);
    }

    /** Eigene Klasse, damit das Plugin auch ohne WorldGuard lädt. */
    private static final class Access {
        static boolean contains(Set<String> names, Location place) {
            for (ProtectedRegion region : WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery()
                    .getApplicableRegions(BukkitAdapter.adapt(place))) {
                if (matches(names, place.getWorld(), region.getId())) return true;
            }
            return false;
        }

        static boolean exists(String name, World world) {
            RegionManager manager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(BukkitAdapter.adapt(world));
            return manager != null && manager.getRegions().keySet().stream().anyMatch(id -> matches(Set.of(name), world, id));
        }
    }
}
