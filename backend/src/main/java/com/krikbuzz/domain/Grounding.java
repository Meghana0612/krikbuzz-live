package com.krikbuzz.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Guardrail for LLM text: rejects numbers, outcomes or players that are not in the source data. */
public final class Grounding {
    private static final List<String> WORDS = List.of("zero", "one", "two", "three", "four", "five", "six", "seven",
            "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen",
            "eighteen", "nineteen", "twenty");
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final Pattern BIG_WORDS = Pattern.compile(
            "\\b(thirty|forty|fifty|sixty|seventy|eighty|ninety|hundred|century|half-century|dozen|hat-?trick)\\b");

    private Grounding() {}

    public static Set<Integer> numbersIn(String text) {
        Set<Integer> found = new HashSet<>();
        Matcher m = DIGITS.matcher(text);
        while (m.find()) found.add(Integer.parseInt(m.group().length() > 9 ? "999999999" : m.group()));
        for (String token : text.toLowerCase(Locale.ROOT).split("[^a-z]+")) {
            // "one" is too often a pronoun to treat as a figure
            int n = WORDS.indexOf(token);
            if (n >= 0 && n != 1) found.add(n);
        }
        return found;
    }

    public static boolean numbersGrounded(String text, String source) {
        return numbersIn(source).containsAll(numbersIn(text))
                && !BIG_WORDS.matcher(text.toLowerCase(Locale.ROOT)).find();
    }

    public static boolean commentaryOk(String line, Ball ball) {
        if (line == null || line.isBlank() || line.length() > 200 || line.contains("\n")) return false;
        String t = line.toLowerCase(Locale.ROOT);
        if (!numbersGrounded(line, ball.runs() + " " + ball.runsBat())) return false;
        if (!ball.wicket() && t.matches(".*\\b(wicket|clean bowled|caught|lbw|dismissed|run out|stumped|is out)\\b.*")) return false;
        if (ball.runsBat() != 6 && t.matches(".*\\b(six|maximum)\\b.*")) return false;
        if (ball.runsBat() != 4 && t.matches(".*\\bfour\\b.*")) return false;
        if (ball.runsBat() < 4 && t.matches(".*\\b(boundary|fence|rope)\\b.*")) return false;
        for (String player : Teams.allPlayers()) {
            if (player.equals(ball.batter()) || player.equals(ball.bowler())) continue;
            if (line.contains(player)) return false;
        }
        return true;
    }

    /** Deterministic line: always correct, used until (or unless) the LLM supplies a better one. */
    public static String template(Ball b) {
        String who = b.bowler() + " to " + b.batter() + ", ";
        if (b.wicket()) return who + "OUT! " + b.batter() + " is " + b.wicketType() + ".";
        if ("wide".equals(b.extraType())) return who + "wide.";
        if ("noball".equals(b.extraType())) return who + "no ball, " + b.runs() + " added.";
        if ("legbye".equals(b.extraType())) return who + "a leg bye.";
        return who + switch (b.runsBat()) {
            case 0 -> "no run.";
            case 1 -> "a single.";
            case 4 -> "FOUR!";
            case 6 -> "SIX!";
            default -> b.runsBat() + " runs.";
        };
    }
}
