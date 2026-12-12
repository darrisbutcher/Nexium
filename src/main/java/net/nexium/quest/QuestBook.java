package net.nexium.quest;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.nexium.Nexium;
import net.nexium.essentials.assembler.TurnedOff;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The quests, read from {@code data/nexium/quests.json} in the mod: chapters in order, each a list of quests with a goal (an item, and
 * optionally an item tag whose members count too) and the quests it needs first ({@code "needs"}: a quest of the same chapter by its id,
 * or one of another chapter as {@code chapter.id}). A quest that needs nothing is open from the start, so the quests make a web: one
 * finished quest can open several, and a quest can wait on quests from other chapters. Every chapter can be looked at from the start.
 * Both the server (which checks the goals) and the client (which draws the book) read the same file. Names and descriptions come from
 * the language file: {@code quest.nexium.<chapter>.<quest>} and {@code .desc}.
 */
public final class QuestBook {
    /** Make something (the crafting statistic, or having it counts) or use it (placing a block counts). */
    public enum Goal { GET, USE }

    /**
     * {@code item} is the item the quest names. When {@code tag} is set, any item in that tag counts as well (a Drawer of any wood, say),
     * and {@code item} is the one drawn in the book and the one a test hands over. {@code needs} holds the keys of the quests that must be
     * done before this one opens (see {@link #key()}).
     */
    public record Quest(String chapter, String id, List<String> needs, Goal goal, Item item, @Nullable TagKey<Item> tag, int count) {
        /** Every item that counts for this quest: the named one, then whatever else its tag holds (a tag is only known once a world is loaded). */
        public List<Item> items() {
            List<Item> out = new ArrayList<>();
            out.add(item);
            if (tag != null) {
                for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                    if (!out.contains(holder.value())) out.add(holder.value());
                }
            }
            return out;
        }

        /** The key a quest is saved and sent under. */
        public String key() {
            return chapter + "." + id;
        }

        public String nameKey() {
            return "quest.nexium." + chapter + "." + id;
        }

        public String descKey() {
            return nameKey() + ".desc";
        }
    }

    public record Chapter(String id, Item icon, List<Quest> quests) {
        public String nameKey() {
            return "quest.nexium.chapter." + id;
        }

        public String descKey() {
            return nameKey() + ".desc";
        }
    }

    private static List<Chapter> chapters;

    /** The chapters in order, read once. */
    public static synchronized List<Chapter> chapters() {
        if (chapters == null) chapters = load();
        return chapters;
    }

    /** {@link #inPlay()} as last worked out, and for which {@link TurnedOff#version()}. */
    private static volatile @Nullable List<Chapter> inPlay;
    private static volatile int inPlayVersion = -1;

    /**
     * The book as it is played: the quests that ask for a farm (or the Hostile Mob Switch) the settings turned off at the Farm Assembler
     * are left out, since nobody could make one (see {@link TurnedOff}), and a chapter with nothing left is left out too. A quest that
     * needed a left-out quest needs what that quest needed instead, so the left-out quest counts as done once the quests it needed are,
     * and the web neither gets stuck nor opens early. With nothing turned off this is {@link #chapters()}. The server checks the goals
     * against it and the quest book draws it.
     */
    public static List<Chapter> inPlay() {
        int version = TurnedOff.version();
        List<Chapter> cached = inPlay;
        if (cached != null && inPlayVersion == version) return cached;
        List<Chapter> worked = inPlay(chapters(), q -> TurnedOff.questItemOff(q.item()));
        inPlay = worked;
        inPlayVersion = version;
        return worked;
    }

    /** {@link #inPlay()} for any book and any test of which quests are left out (for the game tests). */
    public static List<Chapter> inPlay(List<Chapter> book, java.util.function.Predicate<Quest> leftOut) {
        java.util.Map<String, Quest> byKey = new java.util.LinkedHashMap<>();
        java.util.Set<String> skipped = new java.util.HashSet<>();
        for (Chapter c : book) {
            for (Quest q : c.quests()) {
                byKey.put(q.key(), q);
                if (leftOut.test(q)) skipped.add(q.key());
            }
        }
        if (skipped.isEmpty()) return book;
        List<Chapter> out = new ArrayList<>();
        for (Chapter c : book) {
            List<Quest> kept = new ArrayList<>();
            for (Quest q : c.quests()) {
                if (skipped.contains(q.key())) continue;
                java.util.Set<String> needs = new java.util.LinkedHashSet<>();
                for (String need : q.needs()) bridge(need, byKey, skipped, needs, new java.util.HashSet<>());
                kept.add(new Quest(q.chapter(), q.id(), List.copyOf(needs), q.goal(), q.item(), q.tag(), q.count()));
            }
            if (!kept.isEmpty()) out.add(new Chapter(c.id(), c.icon(), List.copyOf(kept)));
        }
        return List.copyOf(out);
    }

    /** Adds {@code need} to {@code needs}, or for a left-out quest, what it needs (and so on through left-out quests). */
    private static void bridge(String need, java.util.Map<String, Quest> byKey, java.util.Set<String> skipped, java.util.Set<String> needs,
                               java.util.Set<String> seen) {
        if (!skipped.contains(need)) {
            needs.add(need);
            return;
        }
        if (!seen.add(need)) return; // a loop of needs (which the game test rules out)
        Quest q = byKey.get(need);
        if (q != null) for (String further : q.needs()) bridge(further, byKey, skipped, needs, seen);
    }

    public static Quest find(String key) {
        for (Chapter c : chapters()) for (Quest q : c.quests()) if (q.key().equals(key)) return q;
        return null;
    }

    public static int totalQuests() {
        int n = 0;
        for (Chapter c : chapters()) n += c.quests().size();
        return n;
    }

    private static List<Chapter> load() {
        List<Chapter> out = new ArrayList<>();
        try (InputStream in = QuestBook.class.getResourceAsStream("/data/nexium/quests.json")) {
            if (in == null) throw new IOException("quests.json is missing");
            JsonObject root = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), JsonObject.class);
            for (var ce : root.getAsJsonArray("chapters")) {
                JsonObject c = ce.getAsJsonObject();
                String chapterId = c.get("id").getAsString();
                List<Quest> quests = new ArrayList<>();
                for (var qe : c.getAsJsonArray("quests")) {
                    JsonObject q = qe.getAsJsonObject();
                    // An optional "tag" lets any item in that item tag count as well as the named item
                    TagKey<Item> tag = q.has("tag") ? TagKey.create(Registries.ITEM, Identifier.parse(q.get("tag").getAsString())) : null;
                    // A need without a chapter is a quest of this one
                    List<String> needs = new ArrayList<>();
                    if (q.has("needs")) for (var n : q.getAsJsonArray("needs")) {
                        String need = n.getAsString();
                        needs.add(need.contains(".") ? need : chapterId + "." + need);
                    }
                    quests.add(new Quest(chapterId, q.get("id").getAsString(), List.copyOf(needs), Goal.valueOf(q.get("goal").getAsString().toUpperCase(java.util.Locale.ROOT)),
                            item(q.get("item").getAsString()), tag, q.get("count").getAsInt()));
                }
                out.add(new Chapter(chapterId, item(c.get("icon").getAsString()), List.copyOf(quests)));
            }
        } catch (IOException | JsonParseException | IllegalArgumentException | NullPointerException e) {
            Nexium.LOG.error("Could not read the quests", e);
        }
        for (String problem : problems(out)) Nexium.LOG.error("Quest book: {}", problem);
        return List.copyOf(out);
    }

    /**
     * What is wrong with the needs of these chapters: a need that names no quest, or quests that need each other in a loop (which
     * would never open). Empty when the web is sound; a game test keeps it so.
     */
    public static List<String> problems(List<Chapter> chapters) {
        java.util.Map<String, Quest> byKey = new java.util.LinkedHashMap<>();
        for (Chapter c : chapters) for (Quest q : c.quests()) byKey.put(q.key(), q);
        List<String> out = new ArrayList<>();
        for (Quest q : byKey.values()) {
            for (String need : q.needs()) if (!byKey.containsKey(need)) out.add(q.key() + " needs " + need + ", which is not a quest");
        }
        // Depth-first walk: a quest met again while its own needs are being walked is in a loop
        java.util.Map<String, Integer> state = new java.util.HashMap<>();
        for (String key : byKey.keySet()) loop(key, byKey, state, out);
        return out;
    }

    private static void loop(String key, java.util.Map<String, Quest> byKey, java.util.Map<String, Integer> state, List<String> out) {
        Integer s = state.get(key);
        if (s != null) {
            if (s == 1) out.add(key + " needs itself, through a loop of needs");
            return;
        }
        Quest q = byKey.get(key);
        if (q == null) return;
        state.put(key, 1);
        for (String need : q.needs()) loop(need, byKey, state, out);
        state.put(key, 2);
    }

    /** Where a quest sits on its chapter's map: a column (how many of its chapter's quests come before it, in the longest line) and a row (may be a half). */
    public record Spot(int column, float row) {}

    /**
     * Lays a chapter out as a map, left to right: a quest's column is one past the furthest of the quests of its chapter that it needs, so
     * every link runs to the right. Each quest hangs off the first quest of its chapter it needs, the quests that hang off one quest
     * take the rows next to each other, and a quest sits level with the middle of the quests that hang off it. Quests that need nothing in
     * the chapter (those open from the start, and those that only wait on other chapters) start at the left, in the file's order.
     */
    public static java.util.Map<Quest, Spot> layout(Chapter chapter) {
        java.util.Map<String, Quest> byKey = new java.util.HashMap<>();
        for (Quest q : chapter.quests()) byKey.put(q.key(), q);
        java.util.Map<Quest, Integer> columns = new java.util.HashMap<>();
        for (Quest q : chapter.quests()) column(q, byKey, columns, 0);
        java.util.Map<Quest, List<Quest>> hanging = new java.util.LinkedHashMap<>();
        List<Quest> starts = new ArrayList<>();
        for (Quest q : chapter.quests()) {
            Quest parent = null;
            for (String need : q.needs()) if (byKey.containsKey(need)) { parent = byKey.get(need); break; }
            if (parent == null) starts.add(q);
            else hanging.computeIfAbsent(parent, p -> new ArrayList<>()).add(q);
        }
        java.util.Map<Quest, Spot> out = new java.util.LinkedHashMap<>();
        int[] next = {0};
        for (Quest q : starts) place(q, hanging, columns, out, next);
        return out;
    }

    private static int column(Quest q, java.util.Map<String, Quest> byKey, java.util.Map<Quest, Integer> columns, int depth) {
        Integer known = columns.get(q);
        if (known != null) return known;
        int column = 0;
        // A loop in the needs (which the game test rules out) stops at the chapter's size instead of going round for ever
        if (depth <= byKey.size()) {
            for (String need : q.needs()) {
                Quest n = byKey.get(need);
                if (n != null) column = Math.max(column, column(n, byKey, columns, depth + 1) + 1);
            }
        }
        columns.put(q, column);
        return column;
    }

    private static void place(Quest q, java.util.Map<Quest, List<Quest>> hanging, java.util.Map<Quest, Integer> columns, java.util.Map<Quest, Spot> out, int[] next) {
        if (out.containsKey(q)) return;
        List<Quest> kids = hanging.getOrDefault(q, List.of());
        if (kids.isEmpty()) {
            out.put(q, new Spot(columns.get(q), next[0]++));
            return;
        }
        out.put(q, new Spot(columns.get(q), 0));
        for (Quest k : kids) place(k, hanging, columns, out, next);
        out.put(q, new Spot(columns.get(q), (out.get(kids.getFirst()).row() + out.get(kids.getLast()).row()) / 2));
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
    }

    private QuestBook() {}
}
