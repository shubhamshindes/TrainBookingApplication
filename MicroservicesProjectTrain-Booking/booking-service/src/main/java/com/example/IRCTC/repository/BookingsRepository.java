package com.example.IRCTC.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.stereotype.Repository;
import com.example.IRCTC.entity.Bookings;

@Repository
public interface BookingsRepository extends JpaRepository<Bookings, Long> {
    @EntityGraph(attributePaths = {"train"})
    List<Bookings> findByUserId(Long userId);
    List<Bookings> findByTrainId(Long trainId);
}
