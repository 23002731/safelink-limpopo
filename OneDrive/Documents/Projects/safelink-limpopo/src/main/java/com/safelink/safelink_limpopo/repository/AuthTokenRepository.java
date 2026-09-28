package com.safelink.safelink_limpopo.repository;

import com.safelink.safelink_limpopo.entity.AuthToken;
import com.safelink.safelink_limpopo.entity.TokenPurpose;
import com.safelink.safelink_limpopo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface AuthTokenRepository extends JpaRepository<AuthToken, Long> {

    Optional<AuthToken> findByTokenHashAndPurpose(String tokenHash, TokenPurpose purpose);

    // Used to remove a user's older unused links when a new one is created
    void deleteByUserAndPurposeAndUsedFalse(User user, TokenPurpose purpose);
}
