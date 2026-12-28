package com.krikbuzz.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class DomainTest {

    static List<Ball> match(long seed) {
        MatchSimulator sim = new MatchSimulator(new Random(seed));
        List<Ball> balls = new ArrayList<>();
        for (Ball b = sim.next(balls); b != null; b = sim.next(balls)) balls.add(b.withSeq(balls.size() + 1, 1, 0));
        return balls;
    }

    @Test
    void scorecardIsCorrectToTheBall() {
        for (long seed = 0; seed < 200; seed++) {
            List<Ball> all = match(seed);
            for (int innings = 1; innings <= 2; innings++) {
                int i = innings, runs = 0, wickets = 0, legal = 0;
                for (Ball b : all.stream().filter(x -> x.innings() == i).toList()) {
                    assertEquals(legal / 6 + 1, b.over());
                    runs += b.runs();
                    wickets += b.wicket() ? 1 : 0;
                    legal += b.legal() ? 1 : 0;
                    assertEquals(runs, b.scoreRuns());
                    assertEquals(wickets, b.scoreWickets());
                    assertEquals(legal, b.scoreLegalBalls());
                    assertFalse(b.batter().equals(b.nonStriker()));
                }
                assertTrue(wickets <= 10 && legal <= 120);
            }
        }
    }

    @Test
    void oversAndRunRate() {
        assertEquals("3.2", Stats.overs(20));
        assertEquals(9.0, Stats.runRate(30, 20));
        assertEquals(0.0, Stats.runRate(1, 0));
    }

    @Test
    void predictionScoringAndLocking() {
        assertEquals(10, PredictionRules.points("0-5", 5));
        assertEquals(3, PredictionRules.points("0-5", 6));
        assertEquals(0, PredictionRules.points("0-5", 11));
        assertEquals(3, PredictionRules.points("11+", 10));
        assertTrue(PredictionRules.locked(1, 3, 1, 3));
        assertFalse(PredictionRules.locked(1, 4, 1, 3));
        assertFalse(PredictionRules.locked(2, 1, 1, 20));
        assertTrue(PredictionRules.locked(1, 20, 2, 1));
    }

    @Test
    void rateLimitIsFivePerTenSeconds() {
        long[] now = {0};
        RateLimiter limiter = new RateLimiter(5, 10_000, () -> now[0]);
        for (int i = 0; i < 5; i++) assertTrue(limiter.tryAcquire("u"));
        assertFalse(limiter.tryAcquire("u"));
        assertTrue(limiter.tryAcquire("other"));
        now[0] = 10_000;
        assertTrue(limiter.tryAcquire("u"));
    }

    @Test
    void passwordsAndTokens() {
        String hash = Security.hashPassword("correct horse");
        assertTrue(Security.verifyPassword("correct horse", hash));
        assertFalse(Security.verifyPassword("wrong horse", hash));
        Security s = new Security("x".repeat(32));
        String token = s.issue(7, "fan", 1000);
        assertEquals(7, s.verify(token, 500).orElseThrow().userId());
        assertTrue(s.verify(token, 2000).isEmpty());
        assertTrue(new Security("y".repeat(32)).verify(token, 500).isEmpty());
        assertTrue(s.verify("junk", 0).isEmpty());
    }

    @Test
    void askIsGroundedAndRefuses() {
        List<Ball> all = match(3);
        String top = AskEngine.answer(AskEngine.classify("Who is the top scorer?"), all);
        int best = Stats.batting(all).values().stream().mapToInt(Stats.Batting::runs).max().orElseThrow();
        assertTrue(top.endsWith("with " + best + " runs."), top);
        assertEquals(AskEngine.Type.SCORE, AskEngine.classify("What is the score?").type());
        assertEquals(AskEngine.Type.PLAYER_BATTING, AskEngine.classify("How many runs has Mehta scored?").type());
        assertEquals(AskEngine.Type.OVER_RUNS, AskEngine.classify("how many runs in over 5").type());
        for (String q : List.of("Who will win?", "What is Kohli's career average?", "how many runs did kohli score",
                "what's the weather", "Who took the most catches?")) {
            assertEquals(AskEngine.REFUSAL, AskEngine.answer(AskEngine.classify(q), all), q);
        }
    }

    @Test
    void groundingRejectsInventions() {
        Ball b = new Ball(1, 1, 1, 1, 1, "Aarav Mehta", "Kabir Shah", "Imran Baig", 4, 0, null, null, 4, 0, 1, null, 0);
        assertTrue(Grounding.commentaryOk("Aarav Mehta drives Imran Baig for FOUR!", b));
        assertFalse(Grounding.commentaryOk("That takes Mehta to 57!", b));
        assertFalse(Grounding.commentaryOk("A huge six!", b));
        assertFalse(Grounding.commentaryOk("Caught at slip!", b));
        assertFalse(Grounding.commentaryOk("Sai Reddy chases it to the rope.", b));
        assertFalse(Grounding.commentaryOk("That brings up a fifty.", b));
        assertTrue(Grounding.commentaryOk(Grounding.template(b), b));
    }

    @Test
    void moderation() {
        assertTrue(ProfanityFilter.isAbusive("you 1diot"));
        assertFalse(ProfanityFilter.isAbusive("What a shot from Scunthorpe!"));
    }

    @Test
    void reconnectReplaysEveryMissedBallBeforeLiveOnesAndFillsGaps() throws InterruptedException {
        List<Subscriber.Message> db = new ArrayList<>();
        for (int i = 1; i <= 1205; i++) db.add(new Subscriber.Message(i, "" + i));
        List<String> got = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch done = new CountDownLatch(1210 - 100);
        Subscriber s = new Subscriber(json -> { got.add(json); done.countDown(); },
                after -> {
                    synchronized (db) {
                        return db.stream().filter(m -> m.seq() > after).limit(Subscriber.PAGE).toList();
                    }
                },
                100L, () -> 1205, () -> {});
        s.offer(1205, "1205"); // live duplicate that arrives before the replay has run
        s.start();
        synchronized (db) {
            for (int i = 1206; i <= 1210; i++) db.add(new Subscriber.Message(i, "" + i));
        }
        s.offer(1210, "1210"); // 1206..1209 were never published to this socket
        assertTrue(done.await(5, TimeUnit.SECONDS));
        s.stop();
        List<String> expected = new ArrayList<>();
        for (int i = 101; i <= 1210; i++) expected.add("" + i);
        assertEquals(expected, got);
    }
}
