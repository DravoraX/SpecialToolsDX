package com.dravorax.specialtoolsdx;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.*;

record Rules(Tools.Tier tier, long lifetime, Set<String> disabled, Set<Material> excluded,
             int batch, int logLimit, boolean spare, boolean sound, Map<Tools.Kind, String> titles,
             int efficiency, int unbreaking, int mending) {

    static Rules read(File file) throws Exception {
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.load(file);
        Set<Material> excluded = EnumSet.noneOf(Material.class);
        for (String id : strings(cfg, "excluded-blocks")) {
            Material material = Material.getMaterial(id.toUpperCase(Locale.ROOT));
            if (material == null || !material.isBlock()) throw new IllegalArgumentException("Unknown block " + id);
            excluded.add(material);
        }
        Map<Tools.Kind, String> names = new EnumMap<>(Tools.Kind.class);
        for (Tools.Kind kind : Tools.Kind.values()) names.put(kind, string(cfg, "names." + kind.id()));
        return new Rules(Tools.Tier.valueOf(string(cfg, "default-tier").toUpperCase(Locale.ROOT)),
                Lifetime.parse(string(cfg, "default-duration")), Set.copyOf(strings(cfg, "disabled-worlds")),
                Set.copyOf(excluded), number(cfg, "blocks-per-tick", 1, 16),
                number(cfg, "max-tree-logs", 3, 256), bool(cfg, "save-last-durability"),
                bool(cfg, "sound"), Map.copyOf(names), number(cfg, "enchantments.efficiency", 0, 5),
                number(cfg, "enchantments.unbreaking", 0, 3), number(cfg, "enchantments.mending", 0, 1));
    }

    private static int number(YamlConfiguration cfg, String path, int min, int max) {
        int n = cfg.getInt(path);
        if (!cfg.isInt(path) || n < min || n > max)
            throw new IllegalArgumentException(path + " must be an integer from " + min + " to " + max);
        return n;
    }

    private static List<String> strings(YamlConfiguration cfg, String path) {
        if (!cfg.isList(path) || cfg.getList(path).stream().anyMatch(v -> !(v instanceof String)))
            throw new IllegalArgumentException(path + " must be a list of names");
        return cfg.getStringList(path);
    }

    private static String string(YamlConfiguration cfg, String path) {
        if (!cfg.isString(path) || cfg.getString(path).isBlank())
            throw new IllegalArgumentException("Missing text for " + path);
        return cfg.getString(path);
    }

    private static boolean bool(YamlConfiguration cfg, String path) {
        if (!cfg.isBoolean(path)) throw new IllegalArgumentException(path + " must be true or false");
        return cfg.getBoolean(path);
    }
}
