package com.dravorax.specialtoolsdx;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/** Keep Paper types out of JVM signatures so Spigot can load the same jar. */
final class Threads {
    private final Plugin plugin;
    private final Method scheduler, execute, owns;

    Threads(Plugin plugin) throws ReflectiveOperationException {
        this.plugin = plugin;
        Method getter;
        try {
            getter = Entity.class.getMethod("getScheduler");
        } catch (NoSuchMethodException absent) {
            // A regionized server must never silently fall back to Bukkit tasks.
            try {
                Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
                throw absent;
            } catch (ClassNotFoundException classic) {
                scheduler = execute = owns = null;
                return;
            }
        }
        scheduler = getter;
        execute = getter.getReturnType().getMethod("execute", Plugin.class, Runnable.class, Runnable.class, long.class);
        owns = Bukkit.class.getMethod("isOwnedByCurrentRegion", World.class, int.class, int.class);
    }

    boolean next(Player player, Runnable action, Runnable retired) {
        if (!plugin.isEnabled()) return false;
        if (scheduler == null) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) action.run();
                else if (retired != null) retired.run();
            });
            return true;
        }
        try {
            return (boolean) execute.invoke(scheduler.invoke(player), plugin, action, retired, 1L);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Player task failed", error);
        }
    }

    boolean readable(World world, Pattern.Pos pos) {
        int cx = pos.x() >> 4, cz = pos.z() >> 4;
        try {
            return (owns == null || (boolean) owns.invoke(null, world, cx, cz))
                    && pos.y() >= world.getMinHeight() && pos.y() < world.getMaxHeight()
                    && world.isChunkLoaded(cx, cz);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot verify region ownership", error);
        }
    }

    String label() { return scheduler == null ? "Bukkit scheduler" : "entity scheduler with region checks"; }
}
