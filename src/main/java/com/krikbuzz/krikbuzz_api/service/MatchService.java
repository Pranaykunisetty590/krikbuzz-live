
package com.krikbuzz.krikbuzz_api.service;

import com.krikbuzz.krikbuzz_api.model.Ball;
import com.krikbuzz.krikbuzz_api.repo.BallRepository;
import com.krikbuzz.krikbuzz_api.realtime.LiveSocketHandler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Random;

@Service
public class MatchService {

    private static final int MAX_WICKETS = 10;
    private static final int MAX_OVERS_PER_INNINGS = 20;

    private final BallRepository repo;
    private final LiveSocketHandler ws;
    private final AiCommentaryService aiCommentary;
    private final Random random = new Random();

    public MatchService(
            BallRepository repo,
            LiveSocketHandler ws,
            AiCommentaryService aiCommentary) {
        this.repo = repo;
        this.ws = ws;
        this.aiCommentary = aiCommentary;
    }

    private int displayInnings(int innings) {
        return ((innings - 1) % 2) + 1;
    }

    private String battingTeam(int innings) {
        return innings % 2 == 1 ? "India" : "Australia";
    }

    public synchronized Ball next(String matchId) {

        List<Ball> allBalls =
                repo.findByMatchIdOrderBySeqAsc(matchId);

        Ball previous = allBalls.isEmpty()
                ? null
                : allBalls.get(allBalls.size() - 1);

        long nextSeq = previous == null
                ? 1
                : previous.seq + 1;

        int innings = previous == null
                ? 1
                : previous.innings;

        long ballsInInnings = 0;

        for (Ball oldBall : allBalls) {
            if (oldBall.innings == innings) {
                ballsInInnings++;
            }
        }

        int inningsRuns = previous == null
                ? 0
                : previous.totalRuns;

        int inningsWickets = previous == null
                ? 0
                : previous.wickets;

        if (inningsWickets >= MAX_WICKETS ||
                ballsInInnings >= MAX_OVERS_PER_INNINGS * 6L) {

            innings++;
            ballsInInnings = 0;
            inningsRuns = 0;
            inningsWickets = 0;
        }

        Ball ball = new Ball();

        ball.matchId = matchId;
        ball.seq = nextSeq;
        ball.innings = innings;
        ball.displayInnings = displayInnings(innings);

        ball.overNumber = (int) (ballsInInnings / 6) + 1;
        ball.ballNumber = (int) (ballsInInnings % 6) + 1;

        int outcome = random.nextInt(100);

        ball.wicket = outcome < 5;

        if (ball.wicket) {
            ball.runs = 0;
        } else if (outcome < 30) {
            ball.runs = 0;
        } else if (outcome < 65) {
            ball.runs = 1;
        } else if (outcome < 80) {
            ball.runs = 2;
        } else if (outcome < 84) {
            ball.runs = 3;
        } else if (outcome < 95) {
            ball.runs = 4;
        } else {
            ball.runs = 6;
        }

        ball.totalRuns = inningsRuns + ball.runs;
        ball.wickets = inningsWickets + (ball.wicket ? 1 : 0);

        ball.batter = "Batter " + ((ballsInInnings % 2) + 1);
        ball.bowler = "Bowler " + ((ball.overNumber - 1) % 5 + 1);

        ball.commentary = ball.wicket ? "WICKET!"
                : ball.runs == 6 ? "SIX!"
                : ball.runs == 4 ? "FOUR!"
                : ball.runs == 0 ? "Dot ball"
                : ball.runs + " run(s)";

        repo.save(ball);

        ws.send(Map.of(
                "type", "ball",
                "matchId", matchId,
                "seq", ball.seq,
                "ball", ball
        ));

        aiCommentary.generateCommentary(ball);

        return ball;
    }

    @Scheduled(fixedDelay = 3000)
    public void tick() {
        next("demo");
    }

    public List<Ball> feed(String matchId, long since) {

        return repo.findByMatchIdOrderBySeqAsc(matchId)
                .stream()
                .filter(ball -> ball.seq > since)
                .peek(ball -> ball.displayInnings =
                        displayInnings(ball.innings))
                .toList();
    }

    public Map<String, Object> score(String matchId) {

        List<Ball> allBalls =
                repo.findByMatchIdOrderBySeqAsc(matchId);

        if (allBalls.isEmpty()) {
            return Map.ofEntries(
                    Map.entry("id", matchId),
                    Map.entry("name", "India vs Australia"),
                    Map.entry("status", "LIVE"),
                    Map.entry("innings", 1),
                    Map.entry("displayInnings", 1),
                    Map.entry("battingTeam", "India"),
                    Map.entry("runs", 0),
                    Map.entry("wickets", 0),
                    Map.entry("overs", "0.0"),
                    Map.entry("legalBalls", 0),
                    Map.entry("runRate", 0.0)
            );
        }

        Ball latest = allBalls.get(allBalls.size() - 1);
        int currentInnings = latest.innings;

        long legalBalls = 0;

        for (Ball oldBall : allBalls) {
            if (oldBall.innings == currentInnings) {
                legalBalls++;
            }
        }

        double runRate = legalBalls == 0
                ? 0.0
                : (latest.totalRuns * 6.0) / legalBalls;

        String overs = (legalBalls / 6) + "."
                + (legalBalls % 6);

        return Map.ofEntries(
                Map.entry("id", matchId),
                Map.entry("name", "India vs Australia"),
                Map.entry("status", "LIVE"),
                Map.entry("innings", currentInnings),
                Map.entry("displayInnings",
                        displayInnings(currentInnings)),
                Map.entry("battingTeam",
                        battingTeam(currentInnings)),
                Map.entry("runs", latest.totalRuns),
                Map.entry("wickets", latest.wickets),
                Map.entry("overs", overs),
                Map.entry("legalBalls", legalBalls),
                Map.entry("runRate",
                        Math.round(runRate * 100.0) / 100.0)
        );
    }
}
