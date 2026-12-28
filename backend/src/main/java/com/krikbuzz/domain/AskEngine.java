package com.krikbuzz.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "Ask the match". A question is turned into an Intent (by rules, or by the LLM for unusual wording)
 * and the answer is written here from stored balls. The LLM never produces a number.
 */
public final class AskEngine {
    public enum Type { SCORE, TOP_SCORER, TOP_WICKET_TAKER, PLAYER_BATTING, PLAYER_BOWLING, RUN_RATE,
        TARGET, OVER_RUNS, SIXES, FOURS, UNSUPPORTED }

    /** innings 0 = not specified, over 0 = not specified. */
    public record Intent(Type type, String player, int innings, int over) {
        public static Intent unsupported() { return new Intent(Type.UNSUPPORTED, null, 0, 0); }
    }

    public static final String REFUSAL = "I can't answer that from this match's ball-by-ball data. "
            + "Try asking about the score, top scorer, wickets, run rate, target, fours, sixes or a player.";

    private static final Pattern OUT_OF_SCOPE = Pattern.compile("\\b(will|predict|win|won|winner|career|history|ever|"
            + "yesterday|last match|season|ipl|weather|toss|pitch|age|salary|partnership|strike rate|economy|average|"
            + "maiden|powerplay|dot|catch|catches|captain|why|should)\\b");
    private static final Pattern OVER = Pattern.compile("\\bover (?:number )?(\\d{1,2})\\b|\\b(\\d{1,2})(?:st|nd|rd|th) over\\b");

    private AskEngine() {}

    public static boolean outOfScope(String question) {
        return OUT_OF_SCOPE.matcher(question.toLowerCase(Locale.ROOT)).find();
    }

    public static Intent classify(String question) {
        String q = question.toLowerCase(Locale.ROOT).replaceAll("[?!.,]", " ").replaceAll("\\s+", " ").trim();
        if (outOfScope(q)) return Intent.unsupported();
        String player = findPlayer(q);
        int innings = q.matches(".*\\b(first|1st) innings\\b.*") || q.contains("monsoons") ? 1
                : q.matches(".*\\b(second|2nd) innings\\b.*") || q.contains("falcons") ? 2 : 0;
        Matcher m = OVER.matcher(q);
        int over = m.find() ? Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(2)) : 0;
        Type type = Type.UNSUPPORTED;
        if (over > 0) type = player == null && q.matches(".*\\bruns?\\b.*") ? Type.OVER_RUNS : Type.UNSUPPORTED;
        else if (q.matches(".*\\b(top|highest|leading|best) (run )?(scorer|batter|batsman)\\b.*|.*most runs.*")) type = Type.TOP_SCORER;
        else if (q.matches(".*\\b(top|highest|leading|best) (wicket[ -]?taker|bowler)\\b.*|.*most wickets.*")) type = Type.TOP_WICKET_TAKER;
        else if (q.matches(".*\\b(sixes|six count)\\b.*")) type = Type.SIXES;
        else if (q.matches(".*\\b(fours)\\b.*")) type = Type.FOURS;
        else if (player != null && q.matches(".*\\b(wickets?|bowled|bowling|conceded)\\b.*")) type = Type.PLAYER_BOWLING;
        else if (player != null && q.matches(".*\\b(runs?|score|scored|batting|balls|doing)\\b.*")) type = Type.PLAYER_BATTING;
        else if (q.matches(".*\\brun[ -]?rate\\b.*")) type = Type.RUN_RATE;
        else if (q.matches(".*\\b(target|need|needed|chasing|chase)\\b.*")) type = Type.TARGET;
        // Deliberately strict: "how many runs did <unknown player> score" must not return the team score.
        else if (q.matches("(what( is|'s|s)? )?(the )?(current |live )?score( now)?( of .*(monsoons|falcons|innings))?")
                || q.matches("how many (runs|wickets)( have)?( (been scored|fallen|are there|do they have|so far|in the .*innings))+")
                || q.matches("what( is|'s|s)? (the )?(monsoons|falcons)( current)? score")) type = Type.SCORE;
        return new Intent(type, player, innings, over);
    }

    /** Full name, or a first name / surname that belongs to exactly one player. */
    public static String findPlayer(String question) {
        String q = " " + question.toLowerCase(Locale.ROOT).replaceAll("'s\\b", "").replaceAll("[^a-z]+", " ") + " ";
        for (String p : Teams.allPlayers()) if (q.contains(" " + p.toLowerCase(Locale.ROOT) + " ")) return p;
        List<String> matches = new ArrayList<>();
        for (String p : Teams.allPlayers()) {
            for (String part : p.toLowerCase(Locale.ROOT).split(" ")) {
                if (q.contains(" " + part + " ")) matches.add(p);
            }
        }
        return matches.size() == 1 ? matches.getFirst() : null;
    }

    public static String answer(Intent in, List<Ball> all) {
        if (in.type() == Type.UNSUPPORTED) return REFUSAL;
        if (all.isEmpty()) return "No balls have been bowled yet.";
        int current = all.getLast().innings();
        if (in.innings() > current) return "That innings has not started yet.";
        List<Ball> balls = in.innings() == 0 ? all : all.stream().filter(b -> b.innings() == in.innings()).toList();
        int innings = in.innings() == 0 ? current : in.innings();
        Ball last = all.stream().filter(b -> b.innings() == innings).reduce((a, b) -> b).orElseThrow();
        String scope = in.innings() == 0 ? "this match" : "innings " + in.innings();

        return switch (in.type()) {
            case SCORE -> Teams.batting(innings) + " are " + last.scoreRuns() + "/" + last.scoreWickets()
                    + " after " + Stats.overs(last.scoreLegalBalls()) + " overs.";
            case RUN_RATE -> Teams.batting(innings) + "' run rate is "
                    + Stats.runRate(last.scoreRuns(), last.scoreLegalBalls()) + " per over.";
            case TARGET -> current == 1 ? "There is no target yet: the first innings is still in progress."
                    : "The target is " + Stats.target(all) + ". " + Teams.B + " need "
                    + Math.max(0, Stats.target(all) - all.getLast().scoreRuns()) + " more runs.";
            case TOP_SCORER -> {
                Map<String, Stats.Batting> bat = Stats.batting(balls);
                int best = bat.values().stream().mapToInt(Stats.Batting::runs).max().orElse(0);
                String names = String.join(" and ", bat.keySet().stream().filter(p -> bat.get(p).runs() == best).toList());
                yield "Top scorer in " + scope + ": " + names + " with " + best + " runs.";
            }
            case TOP_WICKET_TAKER -> {
                Map<String, Stats.Bowling> bowl = Stats.bowling(balls);
                int best = bowl.values().stream().mapToInt(Stats.Bowling::wickets).max().orElse(0);
                if (best == 0) yield "No bowler has taken a wicket in " + scope + " yet.";
                String names = String.join(" and ", bowl.keySet().stream().filter(p -> bowl.get(p).wickets() == best).toList());
                yield "Most wickets in " + scope + ": " + names + " with " + best + ".";
            }
            case PLAYER_BATTING -> {
                Stats.Batting p = Stats.batting(balls).get(in.player());
                yield p == null ? in.player() + " has not batted in " + scope + "."
                        : in.player() + " has " + p.runs() + " runs from " + p.balls() + " balls ("
                        + (p.out() ? "out" : "not out") + ").";
            }
            case PLAYER_BOWLING -> {
                Stats.Bowling p = Stats.bowling(balls).get(in.player());
                yield p == null ? in.player() + " has not bowled in " + scope + "."
                        : in.player() + " has " + p.wickets() + " wickets for " + p.runs() + " runs in "
                        + Stats.overs(p.legalBalls()) + " overs.";
            }
            case SIXES, FOURS -> {
                int hit = in.type() == Type.SIXES ? 6 : 4;
                long n = balls.stream().filter(b -> b.runsBat() == hit && (in.player() == null || b.batter().equals(in.player()))).count();
                yield (in.player() == null ? "In " + scope + " there have been " : in.player() + " has hit ")
                        + n + (hit == 6 ? " sixes." : " fours.");
            }
            case OVER_RUNS -> {
                boolean bowled = balls.stream().anyMatch(b -> b.innings() == innings && b.over() == in.over());
                yield bowled ? "Over " + in.over() + " of innings " + innings + " went for "
                        + Stats.overRuns(balls, innings, in.over()) + " runs."
                        : "Over " + in.over() + " of innings " + innings + " has not been bowled.";
            }
            case UNSUPPORTED -> REFUSAL;
        };
    }
}
