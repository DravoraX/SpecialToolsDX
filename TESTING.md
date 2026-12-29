# SpecialToolsDX 1.0.0 verification

## Build and API coverage

The project compiled against the Spigot 1.21.11 Bukkit API with Java release 21. Eight JUnit tests passed, covering the three digging planes, face directions, tree traversal, limits, unavailable blocks and expiry.

The bytecode check compared direct Bukkit method and field references with the API JARs below. On Paper and Folia it also checked the reflected entity scheduler, task execution and region ownership signatures.

| Platform | API versions or server packages checked |
| --- | --- |
| Spigot / Bukkit API | 1.21.11, 26.1, 26.1.1, 26.1.2, 26.2, 26.3 |
| Paper | 1.21.11 build 133 and 26.3 build 278 |
| Folia | 1.21.11 build 14 and 26.3 build 31 |

No missing references were detected. Bukkit compatibility here means the Bukkit API supplied by Spigot. No standalone CraftBukkit runtime was tested.

## Simulated gameplay

MockBukkit 4.116.3 with the Paper 1.21.11 API loaded the packaged plugin. Command checks covered nine tools, inventory metadata, permission denial, full inventory refusal, the workshop and an item claim, plus a valid reload and rejection of an out-of-range setting.

The block simulation passed 16 cases including both 3×3 tools, sneaking, a tool swap, cancellation on three neighbours, a replacement material, late cancellation of the first break, last-use protection, mixed material, Creative mode, revoked permission, an unloaded chunk, an expired tool, single mode, and both persistent and natural leaves.

The mock block grid supplies a preferred-tool result and a missing ray hit because the mock library lacks these operations. This tests the fallback plane. The simulation manually dispatches the initial break and uses the mock player's break method for neighbours. Live ray tracing, loot, durability accounting, server startup and actual Folia region transitions remain unverified.

## Staging checklist

- On a test world, aim at all six faces of a 3×3 wall or floor. Check the plane, centre and eight neighbours. Try iron beside obsidian and a chest beside stone.
- Check Silk Touch, Fortune, Unbreaking, Mending, XP and drops with your installed plugins. Count each broken block once.
- Cross a protected edge and confirm your claim plugin vetoes the neighbours. Deny the centre and check the entire area stays intact.
- Cut an oak, a large spruce and a decorative log pillar. Test a tree against a chunk boundary. Inspect the Folia console for region errors.
- Swap the held item or disconnect during a large tree job. Check that the next job works after reconnecting.
- Give a 30-second tool and restart the test server. Confirm that the UTC deadline still applies and the expired tool keeps its enchantments.
