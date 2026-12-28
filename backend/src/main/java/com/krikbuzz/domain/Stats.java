package com.krikbuzz.domain;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Every number the app shows or says is computed here from stored balls. */
public final class Stats {
    private Stats() {}

    public record Batting(int runs, int balls, int fours, int sixes, boolean out) {}

    public record Bowling(int wickets, int runs, int legalBalls) {}

    public static String overs(int legalBalls) { return legalBalls / 6 + "." + legalBalls % 6; }

    public static double runRate(int runs, int legalBalls) {
        return legalBalls == 0 ? 0 : Math.round(runs * 600.0 / legalBalls) / 100.0;
    }

    /** First-innings total plus one. */
    public static int target(List<Ball> balls) {
        int first = 0;
        for (Ball b : balls) if (b.innings() == 1) first = b.scoreRuns();
        return first + 1;
    }

    public static Map<String, Batting> batting(List<Ball> balls) {
        Map<String, Batting> out = new LinkedHashMap<>();
        for (Ball b : balls) {
            Batting p = out.getOrDefault(b.batter(), new Batting(0, 0, 0, 0, false));
            out.put(b.batter(), new Batting(p.runs() + b.runsBat(),
                    p.balls() + ("wide".equals(b.extraType()) ? 0 : 1),
                    p.fours() + (b.runsBat() == 4 ? 1 : 0),
                    p.sixes() + (b.runsBat() == 6 ? 1 : 0),
                    p.out() || b.wicket()));
        }
        return out;
    }

    public static Map<String, Bowling> bowling(List<Ball> balls) {
        Map<String, Bowling> out = new LinkedHashMap<>();
        for (Ball b : balls) {
            Bowling p = out.getOrDefault(b.bowler(), new Bowling(0, 0, 0));
            int conceded = "legbye".equals(b.extraType()) || "bye".equals(b.extraType()) ? b.runsBat() : b.runs();
            int wicket = b.wicket() && !"run out".equals(b.wicketType()) ? 1 : 0;
            out.put(b.bowler(), new Bowling(p.wickets() + wicket, p.runs() + conceded,
                    p.legalBalls() + (b.legal() ? 1 : 0)));
        }
        return out;
    }

    public static int overRuns(List<Ball> balls, int innings, int over) {
        return balls.stream().filter(b -> b.innings() == innings && b.over() == over).mapToInt(Ball::runs).sum();
    }

    /** Plain-text facts for an innings; used for the summary and as its grounding source. */
    public static String inningsFacts(List<Ball> balls, int innings) {
        List<Ball> in = balls.stream().filter(b -> b.innings() == innings).toList();
        Ball last = in.getLast();
        String bats = batting(in).entrySet().stream()
                .sorted((a, b) -> b.getValue().runs() - a.getValue().runs()).limit(3)
                .map(e -> e.getKey() + " " + e.getValue().runs() + " off " + e.getValue().balls())
                .collect(Collectors.joining("; "));
        String bowls = bowling(in).entrySet().stream()
                .sorted((a, b) -> b.getValue().wickets() - a.getValue().wickets()).limit(2)
                .map(e -> e.getKey() + " " + e.getValue().wickets() + " for " + e.getValue().runs())
                .collect(Collectors.joining("; "));
        return Teams.batting(innings) + " scored " + last.scoreRuns() + " for " + last.scoreWickets() + " in "
                + overs(last.scoreLegalBalls()) + " overs. Batting: " + bats + ". Bowling: " + bowls + ".";
    }
}
