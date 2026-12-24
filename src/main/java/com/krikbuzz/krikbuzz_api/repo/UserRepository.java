package com.krikbuzz.krikbuzz_api.repo;
import com.krikbuzz.krikbuzz_api.model.UserAccount; import org.springframework.data.jpa.repository.JpaRepository; import java.util.Optional;
public interface UserRepository extends JpaRepository<UserAccount,Long>{Optional<UserAccount> findByEmail(String email);}
