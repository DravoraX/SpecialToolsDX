package com.dravorax.specialtoolsdx;

import java.util.*;
import java.util.function.Function;

/** Coordinates are immutable so a plan never holds a live Block or Chunk. */
final class Pattern {
    record Pos(int x, int y, int z) {
        Pos shift(int i, int j, int k) { return new Pos(x + i, y + j, z + k); }
    }

    enum Plane { X, Y, Z }
    enum Cell { LOG, LEAF, OTHER, UNKNOWN }

    static Plane dominant(double x, double y, double z) {
        double a = Math.abs(x), b = Math.abs(y), c = Math.abs(z);
        return b >= a && b >= c ? Plane.Y : (a >= c ? Plane.X : Plane.Z);
    }

    static List<Pos> square(Pos center, Plane normal) {
        List<Pos> out = new ArrayList<>(8);
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                if (i == 0 && j == 0) continue;
                out.add(switch (normal) {
                    case X -> center.shift(0, i, j);
                    case Y -> center.shift(i, 0, j);
                    case Z -> center.shift(i, j, 0);
                });
            }
        }
        return out;
    }

    // Walk upwards and sideways only. Reject a clipped or oversized tree as a whole.
    static List<Pos> crown(Pos root, int limit, Function<Pos, Cell> sample) {
        Set<Pos> seen = new HashSet<>();
        seen.add(root);
        List<Pos> logs = new ArrayList<>();
        logs.add(root);
        int high = root.y, leaves = 0;
        for (int n = 0; n < logs.size(); n++) {
            Pos current = logs.get(n);
            for (int dy = 0; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Pos next = current.shift(dx, dy, dz);
                        if (!seen.add(next)) continue;
                        switch (sample.apply(next)) {
                            case UNKNOWN -> { return List.of(); }
                            case LEAF -> { if (next.y > root.y) leaves++; }
                            case LOG -> {
                                if (logs.size() >= limit || next.y - root.y > 48
                                        || Math.abs(next.x - root.x) > 7 || Math.abs(next.z - root.z) > 7)
                                    return List.of();
                                logs.add(next);
                                high = Math.max(high, next.y);
                            }
                            case OTHER -> { }
                        }
                    }
                }
            }
        }
        if (leaves < 3 || high - root.y < 2) return List.of();
        return List.copyOf(logs.subList(1, logs.size()));
    }
}
