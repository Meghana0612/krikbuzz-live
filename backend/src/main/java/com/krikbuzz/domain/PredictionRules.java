package com.krikbuzz.domain;

import java.util.List;

public final class PredictionRules {
    public static final List<String> BUCKETS = List.of("0-5", "6-10", "11+");

    private PredictionRules() {}

    public static String bucketFor(int runs) { return runs <= 5 ? "0-5" : runs <= 10 ? "6-10" : "11+"; }

    /** 10 for the right bucket, 3 for a neighbouring one, otherwise 0. */
    public static int points(String predicted, int runs) {
        int gap = Math.abs(BUCKETS.indexOf(predicted) - BUCKETS.indexOf(bucketFor(runs)));
        return gap == 0 ? 10 : gap == 1 ? 3 : 0;
    }

    /** An over is locked once its first delivery is bowled, as are all overs before it. */
    public static boolean locked(int innings, int over, int startedInnings, int startedOver) {
        return innings < startedInnings || (innings == startedInnings && over <= startedOver);
    }
}
