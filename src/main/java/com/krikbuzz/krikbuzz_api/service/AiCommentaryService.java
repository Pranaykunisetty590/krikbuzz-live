
package com.krikbuzz.krikbuzz_api.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.krikbuzz_api.model.Ball;
import com.krikbuzz.krikbuzz_api.repo.BallRepository;
import com.krikbuzz.krikbuzz_api.realtime.LiveSocketHandler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class AiCommentaryService {

    private static final String GEMINI_URL =
           "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent";

    private final ObjectMapper mapper = new ObjectMapper();

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final BallRepository repo;
    private final LiveSocketHandler ws;

    private final ConcurrentLinkedQueue<Ball> pendingBalls =
            new ConcurrentLinkedQueue<>();

    private final AtomicBoolean processing = new AtomicBoolean(false);

    private volatile boolean aiUnavailable = false;

    public AiCommentaryService(
            BallRepository repo,
            LiveSocketHandler ws) {
        this.repo = repo;
        this.ws = ws;
    }

    public void generateCommentary(Ball ball) {
        pendingBalls.offer(ball);
    }

    @Scheduled(fixedDelay = 12000)
    public void processCommentaryBatch() {

        if (pendingBalls.isEmpty()) {
            return;
        }

        if (!processing.compareAndSet(false, true)) {
            return;
        }

        CompletableFuture.runAsync(() -> {
            try {
                processBatch();
            } finally {
                processing.set(false);
            }
        });
    }

    private void processBatch() {

        List<Ball> batch = new ArrayList<>();

        for (int i = 0; i < 4; i++) {
            Ball ball = pendingBalls.poll();

            if (ball == null) {
                break;
            }

            batch.add(ball);
        }

        if (batch.isEmpty()) {
            return;
        }

        if (aiUnavailable) {
            saveFallbackCommentary(batch);
            return;
        }

        String apiKey = System.getenv("GEMINI_API_KEY");

if (apiKey != null) {
    apiKey = apiKey.trim();
}

        if (apiKey == null || apiKey.isBlank()) {
            System.err.println(
                    "GEMINI COMMENTARY: API key missing. Using fallback."
            );

            aiUnavailable = true;
            saveFallbackCommentary(batch);
            return;
        }

        try {
            StringBuilder facts = new StringBuilder();

            for (Ball ball : batch) {
                facts.append("SEQ=").append(ball.seq)
                        .append(", innings=").append(ball.innings)
                        .append(", over=").append(ball.overNumber)
                        .append(", ball=").append(ball.ballNumber)
                        .append(", batter=").append(ball.batter)
                        .append(", bowler=").append(ball.bowler)
                        .append(", runs=").append(ball.runs)
                        .append(", wicket=").append(ball.wicket)
                        .append(", score=").append(ball.totalRuns)
                        .append("/").append(ball.wickets)
                        .append("\n");
            }

            String prompt =
                    "You are a professional live cricket commentator. "
                    + "Generate exactly one short commentary sentence "
                    + "for every delivery supplied below. "
                    + "Use ONLY the supplied facts. "
                    + "Never invent shots, edges, catches, fielding actions, "
                    + "emotions or statistics. "
                    + "If runs are 0 and wicket is false, say dot ball. "
                    + "If wicket is true, say a wicket has fallen. "
                    + "Otherwise mention only the runs scored. "
                    + "Do NOT include score totals or score numbers. "
                    + "Return ONLY a valid JSON array. "
                    + "Each item must contain seq (number) "
                    + "and commentary (string).\n\n"
                    + "DELIVERIES:\n" + facts;

            Map<String, Object> requestBody = Map.of(
                    "contents", List.of(
                            Map.of(
                                    "parts", List.of(
                                            Map.of("text", prompt)
                                    )
                            )
                    ),
                    "generationConfig", Map.of(
                            "temperature", 0.3,
                            "maxOutputTokens", 500,
                            "responseMimeType", "application/json"
                    )
            );

            String json = mapper.writeValueAsString(requestBody);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GEMINI_URL))
                    .timeout(Duration.ofSeconds(30))
                    .header("x-goog-api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200) {

                System.err.println(
                        "GEMINI COMMENTARY HTTP "
                                + response.statusCode()
                                + ". Using factual fallback."
                );

                if (response.statusCode() == 429
                        || response.statusCode() == 403
                        || response.statusCode() == 401) {

                    aiUnavailable = true;

                    System.err.println(
                            "Gemini unavailable or quota/auth limit reached. "
                                    + "AI requests disabled; factual fallback active."
                    );
                }

                saveFallbackCommentary(batch);
                return;
            }

            JsonNode root = mapper.readTree(response.body());

            String content = root.path("candidates")
                    .path(0)
                    .path("content")
                    .path("parts")
                    .path(0)
                    .path("text")
                    .asText("")
                    .trim();

            content = content
                    .replaceAll("(?s)^```(?:json)?\\s*", "")
                    .replaceAll("\\s*```$", "")
                    .trim();

            JsonNode results = mapper.readTree(content);

            Set<Long> generatedSequences = new HashSet<>();

            for (JsonNode item : results) {

                long seq = item.path("seq").asLong(-1);

                String commentary = item.path("commentary")
                        .asText("")
                        .trim();

                if (seq < 0 || commentary.isBlank()) {
                    continue;
                }

                Ball savedBall = repo.findByMatchIdAndSeq(
                        batch.get(0).matchId,
                        seq
                ).orElse(null);

                if (savedBall == null) {
                    continue;
                }

                String cleanCommentary =
                        normalizeAiCommentary(commentary, savedBall);

                saveAndBroadcast(savedBall, cleanCommentary);
                generatedSequences.add(seq);
            }

            for (Ball ball : batch) {

                if (generatedSequences.contains(ball.seq)) {
                    continue;
                }

                Ball saved = repo.findByMatchIdAndSeq(
                        ball.matchId,
                        ball.seq
                ).orElse(null);

                if (saved != null) {
                    saveAndBroadcast(
                            saved,
                            createFallbackCommentary(saved)
                    );
                }
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            saveFallbackCommentary(batch);

            System.err.println(
                    "Gemini commentary interrupted. Fallback used."
            );

        } catch (Exception e) {
            saveFallbackCommentary(batch);

            System.err.println(
                    "Gemini commentary failed. Fallback used: "
                            + e.getMessage()
            );
        }
    }

    private String normalizeAiCommentary(
            String commentary,
            Ball ball) {

        String clean = commentary
                .replaceAll(
                        "(?i)\\bscore\\s*(?:is|of|remains)?\\s*\\d+\\s*/\\s*\\d+\\b",
                        ""
                )
                .replaceAll("\\b\\d+\\s*/\\s*\\d+\\b", "")
                .replaceAll("\\s+", " ")
                .trim();

        clean = clean.replaceAll("[.! ]+$", "").trim();

        if (clean.isBlank()) {
            return createFallbackCommentary(ball);
        }

        return clean + ". Score "
                + ball.totalRuns + "/" + ball.wickets + ".";
    }

    private void saveFallbackCommentary(List<Ball> batch) {

        for (Ball ball : batch) {

            Ball saved = repo.findByMatchIdAndSeq(
                    ball.matchId,
                    ball.seq
            ).orElse(null);

            if (saved == null) {
                continue;
            }

            saveAndBroadcast(
                    saved,
                    createFallbackCommentary(saved)
            );
        }
    }

    private String createFallbackCommentary(Ball ball) {

        String score = ball.totalRuns + "/" + ball.wickets;

        if (ball.wicket) {
            return "WICKET! " + ball.wickets
                    + " wickets down. Score " + score + ".";
        }

        if (ball.runs == 0) {
            return "Dot ball. Score remains " + score + ".";
        }

        if (ball.runs == 4) {
            return "FOUR! Score " + score + ".";
        }

        if (ball.runs == 6) {
            return "SIX! Score " + score + ".";
        }

        return ball.runs + " run(s). Score " + score + ".";
    }

    private void saveAndBroadcast(Ball ball, String commentary) {

        ball.commentary = commentary;
        repo.save(ball);

        ws.send(Map.of(
                "type", "commentary",
                "matchId", ball.matchId,
                "seq", ball.seq,
                "commentary", commentary
        ));

        System.out.println(
                "COMMENTARY SAVED for ball " + ball.seq
        );
    }
}
