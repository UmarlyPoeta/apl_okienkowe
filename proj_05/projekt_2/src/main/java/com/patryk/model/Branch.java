package com.patryk.model;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "branches")
public class Branch {

    public static final int MAX_NAME_LENGTH = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = MAX_NAME_LENGTH)
    private String branchName;

    @Column(name = "max_capacity", nullable = false)
    private int maxCapacity;

    // mappedBy: kluczem obcym zarządza pole "branch" w klasie Laptop (strona właścicielska)
    @OneToMany(mappedBy = "branch")
    private List<Laptop> laptopList = new ArrayList<>();

    // usunięcie oddziału usuwa też jego oceny
    @OneToMany(mappedBy = "branch", cascade = CascadeType.REMOVE)
    private List<Rating> ratings = new ArrayList<>();

    /** Wymagany przez Hibernate. */
    protected Branch() {
    }

    public Branch(String branchName, int maxCapacity) {
        this.branchName = branchName;
        this.maxCapacity = maxCapacity;
    }

    public Long getId() {
        return id;
    }

    public String getBranchName() {
        return branchName;
    }

    public int getMaxCapacity() {
        return maxCapacity;
    }
}
