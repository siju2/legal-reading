package com.example.project.legal;

/** 사건 노트의 대화 세션을 조회하고 저장하는 저장소입니다. */
import com.example.project.legal.NotebookModels.ChatSession;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatSessionRepository extends JpaRepository<ChatSession,Long> {
    List<ChatSession> findTop50ByNotebookIdOrderByUpdatedAtDesc(Long notebookId);
    List<ChatSession> findByNotebookIdInOrderByUpdatedAtDesc(List<Long> notebookIds);
    Optional<ChatSession> findByIdAndNotebookId(Long id,Long notebookId);
    long countByNotebookId(Long notebookId);
    void deleteByNotebookId(Long notebookId);
}
