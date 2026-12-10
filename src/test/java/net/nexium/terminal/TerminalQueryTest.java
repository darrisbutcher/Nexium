package net.nexium.terminal;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerminalQueryTest {
    /** A made-up item: a name, a mod, some tags and a tooltip. */
    private record Thing(String name, String namespace, List<String> tags, String tooltip) implements TerminalQuery.Subject {
        @Override
        public boolean hasTag(String text) {
            return tags.stream().anyMatch(tag -> tag.contains(text));
        }

        @Override
        public boolean tooltipHas(String text) {
            return tooltip.contains(text);
        }
    }

    private static Thing thing(String name, String namespace, String tooltip, String... tags) {
        return new Thing(name.toLowerCase(Locale.ROOT), namespace, List.of(tags), tooltip.toLowerCase(Locale.ROOT));
    }

    private static final Thing OAK_PLANKS = thing("Oak Planks", "minecraft", "Oak Planks", "minecraft:planks", "minecraft:logs_that_burn");
    private static final Thing IRON_INGOT = thing("Iron Ingot", "minecraft", "Iron Ingot", "c:ingots", "c:ingots/iron");
    private static final Thing NEXIUM_INGOT = thing("Nexium Ingot", "nexium", "Nexium Ingot\nFireproof", "c:ingots");
    private static final Thing FIRE_POTION = thing("Potion", "minecraft", "Potion\nFire Resistance (3:00)");

    private static boolean hits(String query, Thing thing) {
        return TerminalQuery.parse(query).matches(thing);
    }

    @Test
    void anEmptySearchShowsEverything() {
        assertTrue(TerminalQuery.parse("").isEmpty());
        assertTrue(TerminalQuery.parse("   ").isEmpty());
        assertTrue(hits("", IRON_INGOT));
    }

    @Test
    void aPlainWordIsPartOfTheName() {
        assertTrue(hits("iron", IRON_INGOT));
        assertTrue(hits("INGOT", IRON_INGOT));
        assertFalse(hits("iron", OAK_PLANKS));
    }

    @Test
    void everyWordMustMatchInAnyOrder() {
        assertTrue(hits("ingot iron", IRON_INGOT));
        assertTrue(hits("iron ingot", IRON_INGOT));
        assertFalse(hits("iron planks", IRON_INGOT));
    }

    @Test
    void aQuotedPhraseStaysTogether() {
        assertTrue(hits("\"iron ingot\"", IRON_INGOT));
        assertFalse(hits("\"ingot iron\"", IRON_INGOT));
        // Still being typed: the closing quote is missing
        assertTrue(hits("\"iron ing", IRON_INGOT));
    }

    @Test
    void atSignsFilterByMod() {
        assertTrue(hits("@minecraft", IRON_INGOT));
        assertFalse(hits("@minecraft", NEXIUM_INGOT));
        assertTrue(hits("@nex", NEXIUM_INGOT));
        assertTrue(hits("@nexium ingot", NEXIUM_INGOT));
        assertFalse(hits("@nexium iron", NEXIUM_INGOT));
    }

    @Test
    void hashesFilterByTag() {
        assertTrue(hits("#planks", OAK_PLANKS));
        assertTrue(hits("#minecraft:planks", OAK_PLANKS));
        assertTrue(hits("#ingots", IRON_INGOT));
        assertTrue(hits("#ingots", NEXIUM_INGOT));
        assertTrue(hits("#ingots/iron", IRON_INGOT));
        assertFalse(hits("#ingots/iron", NEXIUM_INGOT));
        assertFalse(hits("#planks", IRON_INGOT));
    }

    @Test
    void dollarsFilterByTooltip() {
        assertTrue(hits("$fireproof", NEXIUM_INGOT));
        assertFalse(hits("$fireproof", IRON_INGOT));
        assertTrue(hits("$\"fire resistance\"", FIRE_POTION));
        assertFalse(hits("$\"fire resistance\"", OAK_PLANKS));
    }

    @Test
    void aMinusTurnsAWordAround() {
        assertFalse(hits("-@minecraft", IRON_INGOT));
        assertTrue(hits("-@minecraft", NEXIUM_INGOT));
        assertTrue(hits("ingot -iron", NEXIUM_INGOT));
        assertFalse(hits("ingot -iron", IRON_INGOT));
        assertFalse(hits("-#planks", OAK_PLANKS));
        assertTrue(hits("-$fireproof", IRON_INGOT));
    }

    @Test
    void wordsOfDifferentKindsCombine() {
        assertTrue(hits("@minecraft #ingots", IRON_INGOT));
        assertFalse(hits("@minecraft #ingots", NEXIUM_INGOT));
        assertTrue(hits("ingot @nexium $fireproof -#planks", NEXIUM_INGOT));
    }

    @Test
    void aPrefixWithNothingAfterItYetMatchesEverything() {
        assertTrue(hits("@", IRON_INGOT));
        assertTrue(hits("#", IRON_INGOT));
        assertTrue(hits("$", IRON_INGOT));
        assertTrue(hits("-", IRON_INGOT));
        assertTrue(hits("iron -", IRON_INGOT));
        assertTrue(hits("-@", IRON_INGOT));
        assertTrue(TerminalQuery.parse("@ # $ -").isEmpty());
    }

    @Test
    void itKnowsWhatItNeedsToLookUp() {
        assertFalse(TerminalQuery.parse("iron @minecraft").usesTags());
        assertFalse(TerminalQuery.parse("iron @minecraft").usesTooltips());
        assertTrue(TerminalQuery.parse("iron #logs").usesTags());
        assertTrue(TerminalQuery.parse("$fire").usesTooltips());
        assertEquals(2, TerminalQuery.parse("iron $fire").terms().size());
    }

    @Test
    void theTagsAndTooltipsAreOnlyAskedForWhenAWordNeedsThem() {
        boolean[] asked = new boolean[2];
        TerminalQuery.Subject subject = new TerminalQuery.Subject() {
            @Override public String name() { return "iron ingot"; }
            @Override public String namespace() { return "minecraft"; }
            @Override public boolean hasTag(String text) { asked[0] = true; return true; }
            @Override public boolean tooltipHas(String text) { asked[1] = true; return true; }
        };
        assertTrue(TerminalQuery.parse("iron @minecraft").matches(subject));
        assertFalse(asked[0] || asked[1]);
        // A word that already fails stops the rest
        assertFalse(TerminalQuery.parse("gold #ingots").matches(subject));
        assertFalse(asked[0]);
        assertTrue(TerminalQuery.parse("iron #ingots").matches(subject));
        assertTrue(asked[0]);
        assertFalse(asked[1]);
    }
}
