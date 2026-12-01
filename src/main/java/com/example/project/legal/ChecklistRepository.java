package com.example.project.legal;
/** 사건 노트 준비 항목을 조회하고 저장하는 저장소입니다. */
import org.springframework.data.jpa.repository.JpaRepository;
import com.example.project.legal.NotebookModels.CheckItem;
import java.util.List;
public interface ChecklistRepository extends JpaRepository<CheckItem,Long>{
 List<CheckItem> findByNotebookIdIn(java.util.Collection<Long> ids);
 List<CheckItem> findByNotebookIdInOrderByIdAsc(java.util.Collection<Long> ids);
List<CheckItem> findByNotebookIdOrderByIdAsc(Long id);void deleteByNotebookId(Long id);}
