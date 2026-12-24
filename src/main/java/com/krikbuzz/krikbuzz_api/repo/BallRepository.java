
package com.krikbuzz.krikbuzz_api.repo;

import com.krikbuzz.krikbuzz_api.model.Ball;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, Long> {

    List<Ball> findByMatchIdOrderBySeqAsc(String matchId);

    Optional<Ball> findByMatchIdAndSeq(String matchId, long seq);
}
