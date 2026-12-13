package ict.minesunshineone.nether;

import ict.minesunshineone.nether.effect.NetherEffectRules;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure-JVM unit and pack contract verification for KaleidoscopeNether. */
public final class NetherContractsTest {
    private static final double EPS = 1e-6;

    public static void main(String[] args) throws Exception {
        verifyEffectRules();
        if (args.length > 0) {
            verifyPackContracts(Path.of(args[0]));
        }
        System.out.println("NetherContractsTest PASSED");
    }

    private static void verifyEffectRules() {
        assertNear(1.5f, NetherEffectRules.crimsonMultiplier(0), "crimsonMultiplier(0)");
        assertNear(2.0f, NetherEffectRules.crimsonMultiplier(1), "crimsonMultiplier(1)");
        assertNear(3.0f, NetherEffectRules.crimsonMultiplier(3), "crimsonMultiplier(3)");

        // armor <= 10 -> effective armor 0 -> full damage
        assertNear(10.0f, NetherEffectRules.crimsonArmor(10.0f, 10, 0), "crimsonArmor(10, 10)");
        // armor 20 -> effective = 20 - (6 + 10) = 4 -> 10 * (1 - 0.16) = 8.4
        assertNear(8.4f, NetherEffectRules.crimsonArmor(10.0f, 20, 0), "crimsonArmor(10, 20)");

        assertNear(0.4f, NetherEffectRules.starBlessingHeal(20.0f), "starBlessingHeal(20)");
        assertEquals(20, NetherEffectRules.poisonInterval(0), "poisonInterval(0)");
        assertEquals(17, NetherEffectRules.poisonInterval(1), "poisonInterval(1)");
        assertEquals(5, NetherEffectRules.poisonInterval(10), "poisonInterval(10) min clamp");

        assertNear(1.0f, NetherEffectRules.poisonDamage(20.0f, 0), "poisonDamage min 1");
        assertNear(2.0f, NetherEffectRules.poisonDamage(100.0f, 2), "poisonDamage(100, 2)");

        assertNear(1.0, NetherEffectRules.poisonSplashIntensity(4.0, true), "splash direct");
        assertNear(0.5, NetherEffectRules.poisonSplashIntensity(4.0, false), "splash dist 2");
        assertNear(0.0, NetherEffectRules.poisonSplashIntensity(16.0, false), "splash out of range");
        assertNear(0.0, NetherEffectRules.poisonSplashIntensity(-1.0, false), "splash negative");

        assertEquals(1500, NetherEffectRules.poisonSplashTicks(1.0), "splash ticks full");
        assertEquals(0, NetherEffectRules.poisonSplashTicks(0.01), "splash ticks cutoff <= 20");

        assertNear(1.08f, NetherEffectRules.striderSpeed(0.6f, 0.0f), "striderSpeed(0.6, 0)");
        assertNear(1.0f, NetherEffectRules.striderSpeed(0.6f, 1.0f), "striderSpeed(0.6, 1)");

        NetherEffectRules.PreDamage blessed = NetherEffectRules.preDamage(10.0, 4.0, -1, true);
        assertNear(2.0, blessed.reduced(), "preDamage blessed reduced");
        assertNear(2.0, blessed.absorbed(), "preDamage blessed absorbed");

        NetherEffectRules.PreDamage crimson = NetherEffectRules.preDamage(10.0, 4.0, 0, false);
        assertNear(15.0, crimson.reduced(), "preDamage crimson reduced");
        assertNear(4.0, crimson.absorbed(), "preDamage crimson absorbed capped");
    }

    private static void verifyPackContracts(Path packDir) throws IOException {
        // BS-P0-1: Zero quality property/variants in dish blocks
        for (String rel : List.of("compat/dish-blocks.yml", "configuration/block/dish_blocks.yml")) {
            String yaml = Files.readString(packDir.resolve(rel));
            assertTrue(!yaml.contains("        quality:"), rel + " must not declare quality blockstate property");
            assertTrue(!yaml.contains(",quality="), rel + " must not contain quality variant keys");
        }

        // BS-P1-5: Shared transparent sugar_cane auto_state ID
        for (String rel : List.of("configuration/crop/poisonous_fruit.yml", "compat/kitchen-blocks.yml")) {
            String yaml = Files.readString(packDir.resolve(rel));
            assertTrue(yaml.contains("id: kaleidoscope/hidden_plant_dry"), rel + " must use shared hidden_plant_dry");
            assertTrue(!yaml.contains("id: kaleidoscope_nether/crop_hidden"), rel + " must not use private crop_hidden");
        }

        // BS-P3-2: Deduplicated poisonous_fruit textures with valid model references
        Path texDir = packDir.resolve("resourcepack/assets/kaleidoscope_nether/textures/block/poisonous_fruit");
        Path modelDir = packDir.resolve("resourcepack/assets/kaleidoscope_nether/models/block/poisonous_fruit");
        for (int redundant : new int[]{1, 2, 4, 5, 6}) {
            assertTrue(!Files.exists(texDir.resolve("stage" + redundant + ".png")),
                    "Duplicate texture stage" + redundant + ".png should be removed");
        }
        Pattern crossRef = Pattern.compile("\"cross\"\\s*:\\s*\"kaleidoscope_nether:block/poisonous_fruit/(stage\\d+)\"");
        for (int stage = 0; stage <= 7; stage++) {
            String json = Files.readString(modelDir.resolve("stage" + stage + ".json"));
            Matcher matcher = crossRef.matcher(json);
            assertTrue(matcher.find(), "stage" + stage + ".json must reference a poisonous_fruit texture");
            String target = matcher.group(1) + ".png";
            assertTrue(Files.exists(texDir.resolve(target)), "Missing referenced texture: " + target);
        }

        // CP-P3-3: Version-gated 1.21.2+/1.21.5+ item components
        for (String rel : List.of("configuration/item/items.yml", "compat/kitchen-items.yml")) {
            String yaml = Files.readString(packDir.resolve(rel));
            assertTrue(yaml.contains("        $$>=1.21.2:\n          minecraft:enchantable:")
                    || yaml.contains("        $$>=1.21.2:\r\n          minecraft:enchantable:"),
                    rel + " must gate minecraft:enchantable with $$>=1.21.2");
            assertTrue(yaml.contains("        $$>=1.21.5:\n          minecraft:weapon:")
                    || yaml.contains("        $$>=1.21.5:\r\n          minecraft:weapon:"),
                    rel + " must gate minecraft:weapon with $$>=1.21.5");
            assertTrue(yaml.contains("        $$>=1.21.2:\n          minecraft:damage_resistant:")
                    || yaml.contains("        $$>=1.21.2:\r\n          minecraft:damage_resistant:"),
                    rel + " must gate minecraft:damage_resistant with $$>=1.21.2");
            assertTrue(yaml.contains("        $$<1.21.2:\n          minecraft:fire_resistant: {}")
                    || yaml.contains("        $$<1.21.2:\r\n          minecraft:fire_resistant: {}"),
                    rel + " must provide $$<1.21.2 fire_resistant fallback");
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertEquals(int expected, int actual, String label) {
        if (expected != actual) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
    }

    private static void assertNear(double expected, double actual, String label) {
        if (Math.abs(expected - actual) > EPS) {
            throw new AssertionError(label + ": expected " + expected + " but got " + actual);
        }
    }
}
