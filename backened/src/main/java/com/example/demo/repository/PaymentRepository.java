package com.example.demo.repository;

import com.example.demo.entity.Payment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByRazorpayOrderId(String razorpayOrderId);

    /** Row lock so the client callback and the webhook cannot finalize the same order twice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p LEFT JOIN FETCH p.user LEFT JOIN FETCH p.mentor LEFT JOIN FETCH p.slot "
         + "WHERE p.razorpayOrderId = :orderId")
    Optional<Payment> findByOrderIdForUpdate(@Param("orderId") String orderId);

    @Query("SELECT p FROM Payment p LEFT JOIN FETCH p.user LEFT JOIN FETCH p.mentor WHERE p.status = :status ORDER BY p.id DESC")
    java.util.List<Payment> findByStatusWithDetails(@Param("status") String status);

    boolean existsByUserId(Long userId);

    boolean existsByMentorId(Long mentorId);
}
