package com.example.IRCTC.repository;

import com.example.IRCTC.entity.AdminBootstrapMarker;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AdminBootstrapRepository extends JpaRepository<AdminBootstrapMarker, String> {}
