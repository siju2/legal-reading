package com.example.project.legal;
/** 판례 자료의 수정 이력을 조회하고 저장하는 저장소입니다. */
import com.example.project.legal.LegalModels.Revision;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface RevisionRepository extends JpaRepository<Revision,Long> {
 List<Revision> findByCaseIdOrderByIdDesc(Long id);
}
