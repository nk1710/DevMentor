package com.example.demo.repository;

import com.example.demo.entity.Mentor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MentorRepository extends JpaRepository<Mentor, Long> {

    /** Mentors visible to the public: approved (or legacy, null) mentors. */
    @Query("SELECT m FROM Mentor m WHERE (m.approved IS NULL OR m.approved = true) ORDER BY m.id")
    List<Mentor> findPublic();

    @Query("SELECT m FROM Mentor m WHERE (m.approved IS NULL OR m.approved = true) "
         + "AND LOWER(m.skills) LIKE LOWER(CONCAT('%', :skill, '%')) ORDER BY m.id")
    List<Mentor> findPublicBySkill(@Param("skill") String skill);

    Mentor findByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    Mentor findFirstByEmailIgnoreCase(String email);
}
