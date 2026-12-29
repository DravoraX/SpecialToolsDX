package com.dravorax.specialtoolsdx;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.dravorax.specialtoolsdx.Pattern.*;

class PatternTest {
    private final Pos base = new Pos(-16, -30, 15);

    @Test void horizontalAndVerticalIncludeExactlyEightNeighbours() {
        for (Plane normal : Plane.values()) {
            List<Pos> area = square(base, normal);
            assertEquals(8, area.size());
            assertEquals(8, Set.copyOf(area).size());
            assertFalse(area.contains(base));
            for (Pos pos : area) {
                int x = pos.x() - base.x(), y = pos.y() - base.y(), z = pos.z() - base.z();
                assertTrue(Math.abs(x) <= 1 && Math.abs(y) <= 1 && Math.abs(z) <= 1);
                assertEquals(0, switch (normal) { case X -> x; case Y -> y; case Z -> z; });
            }
        }
    }

    @Test void oppositeFacesUseSamePlane() {
        for (int sign : List.of(1, -1)) {
            assertEquals(Plane.X, dominant(sign, 0, .1));
            assertEquals(Plane.Y, dominant(0, sign, .1));
            assertEquals(Plane.Z, dominant(.2, .1, sign));
        }
    }

    private Map<Pos, Cell> tree() {
        Map<Pos, Cell> cells = new HashMap<>();
        for (int y = -1; y <= 3; y++) cells.put(base.shift(0, y, 0), Cell.LOG);
        cells.put(base.shift(1, 3, 1), Cell.LOG);
        for (int x = -1; x <= 1; x++) cells.put(base.shift(x, 4, 0), Cell.LEAF);
        return cells;
    }

    private List<Pos> plan(Map<Pos, Cell> cells, int limit) {
        return crown(base, limit, p -> cells.getOrDefault(p, Cell.OTHER));
    }

    @Test void includesDiagonalBranchButNeverTheRootOrLowerLogs() {
        List<Pos> found = plan(tree(), 5);
        assertEquals(4, found.size());
        assertTrue(found.contains(base.shift(1, 3, 1)));
        assertFalse(found.contains(base));
        assertFalse(found.contains(base.shift(0, -1, 0)));
    }

    @Test void oversizedAndIncompleteTreesAreRejected() {
        assertTrue(plan(tree(), 4).isEmpty());
        var cells = tree();
        cells.put(base.shift(0, 2, 1), Cell.UNKNOWN);
        assertTrue(plan(cells, 128).isEmpty());
    }

    @Test void rejectsWoodWithoutANaturalCrown() {
        var cells = tree();
        cells.values().removeIf(c -> c == Cell.LEAF);
        assertTrue(plan(cells, 128).isEmpty());
    }

    @Test void refusesLongConnectedLogWalls() {
        var cells = tree();
        for (int x = 1; x <= 8; x++) cells.put(base.shift(x, 1, 0), Cell.LOG);
        assertTrue(plan(cells, 128).isEmpty());
    }

    @Test void parsesAndLimitsDurations() {
        assertEquals(0L, Lifetime.parse("permanent"));
        assertEquals(60000L, Lifetime.parse("1m"));
        assertEquals(86400000L, Lifetime.parse("24H"));
        assertEquals(31536000000L, Lifetime.parse("365d"));
        for (String bad : List.of("-1m", "0d", "366d", "4", "1y", "9999999999999s", ""))
            assertThrows(IllegalArgumentException.class, () -> Lifetime.parse(bad));
    }

    @Test void expiryTakesEffectOnTheExactBoundary() {
        assertTrue(Lifetime.active(0, Long.MAX_VALUE));
        assertTrue(Lifetime.active(100, 99));
        assertFalse(Lifetime.active(100, 100));
        assertFalse(Lifetime.active(100, 101));
    }
}
