package com.dravorax.specialtoolsdx;

import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class Tools {
    enum Tier {
        IRON("&f", "Iron"), DIAMOND("&b", "Diamond"), NETHERITE("&d", "Netherite");
        final String color, title;
        Tier(String color, String title) { this.color = color; this.title = title; }
    }

    enum Kind {
        PICKAXE("3×3 • Mine stone and ores"),
        AXE("Timber • Fell a tree from its base"),
        SHOVEL("3×3 • Clear soil, sand and gravel");
        final String power;
        Kind(String power) { this.power = power; }
        String id() { return name().toLowerCase(Locale.ROOT); }
        Material material(Tier tier) { return Material.valueOf(tier.name() + "_" + name()); }
    }

    record Mark(Kind kind, Tier tier, String serial, long until) {
        boolean active() { return Lifetime.active(until, System.currentTimeMillis()); }
    }

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM uuuu HH:mm:ss 'UTC'", Locale.ENGLISH)
            .withZone(ZoneOffset.UTC);
    private final NamespacedKey identity, expires;

    Tools(Plugin plugin) {
        identity = new NamespacedKey(plugin, "identity");
        expires = new NamespacedKey(plugin, "expires");
    }

    static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    static String expiry(long end) {
        if (end == 0) return "&aPermanent";
        return Lifetime.active(end, System.currentTimeMillis()) ? "&eUntil " + DATE.format(Instant.ofEpochMilli(end))
                : "&cExpired &8• &7Standard tool";
    }

    ItemStack create(Kind kind, Tier tier, long end, Rules rules, boolean preview) {
        ItemStack stack = new ItemStack(kind.material(tier));
        ItemMeta meta = Objects.requireNonNull(stack.getItemMeta());
        meta.setDisplayName(color(tier.color + rules.titles().get(kind)));
        meta.setLore(List.of(color("&8SPECIAL TOOLS &7/ " + tier.color + tier.title),
                "", color("&f" + kind.power), color("&7Sneak to break a single block."),
                "", color(preview ? "&aClick to claim this tool" : "&7Power  " + expiry(end))));
        if (rules.efficiency() > 0) meta.addEnchant(Enchantment.EFFICIENCY, rules.efficiency(), false);
        if (rules.unbreaking() > 0) meta.addEnchant(Enchantment.UNBREAKING, rules.unbreaking(), false);
        if (rules.mending() > 0) meta.addEnchant(Enchantment.MENDING, rules.mending(), false);
        if (!preview) {
            var data = meta.getPersistentDataContainer();
            data.set(identity, PersistentDataType.STRING, kind.name() + ":" + tier.name() + ":" + UUID.randomUUID());
            data.set(expires, PersistentDataType.LONG, end);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    Mark read(ItemStack stack) {
        if (!stack.hasItemMeta()) return null;
        var data = stack.getItemMeta().getPersistentDataContainer();
        String id = data.get(identity, PersistentDataType.STRING);
        Long end = data.get(expires, PersistentDataType.LONG);
        if (id == null || end == null || end < 0) return null;
        String[] parts = id.split(":", 3);
        if (parts.length != 3 || parts[2].length() != 36) return null;
        try {
            Kind kind = Kind.valueOf(parts[0]);
            Tier tier = Tier.valueOf(parts[1]);
            return stack.getType() == kind.material(tier) ? new Mark(kind, tier, parts[2], end) : null;
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    static boolean worn(ItemStack stack) {
        if (!(stack.getItemMeta() instanceof Damageable meta) || meta.isUnbreakable()) return false;
        int max = meta.hasMaxDamage() ? meta.getMaxDamage() : stack.getType().getMaxDurability();
        return meta.getDamage() >= max - 1;
    }
}
