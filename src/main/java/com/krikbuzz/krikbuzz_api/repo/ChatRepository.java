package com.krikbuzz.krikbuzz_api.repo;
import com.krikbuzz.krikbuzz_api.model.ChatMessage; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List;
public interface ChatRepository extends JpaRepository<ChatMessage,Long>{List<ChatMessage> findByMatchIdOrderByCreatedAtAsc(String matchId);}
