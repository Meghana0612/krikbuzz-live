package com.krikbuzz.match;

import com.krikbuzz.ai.AskService;
import com.krikbuzz.auth.AuthService;
import com.krikbuzz.common.ApiException;
import com.krikbuzz.domain.Ball;
import com.krikbuzz.domain.RateLimiter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    public record Prediction(Integer innings, Integer over, String bucket) {}

    public record Question(String question) {}

    private final AuthService auth;
    private final MatchRepository repo;
    private final MatchService matches;
    private final AskService ask;
    private final JdbcClient db;
    private final RateLimiter asks = new RateLimiter(10, 60_000, System::currentTimeMillis);

    public MatchController(AuthService auth, MatchRepository repo, MatchService matches, AskService ask, JdbcClient db) {
        this.auth = auth;
        this.repo = repo;
        this.matches = matches;
        this.ask = ask;
        this.db = db;
    }

    @GetMapping
    public Map<String, Object> list() {
        return Map.of("matches", db.sql("SELECT id, title, 'live' AS status, last_seq AS lastSeq FROM matches")
                .query().listOfRows());
    }

    /** Snapshot for first paint: the current match's balls and any innings summaries. */
    @GetMapping("/{id}")
    public Map<String, Object> one(@PathVariable String id) {
        MatchRepository.State s = repo.state(id);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", id);
        out.put("cycle", s.cycle());
        out.put("balls", repo.cycleBalls(id, s.cycle()).stream().map(b -> Json.ball(id, b)).toList());
        out.put("summaries", db.sql("SELECT innings, text FROM summaries WHERE match_id=? AND cycle=? ORDER BY innings")
                .params(id, s.cycle()).query().listOfRows());
        return out;
    }

    @GetMapping("/{id}/balls")
    public Map<String, Object> balls(@PathVariable String id, @RequestParam(defaultValue = "0") long since) {
        repo.state(id);
        List<Ball> balls = repo.since(id, since, Integer.MAX_VALUE);
        return Map.of("balls", balls.stream().map(b -> Json.ball(id, b)).toList());
    }

    @PostMapping("/{id}/predictions")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> predict(@PathVariable String id, @RequestBody Prediction p,
                                       @RequestHeader(value = "Authorization", required = false) String token) {
        var user = auth.require(token);
        matches.predict(id, user.id(), p.innings(), p.over(), p.bucket());
        return Map.of("innings", p.innings(), "over", p.over(), "bucket", p.bucket());
    }

    @GetMapping("/{id}/predictions/me")
    public Map<String, Object> mine(@PathVariable String id,
                                    @RequestHeader(value = "Authorization", required = false) String token) {
        return Map.of("predictions", matches.myPredictions(id, auth.require(token).id()));
    }

    @GetMapping("/{id}/leaderboard")
    public Map<String, Object> leaderboard(@PathVariable String id) {
        return Map.of("leaderboard", matches.leaderboard(id));
    }

    @PostMapping("/{id}/ask")
    public Map<String, String> ask(@PathVariable String id, @RequestBody Question q,
                                   @RequestHeader(value = "Authorization", required = false) String token) {
        var user = auth.require(token);
        if (q.question() == null || q.question().isBlank() || q.question().length() > 200)
            throw new ApiException(400, "Ask a question of up to 200 characters");
        if (!asks.tryAcquire("" + user.id())) throw new ApiException(429, "Too many questions. Wait a minute.");
        return Map.of("answer", ask.answer(id, q.question()));
    }

    @PostMapping("/{id}/simulate")
    public Map<String, Object> simulate(@PathVariable String id,
                                        @RequestHeader(value = "Authorization", required = false) String token) {
        auth.requireAdmin(token);
        return Map.of("balls", List.of(Json.ball(id, matches.bowl(id))));
    }
}
