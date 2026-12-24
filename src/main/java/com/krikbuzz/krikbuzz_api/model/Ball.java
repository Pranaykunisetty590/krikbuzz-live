package com.krikbuzz.krikbuzz_api.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "balls",
    uniqueConstraints = @UniqueConstraint(
        columnNames = {"matchId", "seq"}
    )
)
public class Ball {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    public String matchId;

    public long seq;

    // Internal innings cycle: continues increasing.
    public int innings;

    public int overNumber;

    public int ballNumber;

    public String batter;

    public String bowler;

    public int runs;

    public boolean wicket;

    public String commentary;

    public int totalRuns;

    public int wickets;

    public Instant createdAt = Instant.now();

    // Display innings: only 1 or 2.
    @Transient
    public int displayInnings;

    public Ball() {
    }
}