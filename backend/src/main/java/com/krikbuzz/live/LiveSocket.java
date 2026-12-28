package com.krikbuzz.live;

import com.krikbuzz.domain.Subscriber;
import com.krikbuzz.match.MatchRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/** /ws?matchId=demo&since=41 : replays every ball after 41, then streams live. */
@Configuration
@EnableWebSocket
public class LiveSocket extends TextWebSocketHandler implements WebSocketConfigurer {

    private final Hub hub;
    private final MatchRepository repo;
    private final String[] origins;

    public LiveSocket(Hub hub, MatchRepository repo, @Value("${app.cors.allowed-origins}") String[] origins) {
        this.hub = hub;
        this.repo = repo;
        this.origins = origins;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(this, "/ws").setAllowedOrigins(origins);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        Map<String, String> query = UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams().toSingleValueMap();
        String matchId = query.getOrDefault("matchId", "demo");
        Long since;
        try {
            since = query.containsKey("since") ? Long.valueOf(query.get("since")) : null;
        } catch (NumberFormatException e) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }
        if (!repo.exists(matchId)) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        Subscriber subscriber = new Subscriber(
                json -> {
                    try {
                        session.sendMessage(new TextMessage(json));
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                },
                after -> repo.page(matchId, after, Subscriber.PAGE),
                since,
                () -> repo.lastSeq(matchId),
                () -> close(session));
        session.getAttributes().put("matchId", matchId);
        session.getAttributes().put("subscriber", subscriber);
        hub.join(matchId, subscriber); // join first so nothing falls between replay and live
        subscriber.start();
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        if (session.getAttributes().get("subscriber") instanceof Subscriber s) {
            hub.leave((String) session.getAttributes().get("matchId"), s);
        }
    }

    private static void close(WebSocketSession session) {
        // Closing can block on a stuck socket, so never do it on the broadcasting thread.
        Thread.ofVirtual().start(() -> {
            try {
                session.close(CloseStatus.SESSION_NOT_RELIABLE);
            } catch (IOException ignored) {
                // already gone
            }
        });
    }
}
