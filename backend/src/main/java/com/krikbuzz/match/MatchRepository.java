package com.krikbuzz.match;

import com.krikbuzz.domain.Ball;
import com.krikbuzz.domain.Subscriber;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class MatchRepository implements ApplicationRunner {

    public record State(int cycle, long lastSeq, int startedInnings, int startedOver) {}

    private final JdbcClient db;
    private final Json json;

    public MatchRepository(JdbcClient db, Json json) {
        this.db = db;
        this.json = json;
    }

    @Override
    public void run(ApplicationArguments args) {
        db.sql("INSERT IGNORE INTO matches VALUES('demo','Mumbai Monsoons vs Hyderabad Falcons',1,0,1,0)").update();
    }

    public boolean exists(String id) {
        return db.sql("SELECT COUNT(*) FROM matches WHERE id=?").param(id).query(Integer.class).single() > 0;
    }

    public State state(String id) { return state(id, ""); }

    /** Row lock: serialises ball writes and predictions for a match, across instances too. */
    public State lock(String id) { return state(id, " FOR UPDATE"); }

    private State state(String id, String suffix) {
        return db.sql("SELECT cycle,last_seq,started_innings,started_over FROM matches WHERE id=?" + suffix)
                .param(id).query(State.class).optional()
                .orElseThrow(() -> new com.krikbuzz.common.ApiException(404, "No such match"));
    }

    public long lastSeq(String id) { return state(id).lastSeq(); }

    public void save(String id, State s) {
        db.sql("UPDATE matches SET cycle=?,last_seq=?,started_innings=?,started_over=? WHERE id=?")
                .params(s.cycle(), s.lastSeq(), s.startedInnings(), s.startedOver(), id).update();
    }

    public void insert(String id, Ball b) {
        db.sql("INSERT INTO balls(match_id,seq,cycle,innings,over_no,ball_no,batter,non_striker,bowler,runs_bat,extras,"
                        + "extra_type,wicket_type,score_runs,score_wickets,score_legal,commentary,ts) "
                        + "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)")
                .params(id, b.seq(), b.cycle(), b.innings(), b.over(), b.ball(), b.batter(), b.nonStriker(),
                        b.bowler(), b.runsBat(), b.extras(), b.extraType(), b.wicketType(), b.scoreRuns(),
                        b.scoreWickets(), b.scoreLegalBalls(), b.commentary(), b.ts())
                .update();
    }

    public void commentary(String id, long seq, String line) {
        db.sql("UPDATE balls SET commentary=? WHERE match_id=? AND seq=?").params(line, id, seq).update();
    }

    public List<Ball> cycleBalls(String id, int cycle) {
        return db.sql("SELECT * FROM balls WHERE match_id=? AND cycle=? ORDER BY seq").params(id, cycle)
                .query(MatchRepository::map).list();
    }

    public List<Ball> since(String id, long since, int limit) {
        return db.sql("SELECT * FROM balls WHERE match_id=? AND seq>? ORDER BY seq LIMIT ?")
                .params(id, since, limit).query(MatchRepository::map).list();
    }

    public List<Subscriber.Message> page(String id, long since, int limit) {
        return since(id, since, limit).stream()
                .map(b -> new Subscriber.Message(b.seq(), json.write(Json.ball(id, b)))).toList();
    }

    private static Ball map(ResultSet r, int row) throws SQLException {
        return new Ball(r.getLong("seq"), r.getInt("cycle"), r.getInt("innings"), r.getInt("over_no"),
                r.getInt("ball_no"), r.getString("batter"), r.getString("non_striker"), r.getString("bowler"),
                r.getInt("runs_bat"), r.getInt("extras"), r.getString("extra_type"), r.getString("wicket_type"),
                r.getInt("score_runs"), r.getInt("score_wickets"), r.getInt("score_legal"),
                r.getString("commentary"), r.getLong("ts"));
    }
}
