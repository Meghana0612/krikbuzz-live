package com.krikbuzz.domain;

import java.util.List;
import java.util.Random;

/**
 * Stateless apart from randomness: the next ball is derived from the balls already stored,
 * so a server restart continues the same match.
 */
public final class MatchSimulator {
    public static final int OVERS = 20;
    public static final int MAX_WICKETS = 10;

    private final Random random;

    public MatchSimulator(Random random) { this.random = random; }

    /** @param balls all balls of the current cycle in order. @return null when the match is over. */
    public Ball next(List<Ball> balls) {
        int innings = 1;
        if (!balls.isEmpty()) {
            Ball last = balls.getLast();
            innings = last.innings();
            if (inningsOver(balls, last)) {
                if (innings == 2) return null;
                innings = 2;
            }
        }
        int striker = 0, other = 1, nextIn = 2, runs = 0, wickets = 0, legal = 0;
        for (Ball b : balls) {
            if (b.innings() != innings) continue;
            int ran = b.legal() ? b.runsBat() + b.extras() : b.runsBat() + b.extras() - 1;
            if (b.wicket()) striker = nextIn++;
            else if (ran % 2 == 1) { int t = striker; striker = other; other = t; }
            if (b.legal() && b.scoreLegalBalls() % 6 == 0) { int t = striker; striker = other; other = t; }
            runs = b.scoreRuns();
            wickets = b.scoreWickets();
            legal = b.scoreLegalBalls();
        }

        int runsBat = 0, extras = 0;
        String extraType = null, wicketType = null;
        int roll = random.nextInt(100);
        if (roll < 4) { extraType = "wide"; extras = 1; }
        else if (roll < 6) { extraType = "noball"; extras = 1; runsBat = random.nextInt(3); }
        else if (roll < 8) { extraType = "legbye"; extras = 1; }
        else if (roll < 13) { wicketType = pick("bowled", "caught", "caught", "lbw", "run out", "stumped"); }
        else if (roll < 45) { runsBat = 0; }
        else if (roll < 74) { runsBat = 1; }
        else if (roll < 82) { runsBat = 2; }
        else if (roll < 83) { runsBat = 3; }
        else if (roll < 94) { runsBat = 4; }
        else { runsBat = 6; }

        boolean isLegal = !"wide".equals(extraType) && !"noball".equals(extraType);
        List<String> bat = Teams.battingSquad(innings);
        int over = legal / 6 + 1;
        String bowler = Teams.bowlingSquad(innings).get(6 + (over - 1) % 5);
        int ballNo = legal % 6 + 1;

        return new Ball(0, 0, innings, over, ballNo, bat.get(striker), bat.get(other), bowler,
                runsBat, extras, extraType, wicketType,
                runs + runsBat + extras, wickets + (wicketType != null ? 1 : 0), legal + (isLegal ? 1 : 0),
                null, 0);
    }

    /** True when this ball ended its innings (all out, overs done, or target reached). */
    public static boolean inningsOver(List<Ball> balls, Ball last) {
        if (last.scoreWickets() >= MAX_WICKETS || last.scoreLegalBalls() >= OVERS * 6) return true;
        return last.innings() == 2 && last.scoreRuns() >= Stats.target(balls);
    }

    private String pick(String... options) { return options[random.nextInt(options.length)]; }
}
