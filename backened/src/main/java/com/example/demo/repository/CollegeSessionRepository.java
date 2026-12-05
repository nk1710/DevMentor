package com.example.demo.repository;

import com.example.demo.entity.CollegeSession;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CollegeSessionRepository extends JpaRepository<CollegeSession, Long> {

    @EntityGraph(attributePaths = {"college", "mentor"})
    List<CollegeSession> findByCollegeIdOrderByIdDesc(Long collegeId);

    @EntityGraph(attributePaths = {"college", "mentor"})
    List<CollegeSession> findByMentorIdOrderByIdDesc(Long mentorId);

    @EntityGraph(attributePaths = {"college", "mentor"})
    @Query("SELECT s FROM CollegeSession s ORDER BY s.id DESC")
    List<CollegeSession> findAllWithDetails();

    @EntityGraph(attributePaths = {"college", "mentor"})
    @Query("SELECT s FROM CollegeSession s WHERE s.id = :id")
    Optional<CollegeSession> findByIdWithDetails(@Param("id") Long id);

    @EntityGraph(attributePaths = {"college", "mentor"})
    List<CollegeSession> findByRoomId(String roomId);

    List<CollegeSession> findByMentorId(Long mentorId);

    @Query("SELECT COUNT(s) FROM CollegeSession s WHERE s.college.id = :collegeId "
         + "AND s.scheduledDate LIKE CONCAT(:yearMonth, '%') AND s.status <> 'CANCELLED'")
    long countActiveInMonth(@Param("collegeId") Long collegeId, @Param("yearMonth") String yearMonth);

    boolean existsByCollegeId(Long collegeId);

    boolean existsByMentorId(Long mentorId);
}
