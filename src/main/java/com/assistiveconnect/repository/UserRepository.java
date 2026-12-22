package com.assistiveconnect.repository;

import com.assistiveconnect.entity.Role;
import com.assistiveconnect.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);
    List<User> findByEmailVerifiedFalseAndRoleInAndCreatedAtBefore(Collection<Role> roles, Instant cutoff);
    boolean existsByEmail(String email);
}
