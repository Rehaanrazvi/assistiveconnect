package com.assistiveconnect.repository;

import com.assistiveconnect.entity.AccessibilityProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccessibilityProfileRepository extends JpaRepository<AccessibilityProfile, Long> {

    Optional<AccessibilityProfile> findByUserId(Long userId);
    void deleteByUserId(Long userId);
}