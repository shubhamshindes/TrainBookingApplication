package com.example.IRCTC.repository;

import com.example.IRCTC.entity.LoginVerificationChallenge;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Repository;

@Repository
public interface LoginVerificationChallengeRepository extends JpaRepository<LoginVerificationChallenge, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select challenge from LoginVerificationChallenge challenge where challenge.userName = :userName")
    Optional<LoginVerificationChallenge> findByUserNameForUpdate(@Param("userName") String userName);

    @Modifying
    @Transactional
    @Query("delete from LoginVerificationChallenge challenge where challenge.userName = :userName")
    void deleteByUserName(@Param("userName") String userName);
}
