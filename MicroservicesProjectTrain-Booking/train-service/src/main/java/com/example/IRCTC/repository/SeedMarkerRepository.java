package com.example.IRCTC.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.IRCTC.entity.SeedMarker;

@Repository
public interface SeedMarkerRepository extends JpaRepository<SeedMarker, String> {
}
