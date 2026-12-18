package com.example.IRCTC.repository;

import com.example.IRCTC.entity.PasswordResetChallenge;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PasswordResetChallengeRepository extends JpaRepository<PasswordResetChallenge, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select challenge from PasswordResetChallenge challenge where challenge.email = :email")
    Optional<PasswordResetChallenge> findByEmailForUpdate(@Param("email") String email);
}
