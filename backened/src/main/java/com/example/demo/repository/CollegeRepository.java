package com.example.demo.repository;

import com.example.demo.entity.College;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CollegeRepository extends JpaRepository<College, Long> {
    College findByEmail(String email);
    boolean existsByEmailIgnoreCase(String email);
    College findFirstByEmailIgnoreCase(String email);
}
