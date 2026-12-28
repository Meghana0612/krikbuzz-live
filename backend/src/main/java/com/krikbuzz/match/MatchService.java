package com.krikbuzz.match;

import com.krikbuzz.ai.CommentaryService;
import com.krikbuzz.common.ApiException;
import com.krikbuzz.domain.Ball;
import com.krikbuzz.domain.Grounding;
import com.krikbuzz.domain.MatchSimulator;
import com.krikbuzz.domain.PredictionRules;
import com.krikbuzz.domain.Stats;
import com.krikbuzz.live.Publisher;
import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class MatchService {

    private record Result(Ball ball, boolean overDone, List<Ball> inningsDone) {}

    private final MatchRepository repo;
    private final JdbcClient db;
    private final TransactionTemplate tx;
    private final Publisher publisher;
    private final CommentaryService commentary;
    private final Json json;
    private final MatchSimulator simulator = new MatchSimulator(new SecureRandom());

    public MatchService(MatchRepository repo, JdbcClient db, TransactionTemplate tx, Publisher publisher,
                        CommentaryService commentary, Json json) {
        this.repo = repo;
        this.db = db;
        this.tx = tx;
        this.publisher = publisher;
        this.commentary = commentary;
        this.json = json;
    }

    /** Bowls one ball: store, score predictions, then fan out. Nothing here waits for the LLM. */
    public Ball bowl(String matchId) {
        Result result = tx.execute(status -> {
            MatchRepository.State state = repo.lock(matchId);
            int cycle = state.cycle();
            List<Ball> balls = repo.cycleBalls(matchId, cycle);
            Ball next = simulator.next(balls);
            if (next == null) { // match over: the demo loops
                cycle++;
                balls = new java.util.ArrayList<>();
                next = simulator.next(balls);
            }
            long seq = state.lastSeq() + 1;
            Ball stored = next.withSeq(seq, cycle, System.currentTimeMillis());
            Ball ball = stored.withCommentary(Grounding.template(stored));
            repo.insert(matchId, ball);
            repo.save(matchId, new MatchRepository.State(cycle, seq, ball.innings(), ball.over()));

            List<Ball> all = new java.util.ArrayList<>(balls);
            all.add(ball);
            boolean inningsDone = MatchSimulator.inningsOver(all, ball);
            boolean overDone = inningsDone || (ball.legal() && ball.scoreLegalBalls() % 6 == 0);
            if (overDone) score(matchId, ball, Stats.overRuns(all, ball.innings(), ball.over()));
            return new Result(ball, overDone, inningsDone ? all : null);
        });

        Ball ball = result.ball();
        publisher.publish(matchId, ball.seq(), json.write(Json.ball(matchId, ball)));
        if (result.overDone()) publisher.publish(matchId, 0, json.write(Map.of("type", "leaderboard")));
        commentary.enqueue(matchId, ball);
        if (result.inningsDone() != null) commentary.summarise(matchId, ball.cycle(), ball.innings(), result.inningsDone());
        return ball;
    }

    private void score(String matchId, Ball ball, int runs) {
        for (String bucket : PredictionRules.BUCKETS) {
            db.sql("UPDATE predictions SET points=? WHERE match_id=? AND cycle=? AND innings=? AND over_no=? AND bucket=?")
                    .params(PredictionRules.points(bucket, runs), matchId, ball.cycle(), ball.innings(), ball.over(), bucket)
                    .update();
        }
    }

    public void predict(String matchId, long userId, Integer innings, Integer over, String bucket) {
        if (innings == null || over == null || innings < 1 || innings > 2 || over < 1 || over > MatchSimulator.OVERS)
            throw new ApiException(400, "innings must be 1-2 and over 1-20");
        if (bucket == null || !PredictionRules.BUCKETS.contains(bucket))
            throw new ApiException(400, "bucket must be 0-5, 6-10 or 11+");
        tx.executeWithoutResult(status -> {
            MatchRepository.State s = repo.lock(matchId);
            if (PredictionRules.locked(innings, over, s.startedInnings(), s.startedOver()))
                throw new ApiException(409, "That over has already started. Predictions are locked.");
            try {
                db.sql("INSERT INTO predictions(match_id,user_id,cycle,innings,over_no,bucket) VALUES(?,?,?,?,?,?)")
                        .params(matchId, userId, s.cycle(), innings, over, bucket).update();
            } catch (DuplicateKeyException dup) {
                throw new ApiException(409, "You already predicted that over");
            }
        });
    }

    public List<Map<String, Object>> myPredictions(String matchId, long userId) {
        return db.sql("SELECT innings, over_no AS `over`, bucket, points FROM predictions "
                        + "WHERE match_id=? AND user_id=? AND cycle=? ORDER BY id DESC")
                .params(matchId, userId, repo.state(matchId).cycle()).query().listOfRows();
    }

    public List<Map<String, Object>> leaderboard(String matchId) {
        repo.state(matchId); // 404 for unknown matches
        return db.sql("SELECT u.id AS userId, u.name AS name, COALESCE(SUM(p.points),0) AS points, "
                        + "COUNT(p.points) AS scored FROM predictions p JOIN users u ON u.id=p.user_id "
                        + "WHERE p.match_id=? GROUP BY u.id, u.name ORDER BY points DESC, scored ASC, u.id LIMIT 50")
                .param(matchId).query().listOfRows();
    }
}
