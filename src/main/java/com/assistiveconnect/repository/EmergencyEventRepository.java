package com.assistiveconnect.repository;

import com.assistiveconnect.entity.EmergencyEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmergencyEventRepository extends JpaRepository<EmergencyEvent, Long> {

    List<EmergencyEvent> findByUserIdOrderByTriggeredAtDesc(Long userId);

    Optional<EmergencyEvent> findByIdAndUserId(Long id, Long userId);
    void deleteByUserId(Long userId);
}