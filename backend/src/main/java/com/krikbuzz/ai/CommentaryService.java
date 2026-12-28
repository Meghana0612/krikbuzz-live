package com.krikbuzz.ai;

import com.krikbuzz.domain.Ball;
import com.krikbuzz.domain.Grounding;
import com.krikbuzz.domain.Stats;
import com.krikbuzz.live.Publisher;
import com.krikbuzz.match.Json;
import com.krikbuzz.match.MatchRepository;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Every ball already carries a correct template line. This upgrades lines with AI text in the background,
 * batched so a free-tier rate limit is enough.
 */
@Service
public class CommentaryService {

    private record Job(String matchId, Ball ball) {}

    private static final String SYSTEM = "You write lively cricket commentary. For each numbered ball write ONE line "
            + "under 20 words, prefixed with its number and '|'. Use only the facts given for that ball. Never mention "
            + "totals, scores, over numbers, records, or any player not named for that ball. Output only those lines.";

    private final LlmClient llm;
    private final MatchRepository repo;
    private final JdbcClient db;
    private final Publisher publisher;
    private final Json json;
    private final BlockingQueue<Job> queue = new LinkedBlockingQueue<>(20);
    private final ScheduledExecutorService worker = Executors.newScheduledThreadPool(2);

    public CommentaryService(LlmClient llm, MatchRepository repo, JdbcClient db, Publisher publisher, Json json) {
        this.llm = llm;
        this.repo = repo;
        this.db = db;
        this.publisher = publisher;
        this.json = json;
        worker.scheduleWithFixedDelay(this::drain, 8, 8, TimeUnit.SECONDS);
    }

    /** Never blocks; if the LLM falls behind, the oldest balls keep their template line. */
    public void enqueue(String matchId, Ball ball) {
        while (!queue.offer(new Job(matchId, ball))) queue.poll();
    }

    private void drain() {
        try {
            List<Job> jobs = new ArrayList<>();
            queue.drainTo(jobs, 8);
            if (jobs.isEmpty()) return;
            StringBuilder prompt = new StringBuilder();
            for (int i = 0; i < jobs.size(); i++) {
                Ball b = jobs.get(i).ball();
                prompt.append(i + 1).append("| bowler=").append(b.bowler()).append(", batter=").append(b.batter())
                        .append(", result=").append(Grounding.template(b)).append('\n');
            }
            llm.complete(SYSTEM, prompt.toString(), 15).ifPresent(text -> {
                for (String line : text.split("\n")) {
                    String[] parts = line.split("\\|", 2);
                    if (parts.length != 2 || !parts[0].trim().matches("\\d{1,2}")) continue;
                    int i = Integer.parseInt(parts[0].trim()) - 1;
                    if (i < 0 || i >= jobs.size()) continue;
                    Job job = jobs.get(i);
                    String said = parts[1].trim();
                    if (!Grounding.commentaryOk(said, job.ball())) continue;
                    repo.commentary(job.matchId(), job.ball().seq(), said);
                    publisher.publish(job.matchId(), 0,
                            json.write(Map.of("type", "commentary", "seq", job.ball().seq(), "text", said)));
                }
            });
        } catch (RuntimeException e) {
            LoggerFactory.getLogger(CommentaryService.class).warn("Commentary batch failed", e);
        }
    }

    public void summarise(String matchId, int cycle, int innings, List<Ball> balls) {
        worker.execute(() -> {
            try {
                String facts = Stats.inningsFacts(balls, innings);
                String text = llm.complete("Summarise this cricket innings: one sentence, then exactly 3 highlights, each "
                                + "on its own line starting with '- '. Use only the facts and figures given, as digits.",
                                facts, 20)
                        .filter(t -> t.length() <= 1500 && Grounding.numbersGrounded(t.replace("3 highlights", ""), facts))
                        .orElse(fallback(facts));
                db.sql("INSERT IGNORE INTO summaries VALUES(?,?,?,?)").params(matchId, cycle, innings, text).update();
                publisher.publish(matchId, 0, json.write(Map.of("type", "summary", "innings", innings, "text", text)));
            } catch (RuntimeException e) {
                LoggerFactory.getLogger(CommentaryService.class).warn("Summary failed", e);
            }
        });
    }

    private static String fallback(String facts) {
        return "- " + facts.replace(". Batting:", ".\n- Batting:").replace(". Bowling:", ".\n- Bowling:");
    }

    @PreDestroy
    void stop() { worker.shutdownNow(); }
}
