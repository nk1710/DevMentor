package com.example.demo.repository;

import com.example.demo.entity.Booking;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @EntityGraph(attributePaths = {"mentor", "slot", "user"})
    List<Booking> findByUserIdOrderByIdDesc(Long userId);

    @EntityGraph(attributePaths = {"mentor", "slot", "user"})
    List<Booking> findByMentorIdOrderByIdDesc(Long mentorId);

    @EntityGraph(attributePaths = {"mentor", "slot", "user"})
    @Query("SELECT b FROM Booking b ORDER BY b.id DESC")
    List<Booking> findAllWithDetails();

    @EntityGraph(attributePaths = {"mentor", "slot", "user"})
    @Query("SELECT b FROM Booking b WHERE b.id = :id")
    Optional<Booking> findByIdWithDetails(@Param("id") Long id);

    @EntityGraph(attributePaths = {"mentor", "slot", "user"})
    List<Booking> findByRoomId(String roomId);

    /** Slots attached to cancelled bookings: retired, never shown or counted again. */
    @Query("SELECT b.slot.id FROM Booking b WHERE b.mentor.id = :mentorId AND b.status = 'CANCELLED'")
    java.util.Set<Long> findRetiredSlotIds(@Param("mentorId") Long mentorId);

    boolean existsByUserId(Long userId);

    boolean existsByMentorId(Long mentorId);
}
