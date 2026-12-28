package com.krikbuzz.match;

import com.krikbuzz.domain.Ball;
import com.krikbuzz.domain.Stats;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Wire format of a ball, shared by REST and WebSocket. */
@Component
public class Json {
    private final JsonMapper mapper;

    public Json(JsonMapper mapper) { this.mapper = mapper; }

    public String write(Object value) { return mapper.writeValueAsString(value); }

    public static Map<String, Object> ball(String matchId, Ball b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "ball");
        m.put("matchId", matchId);
        m.put("seq", b.seq());
        m.put("cycle", b.cycle());
        m.put("innings", b.innings());
        m.put("over", b.over());
        m.put("ball", b.ball());
        m.put("batter", b.batter());
        m.put("nonStriker", b.nonStriker());
        m.put("bowler", b.bowler());
        m.put("runs", b.runs());
        m.put("runsBat", b.runsBat());
        m.put("extras", b.extras());
        m.put("extraType", b.extraType());
        m.put("wicket", b.wicket());
        m.put("wicketType", b.wicketType());
        m.put("commentary", b.commentary());
        m.put("score", Map.of("runs", b.scoreRuns(), "wickets", b.scoreWickets(),
                "overs", Stats.overs(b.scoreLegalBalls()),
                "runRate", Stats.runRate(b.scoreRuns(), b.scoreLegalBalls())));
        m.put("ts", b.ts());
        return m;
    }
}
