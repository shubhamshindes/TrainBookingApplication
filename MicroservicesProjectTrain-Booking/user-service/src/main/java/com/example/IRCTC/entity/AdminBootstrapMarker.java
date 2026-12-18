package com.example.IRCTC.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "admin_bootstrap_marker")
public class AdminBootstrapMarker {

    @Id
    private String id;

    protected AdminBootstrapMarker() {}

    public AdminBootstrapMarker(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }
}
