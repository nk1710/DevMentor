package com.example.demo.repository;

import com.example.demo.entity.Slot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    @EntityGraph(attributePaths = {"mentor"})
    List<Slot> findByMentor_IdAndBookedOrderByDateAscStartTimeAsc(Long mentorId, boolean booked);

    List<Slot> findByMentor_IdOrderByDateAscStartTimeAsc(Long mentorId);

    List<Slot> findByMentor_IdAndDate(Long mentorId, String date);

    @Query("SELECT s FROM Slot s LEFT JOIN FETCH s.mentor WHERE s.id = :id")
    Optional<Slot> findByIdWithMentor(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Slot s WHERE s.id = :id")
    Optional<Slot> findByIdForUpdate(@Param("id") Long id);
}
