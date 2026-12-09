package com.sitespend.project;

import com.sitespend.company.Company;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "projects")
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String client;

    private String location;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal budget;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Project() {
    }

    public Project(Company company, String name, String client, String location, BigDecimal budget) {
        this.company = company;
        this.name = name;
        this.client = client;
        this.location = location;
        this.budget = budget;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Company getCompany() {
        return company;
    }

    public String getName() {
        return name;
    }

    public String getClient() {
        return client;
    }

    public String getLocation() {
        return location;
    }

    public BigDecimal getBudget() {
        return budget;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
