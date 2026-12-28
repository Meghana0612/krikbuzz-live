package com.krikbuzz.live;

import com.krikbuzz.domain.Subscriber;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** The fans connected to this instance. */
@Component
public class Hub {
    private final Map<String, Set<Subscriber>> rooms = new ConcurrentHashMap<>();

    public void join(String matchId, Subscriber s) {
        rooms.computeIfAbsent(matchId, k -> ConcurrentHashMap.newKeySet()).add(s);
    }

    public void leave(String matchId, Subscriber s) {
        s.stop();
        Set<Subscriber> room = rooms.get(matchId);
        if (room != null) room.remove(s);
    }

    public void deliver(String matchId, long seq, String json) {
        for (Subscriber s : rooms.getOrDefault(matchId, Set.of())) s.offer(seq, json);
    }
}
