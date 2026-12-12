package com.example.IRCTC.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "app_seed_markers")
public class SeedMarker {

    @Id
    @Column(length = 120)
    private String id;

    protected SeedMarker() {
    }

    public SeedMarker(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }
}
