package io.github.glw011.ffnn.app.document;

import java.util.Optional;

/** Rules for network names (FR-24), also used for dataset names: 1-40 letters, digits, spaces, '-' or '_'. */
public final class NameValidator {
    public static final int MAX_LENGTH = 40;

    private NameValidator() {}

    /** A friendly explanation of what's wrong with {@code name}, or empty if it's fine. */
    public static Optional<String> problem(String name) {
        return problem(name, "network");
    }

    /**
     * The same rules for naming something else.
     *
     * @param thing what is being named, e.g. "dataset", used in "Give your dataset a name."
     */
    public static Optional<String> problem(String name, String thing) {
        if (name == null || name.isEmpty()) return Optional.of("Give your " + thing + " a name.");
        if (name.length() > MAX_LENGTH) {
            return Optional.of("Names can be at most " + MAX_LENGTH + " characters (this one has " + name.length() + ").");
        }
        if (name.isBlank()) return Optional.of("A name needs at least one letter or number.");
        if (Character.isWhitespace(name.charAt(0)) || Character.isWhitespace(name.charAt(name.length() - 1))) {
            return Optional.of("Names can't start or end with a space.");
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == ' ' || c == '-' || c == '_';
            if (!ok) {
                return Optional.of("Names can only use letters, numbers, spaces, - and _. Remove the '" + c + "'.");
            }
        }
        return Optional.empty();
    }

    public static boolean isValid(String name) {
        return problem(name).isEmpty();
    }

    /** @throws IllegalArgumentException with the friendly message if invalid */
    public static String requireValid(String name) {
        problem(name).ifPresent(p -> { throw new IllegalArgumentException(p); });
        return name;
    }
}
