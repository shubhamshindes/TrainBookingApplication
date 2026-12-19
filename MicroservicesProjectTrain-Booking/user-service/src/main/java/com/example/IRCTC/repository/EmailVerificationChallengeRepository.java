package com.example.IRCTC.repository;

import com.example.IRCTC.entity.EmailVerificationChallenge;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface EmailVerificationChallengeRepository
        extends JpaRepository<EmailVerificationChallenge, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select challenge from EmailVerificationChallenge challenge where challenge.userName = :userName")
    Optional<EmailVerificationChallenge> findByUserNameForUpdate(@Param("userName") String userName);
}
