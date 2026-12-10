package net.nexium.terminal;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a terminal's search box means. The text is split into words, and an entry shows only if every word matches:
 * <ul>
 *   <li>{@code iron} (a plain word): the name contains it;</li>
 *   <li>{@code @mod}: the mod's id contains it ({@code @minecraft});</li>
 *   <li>{@code #tag}: one of its item tags (or fluid tags) contains it ({@code #logs}, {@code #minecraft:planks});</li>
 *   <li>{@code $text}: its tooltip contains it ({@code $fire resistance} needs quotes: {@code $"fire resistance"});</li>
 *   <li>a leading {@code -} turns a word around: {@code -@minecraft} leaves vanilla out;</li>
 *   <li>double quotes keep a phrase together: {@code "iron ingot"}.</li>
 * </ul>
 * These are the prefixes EMI uses. Nothing here touches the game, so it can be tested on its own.
 */
public final class TerminalQuery {
    public enum Kind { NAME, MOD, TAG, TOOLTIP }

    /** One word of a search: what it looks at, the (lower case) text and whether it must NOT match. */
    public record Term(Kind kind, String text, boolean negated) {}

    /** What the words are matched against. The tags and the tooltip are asked for only when a word needs them. */
    public interface Subject {
        /** The display name, lower case. */
        String name();

        /** The namespace (mod id) of the registry name, lower case. */
        String namespace();

        /** Whether one of its tags has an id that contains {@code text} (lower case). */
        boolean hasTag(String text);

        /** Whether its tooltip contains {@code text} (lower case). */
        boolean tooltipHas(String text);
    }

    private static final TerminalQuery EMPTY = new TerminalQuery(List.of());

    private final List<Term> terms;

    private TerminalQuery(List<Term> terms) {
        this.terms = terms;
    }

    public static TerminalQuery parse(String raw) {
        if (raw == null || raw.isBlank()) return EMPTY;
        String s = raw.toLowerCase(Locale.ROOT);
        int n = s.length();
        List<Term> terms = new ArrayList<>();
        int i = 0;
        while (i < n) {
            while (i < n && Character.isWhitespace(s.charAt(i))) i++;
            if (i >= n) break;
            boolean negated = false;
            if (s.charAt(i) == '-') {
                // A lone "-" is a word still being typed: it matches everything for now
                if (i + 1 >= n || Character.isWhitespace(s.charAt(i + 1))) {
                    i++;
                    continue;
                }
                negated = true;
                i++;
            }
            Kind kind = switch (s.charAt(i)) {
                case '@' -> Kind.MOD;
                case '#' -> Kind.TAG;
                case '$' -> Kind.TOOLTIP;
                default -> Kind.NAME;
            };
            if (kind != Kind.NAME) i++;
            StringBuilder text = new StringBuilder();
            if (i < n && s.charAt(i) == '"') {
                i++;
                while (i < n && s.charAt(i) != '"') text.append(s.charAt(i++));
                if (i < n) i++; // the closing quote (left out while still typing)
            } else {
                while (i < n && !Character.isWhitespace(s.charAt(i))) text.append(s.charAt(i++));
            }
            String word = text.toString().trim();
            // A prefix with nothing after it yet ("@", "#") matches everything
            if (!word.isEmpty()) terms.add(new Term(kind, word, negated));
        }
        return terms.isEmpty() ? EMPTY : new TerminalQuery(List.copyOf(terms));
    }

    public List<Term> terms() { return terms; }

    /** A search with no words: everything shows. */
    public boolean isEmpty() { return terms.isEmpty(); }

    /** Whether it has a {@code $} word, which needs every tooltip (the screen builds those only then). */
    public boolean usesTooltips() {
        for (Term term : terms) if (term.kind() == Kind.TOOLTIP) return true;
        return false;
    }

    /** Whether it has a {@code #} word, which needs every tag. */
    public boolean usesTags() {
        for (Term term : terms) if (term.kind() == Kind.TAG) return true;
        return false;
    }

    public boolean matches(Subject subject) {
        for (Term term : terms) {
            boolean hit = switch (term.kind()) {
                case NAME -> subject.name().contains(term.text());
                case MOD -> subject.namespace().contains(term.text());
                case TAG -> subject.hasTag(term.text());
                case TOOLTIP -> subject.tooltipHas(term.text());
            };
            if (hit == term.negated()) return false;
        }
        return true;
    }
}
