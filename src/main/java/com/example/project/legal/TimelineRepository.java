package com.example.project.legal;
/** 사건 노트의 날짜별 타임라인 기록을 조회하는 저장소입니다. */
import org.springframework.data.jpa.repository.JpaRepository;
import com.example.project.legal.NotebookModels.Event;
import java.util.List;
public interface TimelineRepository extends JpaRepository<Event,Long>{
 List<Event> findByNotebookIdIn(java.util.Collection<Long> ids);
List<Event> findByNotebookIdInOrderByOccurredOnAscIdAsc(java.util.Collection<Long> ids);
List<Event> findByNotebookIdOrderByOccurredOnAscIdAsc(Long id);void deleteByNotebookId(Long id);}
