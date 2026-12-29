package com.dravorax.specialtoolsdx;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static com.dravorax.specialtoolsdx.Pattern.*;

final class Mining implements Listener {
    private final SpecialToolsDX plugin;
    private final Tools tools;
    private final Threads threads;
    private final Set<UUID> precision = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Job> pending = new ConcurrentHashMap<>();
    private final ThreadLocal<Boolean> secondary = new ThreadLocal<>();

    Mining(SpecialToolsDX plugin, Tools tools, Threads threads) {
        this.plugin = plugin;
        this.tools = tools;
        this.threads = threads;
    }

    boolean single(Player p) { return precision.contains(p.getUniqueId()); }

    void setSingle(Player p, boolean enabled) {
        if (enabled) {
            precision.add(p.getUniqueId());
            pending.remove(p.getUniqueId());
        } else precision.remove(p.getUniqueId());
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        precision.remove(id);
        pending.remove(id);
    }

    private boolean allowed(Player p, Rules rules) {
        return p.isOnline() && !p.isDead() && p.getGameMode() == GameMode.SURVIVAL
                && !p.isSneaking() && !single(p) && p.hasPermission("specialtoolsdx.use")
                && !rules.disabled().contains(p.getWorld().getName());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void start(BlockBreakEvent event) {
        if (secondary.get() != null || event.isCancelled()) return;
        Player player = event.getPlayer();
        if (pending.containsKey(player.getUniqueId())) return;
        ItemStack item = player.getInventory().getItemInMainHand();
        Tools.Mark mark = tools.read(item);
        Rules rules = plugin.rules();
        if (mark == null || !mark.active() || !allowed(player, rules)) return;
        Block first = event.getBlock();
        World world = first.getWorld();
        Pos center = new Pos(first.getX(), first.getY(), first.getZ());
        if (world != player.getWorld() || !threads.readable(world, center)
                || !eligible(first, item, mark, rules)) return;
        List<Pos> points;
        if (mark.kind() == Tools.Kind.AXE) {
            Material log = first.getType();
            String leaves = log.name().replace("_LOG", "_LEAVES");
            points = crown(center, rules.logLimit(), pos -> {
                Block b = loaded(world, pos);
                if (b == null) return Cell.UNKNOWN;
                if (b.getType() == log) return Cell.LOG;
                if (b.getType().name().equals(leaves) && b.getBlockData() instanceof Leaves data
                        && !data.isPersistent() && data.getDistance() == 1) return Cell.LEAF;
                return Cell.OTHER;
            });
        } else {
            points = square(center, normal(player, first));
        }
        Deque<Target> targets = new ArrayDeque<>();
        for (Pos pos : points) {
            Block b = loaded(world, pos);
            if (b != null && eligible(b, item, mark, rules))
                targets.add(new Target(pos, b.getType(), b.getBlockData().getAsString()));
        }
        if (targets.isEmpty()) return;
        Job job = new Job(player, rules, mark, center, world, targets, event);
        if (pending.putIfAbsent(job.id, job) == null) job.schedule();
    }

    private static Plane normal(Player player, Block first) {
        Location eyes = player.getEyeLocation();
        Vector direction = eyes.getDirection();
        RayTraceResult hit = first.rayTrace(eyes, direction, 8, FluidCollisionMode.NEVER);
        if (hit != null && hit.getHitBlockFace() != null) {
            var face = hit.getHitBlockFace();
            return dominant(face.getModX(), face.getModY(), face.getModZ());
        }
        return dominant(direction.getX(), direction.getY(), direction.getZ());
    }

    private Block loaded(World world, Pos p) {
        return threads.readable(world, p) ? world.getBlockAt(p.x(), p.y(), p.z()) : null;
    }

    private static boolean eligible(Block block, ItemStack item, Tools.Mark mark, Rules rules) {
        Material type = block.getType();
        if (type.isAir() || block.isLiquid() || type.getHardness() < 0 || rules.excluded().contains(type)
                || !block.getWorld().getWorldBorder().isInside(new Location(block.getWorld(), block.getX() + .5, block.getY() + .5, block.getZ() + .5))) return false;
        boolean valid = switch (mark.kind()) {
            case PICKAXE -> Tag.MINEABLE_PICKAXE.isTagged(type) && block.isPreferredTool(item)
                    && (mark.tier() != Tools.Tier.IRON || !Tag.NEEDS_DIAMOND_TOOL.isTagged(type));
            case SHOVEL -> Tag.MINEABLE_SHOVEL.isTagged(type);
            case AXE -> Tag.OVERWORLD_NATURAL_LOGS.isTagged(type) && type.name().endsWith("_LOG")
                    && !type.name().startsWith("STRIPPED_");
        };
        return valid && !(block.getState() instanceof TileState);
    }

    private record Target(Pos pos, Material type, String state) {
        boolean matches(Block b) {
            return b != null && b.getType() == type && b.getBlockData().getAsString().equals(state);
        }
    }

    private final class Job implements Runnable {
        final Player player;
        final UUID id;
        final Rules rules;
        final Tools.Mark mark;
        final Pos center;
        final World world;
        final Deque<Target> targets;
        BlockBreakEvent original;
        int broken;

        Job(Player player, Rules rules, Tools.Mark mark, Pos center, World world,
            Deque<Target> targets, BlockBreakEvent original) {
            this.player = player;
            this.id = player.getUniqueId();
            this.rules = rules;
            this.mark = mark;
            this.center = center;
            this.world = world;
            this.targets = targets;
            this.original = original;
        }

        void finish() { pending.remove(id, this); }

        void schedule() {
            boolean accepted = false;
            try {
                accepted = threads.next(player, this, this::finish);
            } finally {
                if (!accepted) finish();
            }
        }

        @Override public void run() {
            boolean more = false;
            try {
                if (pending.get(id) != this || player.getWorld() != world || rules != plugin.rules()) return;
                if (original != null) {
                    Block root = loaded(world, center);
                    if (original.isCancelled() || root == null
                            || !(root.getType().isAir() || root.isLiquid())) return;
                    original = null;
                }
                for (int i = 0; i < rules.batch() && !targets.isEmpty(); i++) {
                    if (pending.get(id) != this || plugin.rules() != rules || !allowed(player, rules)
                            || player.getWorld() != world || !mark.active()
                            || player.getLocation().distanceSquared(new Location(world,
                            center.x() + .5, center.y() + .5, center.z() + .5)) > 100) return;
                    ItemStack hand = player.getInventory().getItemInMainHand();
                    if (!mark.equals(tools.read(hand))) return;
                    if (rules.spare() && Tools.worn(hand)) {
                        player.sendMessage(Tools.color("&eSpecialToolsDX &8› &7One use left. Repair your tool."));
                        return;
                    }
                    Target target = targets.removeFirst();
                    Block b = loaded(world, target.pos());
                    if (!target.matches(b) || !eligible(b, hand, mark, rules)) continue;
                    // Let the server handle drops, experience, durability and protection events.
                    secondary.set(true);
                    try {
                        if (player.breakBlock(b)) broken++;
                        else if (mark.kind() == Tools.Kind.AXE) return;
                    } finally {
                        secondary.remove();
                    }
                }
                if (targets.isEmpty()) {
                    if (broken > 0 && rules.sound() && player.isOnline() && player.getWorld() == world)
                        player.playSound(player.getLocation(), "block.amethyst_block.chime", .35f, 1.3f);
                } else more = true;
            } finally {
                if (more) schedule();
                else finish();
            }
        }
    }
}
