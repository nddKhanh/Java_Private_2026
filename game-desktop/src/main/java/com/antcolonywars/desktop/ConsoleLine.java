package com.antcolonywars.desktop;

import java.util.Objects;

/** One line of the Code Studio console and the color it is shown in. */
public record ConsoleLine(Level level, String text) {
    public enum Level {
        /** Compile error or exception: red. */
        ERROR("#c62828"),
        /** Command the server refused: orange. */
        REJECTED("#e65100"),
        /** Step that finished well: green. */
        SUCCESS("#2e7d32"),
        /** Anything else: grey. */
        INFO("#546e7a");

        private final String color;

        Level(String color) {
            this.color = color;
        }

        public String color() {
            return color;
        }
    }

    public ConsoleLine {
        Objects.requireNonNull(level, "level");
        text = text == null ? "" : text;
    }
}
