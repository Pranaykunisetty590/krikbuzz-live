package com.krikbuzz.krikbuzz_api.repo;
import com.krikbuzz.krikbuzz_api.model.Prediction; import org.springframework.data.jpa.repository.JpaRepository;
public interface PredictionRepository extends JpaRepository<Prediction,Long>{}
