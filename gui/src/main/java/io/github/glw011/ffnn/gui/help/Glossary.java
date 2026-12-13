package io.github.glw011.ffnn.gui.help;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import io.github.glw011.ffnn.gui.support.Messages;

/**
 * The glossary's words, read from the message bundle (FR-96): {@code glossary.order} lists the ids, and each
 * has {@code glossary.<id>.term} and {@code glossary.<id>.text}. Adding a word needs no code.
 */
public final class Glossary {
    public record Entry(String id, String term, String text) {
        public boolean matches(String query) {
            String q = query.trim().toLowerCase(Locale.ROOT);
            return q.isEmpty() || term.toLowerCase(Locale.ROOT).contains(q) || text.toLowerCase(Locale.ROOT).contains(q);
        }

        @Override public String toString() { return term; }
    }

    private final List<Entry> entries;

    public Glossary(Messages m) {
        entries = Arrays.stream(m.get("glossary.order").split(","))
                .map(String::trim)
                .filter(id -> !id.isEmpty())
                .map(id -> new Entry(id, m.get("glossary." + id + ".term"), m.get("glossary." + id + ".text")))
                .toList();
    }

    public List<Entry> entries() { return entries; }

    /** Words whose name matches come first, then words that only mention it in their explanation. */
    public List<Entry> search(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Entry> byTerm = entries.stream().filter(e -> e.term().toLowerCase(Locale.ROOT).contains(q)).toList();
        List<Entry> byText = entries.stream().filter(e -> !byTerm.contains(e) && e.matches(q)).toList();
        return java.util.stream.Stream.concat(byTerm.stream(), byText.stream()).toList();
    }
}
