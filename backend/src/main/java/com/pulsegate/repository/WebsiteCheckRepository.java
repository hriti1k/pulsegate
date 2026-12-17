package com.pulsegate.repository;
import com.pulsegate.model.WebsiteCheck;
import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;
public interface WebsiteCheckRepository extends JpaRepository<WebsiteCheck,Long> {
 Optional<WebsiteCheck> findFirstByProjectIdOrderByCheckedAtDesc(UUID projectId);
 List<WebsiteCheck> findTop120ByProjectIdOrderByCheckedAtDesc(UUID projectId);
 long countByProjectIdAndCheckedAtAfterAndStatusIn(UUID projectId, Instant after, Collection<String> status);
 @Transactional @Modifying @Query("delete from WebsiteCheck w where w.checkedAt < :before") int prune(@org.springframework.data.repository.query.Param("before") Instant before);
}
