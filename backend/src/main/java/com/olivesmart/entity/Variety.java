package com.olivesmart.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "varieties")
public class Variety {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "typical_use", length = 30)
    private String typicalUse;

    public Variety() {
    }

    public Variety(String name, String description, String typicalUse) {
        this.name = name;
        this.description = description;
        this.typicalUse = typicalUse;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getTypicalUse() {
        return typicalUse;
    }

    public void setTypicalUse(String typicalUse) {
        this.typicalUse = typicalUse;
    }
}
