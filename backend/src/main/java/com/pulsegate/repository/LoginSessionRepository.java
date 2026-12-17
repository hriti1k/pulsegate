package com.pulsegate.repository;
import com.pulsegate.model.LoginSession;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface LoginSessionRepository extends JpaRepository<LoginSession,UUID> {
 Optional<LoginSession> findByRefreshHash(String hash);
}
