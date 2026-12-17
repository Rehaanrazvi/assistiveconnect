package com.assistiveconnect.repository;

import com.assistiveconnect.entity.EmergencyContact;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmergencyContactRepository extends JpaRepository<EmergencyContact, Long> {

    List<EmergencyContact> findByUserId(Long userId);

    Optional<EmergencyContact> findByIdAndUserId(Long id, Long userId);
    void deleteByUserId(Long userId);
}