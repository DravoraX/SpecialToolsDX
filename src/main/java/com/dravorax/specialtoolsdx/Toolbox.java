package com.dravorax.specialtoolsdx;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;

import java.util.*;

import static com.dravorax.specialtoolsdx.Tools.*;

final class Toolbox implements TabExecutor, Listener {
    private static final String GIVE = "specialtoolsdx.give", RELOAD = "specialtoolsdx.reload";
    private static final String USAGE = "&f/stdx give <player> <pickaxe|axe|shovel|kit> [tier] [duration]";
    private static final String DENIED = "&cYou don't have permission to do that.";
    private final SpecialToolsDX plugin;
    private final Tools tools;
    private final Threads threads;
    private final Mining mining;

    Toolbox(SpecialToolsDX plugin, Tools tools, Threads threads, Mining mining) {
        this.plugin = plugin;
        this.tools = tools;
        this.threads = threads;
        this.mining = mining;
    }

    private static void say(CommandSender to, String msg) {
        to.sendMessage(color("&b&lDX &8› &7" + msg));
    }

    private void reply(CommandSender to, String msg) {
        if (to instanceof Player p) threads.next(p, () -> say(p, msg), null);
        else say(to, msg);
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                if (!sender.hasPermission(RELOAD)) say(sender, DENIED);
                else {
                    try {
                        plugin.readConfig();
                        say(sender, "&aSettings reloaded.");
                    } catch (Exception error) {
                        plugin.getLogger().warning("Reload rejected: " + error.getMessage());
                        say(sender, "&cPrevious settings kept. " + error.getMessage());
                    }
                }
            }
            case "give" -> {
                if (!sender.hasPermission(GIVE)) say(sender, DENIED);
                else give(sender, args);
            }
            case "menu", "inspect", "mode" -> {
                if (!(sender instanceof Player p)) say(sender, "In-game only. " + USAGE);
                else if (sub.equals("menu") && !p.hasPermission(GIVE)) say(sender, DENIED);
                else threads.next(p, () -> playerCommand(p, sub, args), null);
            }
            default -> {
                say(sender, "&fSpecialToolsDX &8• &7Sneak for single blocks in Survival.");
                say(sender, "&f/stdx inspect &8• &f/stdx mode [single|area]");
                if (sender.hasPermission(GIVE)) {
                    say(sender, "&f/stdx menu &8• &7Iron, diamond and netherite");
                    say(sender, USAGE);
                }
                if (sender.hasPermission(RELOAD)) say(sender, "&f/stdx reload");
            }
        }
        return true;
    }

    private void playerCommand(Player p, String sub, String[] args) {
        switch (sub) {
            case "inspect" -> {
                Mark mark = tools.read(p.getInventory().getItemInMainHand());
                if (mark == null) say(p, "Hold a SpecialToolsDX tool in your main hand.");
                else {
                    say(p, mark.tier().color + mark.tier().title + " " + mark.kind().id()
                            + " &8• " + expiry(mark.until()));
                    say(p, mark.kind().power + " &8• &f" + (mining.single(p) ? "Single" : "Area"));
                }
            }
            case "mode" -> {
                String value = args.length == 1 ? (mining.single(p) ? "area" : "single") : args[1];
                if (!value.equalsIgnoreCase("area") && !value.equalsIgnoreCase("single")) {
                    say(p, "&f/stdx mode [single|area]");
                    return;
                }
                mining.setSingle(p, value.equalsIgnoreCase("single"));
                say(p, mining.single(p) ? "&eSingle block mode." : "&aArea mode. &7Sneak for precision.");
            }
            case "menu" -> {
                if (p.hasPermission(GIVE)) p.openInventory(new Menu(plugin.rules()).getInventory());
            }
        }
    }

    private void give(CommandSender sender, String[] args) {
        if (args.length < 3 || args.length > 5) {
            say(sender, USAGE);
            return;
        }
        Player player = Bukkit.getPlayerExact(args[1]);
        if (player == null) {
            say(sender, "&cThat player is offline.");
            return;
        }
        Rules rules = plugin.rules();
        Tier tier;
        List<Kind> kinds;
        try {
            kinds = args[2].equalsIgnoreCase("kit") ? List.of(Kind.values())
                    : List.of(Kind.valueOf(args[2].toUpperCase(Locale.ROOT)));
            tier = args.length > 3 ? Tier.valueOf(args[3].toUpperCase(Locale.ROOT)) : rules.tier();
        } catch (IllegalArgumentException bad) {
            say(sender, USAGE + "\n&7Tiers: iron, diamond, netherite");
            return;
        }
        long duration;
        try {
            duration = args.length > 4 ? Lifetime.parse(args[4]) : rules.lifetime();
        } catch (IllegalArgumentException bad) {
            say(sender, "&c" + bad.getMessage());
            return;
        }
        boolean queued = threads.next(player, () -> {
            boolean success = deliver(player, kinds, tier, duration, rules);
            if (sender != player) reply(sender, success ? "&aDelivered to " + player.getName() + "."
                    : "&cNo room in " + player.getName() + "'s inventory.");
        }, null);
        if (!queued) say(sender, "&cPlayer unavailable. No items issued.");
    }

    private boolean deliver(Player p, List<Kind> kinds, Tier tier, long duration, Rules rules) {
        PlayerInventory inventory = p.getInventory();
        ItemStack[] contents = inventory.getStorageContents();
        List<Integer> empty = new ArrayList<>();
        for (int i = 0; i < contents.length; i++)
            if (contents[i] == null || contents[i].getType().isAir()) empty.add(i);
        if (empty.size() < kinds.size()) {
            say(p, "&eYou need " + kinds.size() + " empty inventory slot(s). Nothing issued.");
            return false;
        }
        long end = duration == 0 ? 0 : System.currentTimeMillis() + duration;
        List<ItemStack> issued = kinds.stream().map(k -> tools.create(k, tier, end, rules, false)).toList();
        for (int i = 0; i < issued.size(); i++) inventory.setItem(empty.get(i), issued.get(i));
        say(p, "&aReceived " + tier.color + tier.title + " " + (kinds.size() == 1 ? kinds.getFirst().id() : "kit")
                + " &8• " + expiry(end));
        if (rules.sound()) p.playSound(p.getLocation(), "entity.experience_orb.pickup", .5f, 1.2f);
        return true;
    }

    private final class Menu implements InventoryHolder {
        private final Inventory inventory;
        private final Rules settings;
        private boolean used;

        Menu(Rules rules) {
            settings = rules;
            inventory = Bukkit.createInventory(this, 45, color("&8SpecialToolsDX  •  Workshop"));
            for (Tier tier : Tier.values()) {
                int offset = 10 + 9 * tier.ordinal();
                for (Kind kind : Kind.values())
                    inventory.setItem(offset + 2 * kind.ordinal(), tools.create(kind, tier, 0, rules, true));
                inventory.setItem(offset + 6, icon(Material.CHEST, tier.color + "&l" + tier.title + " kit",
                        "&7Pickaxe, axe and shovel", "&aClick to claim all three"));
            }
            inventory.setItem(4, icon(Material.NETHER_STAR, "&b&lWorkshop", "&7Choose a tool or a complete kit.",
                    "&fIron &8/ &bDiamond &8/ &dNetherite"));
            inventory.setItem(40, icon(Material.CLOCK, "&fAbility duration",
                    rules.lifetime() == 0 ? "&aPermanent" : "&e" + rules.lifetime() / 1000 + " seconds"));
        }

        @Override public Inventory getInventory() { return inventory; }

        private ItemStack icon(Material type, String name, String... lore) {
            ItemStack item = new ItemStack(type);
            var meta = Objects.requireNonNull(item.getItemMeta());
            meta.setDisplayName(color(name));
            meta.setLore(Arrays.stream(lore).map(Tools::color).toList());
            item.setItemMeta(meta);
            return item;
        }
    }

    @EventHandler public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        boolean denied = event.isCancelled();
        event.setCancelled(true);
        if (denied || menu.used || event.getClick() != ClickType.LEFT
                || !(event.getWhoClicked() instanceof Player player) || !player.hasPermission(GIVE)) return;
        int slot = event.getRawSlot();
        if (slot < 10 || slot > 34 || slot % 9 % 2 != 1) return;
        Tier tier = Tier.values()[slot / 9 - 1];
        int column = slot % 9 / 2;
        List<Kind> kinds = column == 3 ? List.of(Kind.values()) : List.of(Kind.values()[column]);
        menu.used = true;
        threads.next(player, () -> {
            if (player.getOpenInventory().getTopInventory().getHolder() != menu) return;
            player.closeInventory();
            if (!player.hasPermission(GIVE)) return;
            if (menu.settings != plugin.rules()) say(player, "Settings changed. Reopen /stdx menu.");
            else deliver(player, kinds, tier, menu.settings.lifetime(), menu.settings);
        }, null);
    }

    @EventHandler public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) event.setCancelled(true);
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 0) return List.of();
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(List.of("help", "inspect", "mode"));
            if (sender.hasPermission(GIVE)) options.addAll(List.of("give", "menu"));
            if (sender.hasPermission(RELOAD)) options.add("reload");
        } else if (args[0].equalsIgnoreCase("mode") && args.length == 2) options.addAll(List.of("area", "single"));
        else if (args[0].equalsIgnoreCase("give") && sender.hasPermission(GIVE)) {
            switch (args.length) {
                case 2 -> { return null; } // Server-provided player suggestions respect visibility.
                case 3 -> options.addAll(List.of("pickaxe", "axe", "shovel", "kit"));
                case 4 -> options.addAll(List.of("iron", "diamond", "netherite"));
                case 5 -> options.addAll(List.of("permanent", "30m", "1h", "1d", "7d"));
            }
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(s -> s.startsWith(prefix)).toList();
    }
}
