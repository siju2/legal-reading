package com.example.project;
/** 회원 계정을 조회하고 저장하는 Spring Data 저장소입니다. */
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface MemberRepository extends JpaRepository<Member, Long> {
    Optional<Member> findByUsername(String username);
    boolean existsByUsername(String username);
}
