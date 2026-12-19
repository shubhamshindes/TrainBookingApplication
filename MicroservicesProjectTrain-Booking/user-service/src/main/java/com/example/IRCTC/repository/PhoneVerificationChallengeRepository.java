package com.example.IRCTC.repository;

import com.example.IRCTC.entity.PhoneVerificationChallenge;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PhoneVerificationChallengeRepository
        extends JpaRepository<PhoneVerificationChallenge, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select challenge from PhoneVerificationChallenge challenge where challenge.userName = :userName")
    Optional<PhoneVerificationChallenge> findByUserNameForUpdate(@Param("userName") String userName);
}
