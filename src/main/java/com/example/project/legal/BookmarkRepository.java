package com.example.project.legal;
/** 사용자별 판례 보관 항목을 조회하는 Spring Data 저장소입니다. */
import com.example.project.legal.LegalModels.Bookmark;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface BookmarkRepository extends JpaRepository<Bookmark,Long> {
 Optional<Bookmark> findByUsernameAndCaseId(String username,Long caseId);
 List<Bookmark> findByUsernameOrderBySavedAtDesc(String username);
}
