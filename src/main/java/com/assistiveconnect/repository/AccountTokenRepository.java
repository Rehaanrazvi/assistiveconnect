package com.assistiveconnect.repository;

import com.assistiveconnect.entity.AccountToken;
import com.assistiveconnect.entity.TokenPurpose;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountTokenRepository extends JpaRepository<AccountToken, Long> {

    Optional<AccountToken> findByTokenHashAndPurpose(String tokenHash, TokenPurpose purpose);

    Optional<AccountToken> findFirstByUserIdAndPurposeOrderByCreatedAtDesc(Long userId, TokenPurpose purpose);
    void deleteByUserId(Long userId);

    List<AccountToken> findByUserIdAndPurposeAndUsedAtIsNull(Long userId, TokenPurpose purpose);
}