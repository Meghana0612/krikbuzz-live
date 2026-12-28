package com.krikbuzz.domain;

/** One delivery. over is 1..20, ball is the legal-ball number within the over. */
public record Ball(long seq, int cycle, int innings, int over, int ball,
                   String batter, String nonStriker, String bowler,
                   int runsBat, int extras, String extraType, String wicketType,
                   int scoreRuns, int scoreWickets, int scoreLegalBalls,
                   String commentary, long ts) {

    public int runs() { return runsBat + extras; }

    public boolean legal() { return !"wide".equals(extraType) && !"noball".equals(extraType); }

    public boolean wicket() { return wicketType != null; }

    public Ball withSeq(long newSeq, int newCycle, long newTs) {
        return new Ball(newSeq, newCycle, innings, over, ball, batter, nonStriker, bowler, runsBat, extras,
                extraType, wicketType, scoreRuns, scoreWickets, scoreLegalBalls, commentary, newTs);
    }

    public Ball withCommentary(String line) {
        return new Ball(seq, cycle, innings, over, ball, batter, nonStriker, bowler, runsBat, extras,
                extraType, wicketType, scoreRuns, scoreWickets, scoreLegalBalls, line, ts);
    }
}
