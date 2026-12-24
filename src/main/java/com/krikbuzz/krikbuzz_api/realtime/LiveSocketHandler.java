
package com.krikbuzz.krikbuzz_api.realtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.krikbuzz_api.model.Ball;
import com.krikbuzz.krikbuzz_api.repo.BallRepository;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LiveSocketHandler extends TextWebSocketHandler {

    private final Set<WebSocketSession> sessions =
            ConcurrentHashMap.newKeySet();

    // Automatically register Java date/time support.
    private final ObjectMapper json = new ObjectMapper()
            .findAndRegisterModules();

    private final BallRepository repo;

    public LiveSocketHandler(BallRepository repo) {
        this.repo = repo;
    }

    @Override
    public synchronized void afterConnectionEstablished(
            WebSocketSession session) throws Exception {

        String matchId = UriComponentsBuilder
                .fromUri(session.getUri())
                .build()
                .getQueryParams()
                .getFirst("matchId");

        String sinceValue = UriComponentsBuilder
                .fromUri(session.getUri())
                .build()
                .getQueryParams()
                .getFirst("since");

        if (matchId == null || matchId.isBlank()) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        long since = 0;

        try {
            if (sinceValue != null) {
                since = Math.max(0, Long.parseLong(sinceValue));
            }
        } catch (NumberFormatException e) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        session.getAttributes().put("matchId", matchId);

        for (Ball ball : repo.findByMatchIdOrderBySeqAsc(matchId)) {
            if (ball.seq > since && session.isOpen()) {
                sendBall(session, matchId, ball);
            }
        }

        sessions.add(session);
    }

    @Override
    public synchronized void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        sessions.remove(session);
    }

    public synchronized void send(Object event) {

        try {
            String matchId =
                    (String) ((Map<?, ?>) event).get("matchId");

            String message = json.writeValueAsString(event);

            for (WebSocketSession session : sessions) {

                if (!session.isOpen()) {
                    sessions.remove(session);
                    continue;
                }

                String subscribedMatch =
                        (String) session.getAttributes().get("matchId");

                if (matchId != null && matchId.equals(subscribedMatch)) {
                    try {
                        session.sendMessage(new TextMessage(message));
                    } catch (IOException e) {
                        sessions.remove(session);
                    }
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void sendBall(
            WebSocketSession session,
            String matchId,
            Ball ball) throws IOException {

        Map<String, Object> event = Map.of(
                "type", "ball",
                "matchId", matchId,
                "seq", ball.seq,
                "ball", ball
        );

        session.sendMessage(
                new TextMessage(json.writeValueAsString(event))
        );
    }
}
