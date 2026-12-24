package com.krikbuzz.krikbuzz_api.service;

import com.krikbuzz.krikbuzz_api.model.Ball;
import com.krikbuzz.krikbuzz_api.model.Prediction;
import com.krikbuzz.krikbuzz_api.repo.BallRepository;
import com.krikbuzz.krikbuzz_api.repo.PredictionRepository;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class PredictionService {

    private final BallRepository balls;
    private final PredictionRepository predictions;

    public PredictionService(
            BallRepository balls,
            PredictionRepository predictions) {
        this.balls = balls;
        this.predictions = predictions;
    }

    public synchronized Map<String, Object> submit(
            String matchId,
            Long userId,
            int innings,
            int overNumber,
            String bucket) {

        if (innings < 1 || overNumber < 1 || overNumber > 20) {
            throw new IllegalArgumentException("Invalid innings or over");
        }

        if (!List.of("0-5", "6-10", "11+").contains(bucket)) {
            throw new IllegalArgumentException(
                    "Bucket must be 0-5, 6-10, or 11+");
        }

        List<Ball> feed =
                balls.findByMatchIdOrderBySeqAsc(matchId);

        if (feed.isEmpty()) {
            if (innings != 1 || overNumber != 1) {
                throw new IllegalStateException(
                        "First prediction must be for innings 1, over 1");
            }
        } else {
            Ball latest = feed.get(feed.size() - 1);

            int expectedInnings;
            int expectedOver;

            boolean inningsFinished =
                    latest.wickets >= 10 ||
                    (latest.overNumber >= 20 && latest.ballNumber >= 6);

            if (inningsFinished) {
                expectedInnings = latest.innings + 1;
                expectedOver = 1;
            } else {
                expectedInnings = latest.innings;
                expectedOver = latest.overNumber + 1;
            }

            if (innings != expectedInnings ||
                    overNumber != expectedOver) {
                throw new IllegalStateException(
                        "Prediction is only allowed for the next over: innings "
                        + expectedInnings + ", over " + expectedOver);
            }
        }

        int uniqueOverKey = innings * 1000 + overNumber;

        boolean duplicate = predictions.findAll().stream()
                .anyMatch(p ->
                        Objects.equals(p.matchId, matchId) &&
                        Objects.equals(p.userId, userId) &&
                        p.targetOver == uniqueOverKey);

        if (duplicate) {
            throw new IllegalStateException(
                    "You have already predicted this over");
        }

        Prediction prediction = new Prediction();
        prediction.matchId = matchId;
        prediction.userId = userId;
        prediction.innings = innings;
        prediction.overNumber = overNumber;
        prediction.bucket = bucket;
        prediction.targetOver = uniqueOverKey;
        prediction.points = null;

        predictions.save(prediction);

        return Map.of(
                "message", "Prediction saved",
                "predictionId", prediction.id,
                "innings", innings,
                "over", overNumber,
                "bucket", bucket,
                "status", "OPEN"
        );
    }

    @Scheduled(fixedDelay = 1000)
    public synchronized void settlePredictions() {

        List<Prediction> pending = predictions.findAll().stream()
                .filter(p -> p.points == null)
                .toList();

        for (Prediction prediction : pending) {

            List<Ball> feed =
                    balls.findByMatchIdOrderBySeqAsc(prediction.matchId);

            List<Ball> overBalls = feed.stream()
                    .filter(b ->
                            b.innings == prediction.innings &&
                            b.overNumber == prediction.overNumber)
                    .toList();

            if (overBalls.isEmpty()) {
                continue;
            }

            Ball latest = feed.get(feed.size() - 1);

            boolean overCompleted =
                    overBalls.size() >= 6 ||
                    latest.innings > prediction.innings ||
                    (latest.innings == prediction.innings &&
                     latest.overNumber > prediction.overNumber);

            if (!overCompleted) {
                continue;
            }

            int actualRuns = overBalls.stream()
                    .mapToInt(b -> b.runs)
                    .sum();

            String actualBucket = getBucket(actualRuns);

            if (prediction.bucket.equals(actualBucket)) {
                prediction.points = 10;
            } else if (areAdjacent(
                    prediction.bucket, actualBucket)) {
                prediction.points = 3;
            } else {
                prediction.points = 0;
            }

            predictions.save(prediction);
        }
    }

    private String getBucket(int runs) {

        if (runs <= 5) {
            return "0-5";
        }

        if (runs <= 10) {
            return "6-10";
        }

        return "11+";
    }

    private boolean areAdjacent(String predicted, String actual) {

        List<String> buckets = List.of("0-5", "6-10", "11+");

        return Math.abs(
                buckets.indexOf(predicted) -
                buckets.indexOf(actual)
        ) == 1;
    }
}