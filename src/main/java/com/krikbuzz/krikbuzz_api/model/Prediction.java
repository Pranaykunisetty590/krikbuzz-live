package com.krikbuzz.krikbuzz_api.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "predictions",
    uniqueConstraints = @UniqueConstraint(
        columnNames = {"matchId", "userId", "targetOver"}
    )
)
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public String matchId;
    public Long userId;

    // Actual innings and over being predicted
    public int innings;
    public int overNumber;

    // Allowed values: 0-5, 6-10, 11+
    public String bucket;

    // Retained for compatibility with the existing database schema
    public int predictedRuns;
    public int predictedWickets;

    // Unique key: innings * 1000 + overNumber
    public int targetOver;

    public Integer points;

    public Instant createdAt = Instant.now();

    public Prediction() {}
}