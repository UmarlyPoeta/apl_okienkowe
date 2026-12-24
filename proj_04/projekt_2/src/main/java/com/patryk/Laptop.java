package com.patryk;

import java.io.Serial;
import java.io.Serializable;
import java.util.Comparator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "laptops", uniqueConstraints = @UniqueConstraint(
        name = "uk_laptop_in_branch",
        columnNames = {"branch_id", "model", "brand", "production_year"}))
public class Laptop implements Serializable, Comparable<Laptop> {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final int MAX_TEXT_LENGTH = 100;

    private static final Comparator<Laptop> ORDER = Comparator
            .comparing(Laptop::getModel)
            .thenComparing(Laptop::getBrand)
            .thenComparingInt(Laptop::getYear);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = MAX_TEXT_LENGTH)
    private String model;

    @Column(nullable = false, length = MAX_TEXT_LENGTH)
    private String brand;

    // STRING, a nie ORDINAL: zmiana kolejności stałych w enumie nie popsuje danych.
    // "condition" i "year" to słowa zastrzeżone w SQL, stąd inne nazwy kolumn.
    @Enumerated(EnumType.STRING)
    @Column(name = "laptop_condition", nullable = false, length = 20)
    private LaptopCondition condition;

    @Column(name = "production_year", nullable = false)
    private int year;

    @Column(nullable = false)
    private double price;

    @Column(name = "ram_gb", nullable = false)
    private int ramGb;

    @Column(name = "battery_health", nullable = false)
    private int batteryHealth;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    /** Wymagany przez Hibernate. */
    protected Laptop() {
    }

    public Laptop(String model, String brand, LaptopCondition condition, int year, double price,
            int ramGb, int batteryHealth) {
        this.model = model;
        this.brand = brand;
        this.condition = condition;
        this.year = year;
        this.price = price;
        this.ramGb = ramGb;
        this.batteryHealth = batteryHealth;
    }

    public Long getId() {
        return id;
    }

    public String getModel() {
        return model;
    }

    public String getBrand() {
        return brand;
    }

    public LaptopCondition getCondition() {
        return condition;
    }

    public void setCondition(LaptopCondition condition) {
        this.condition = condition;
    }

    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        this.year = year;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public int getRamGb() {
        return ramGb;
    }

    public int getBatteryHealth() {
        return batteryHealth;
    }

    public Branch getBranch() {
        return branch;
    }

    public void setBranch(Branch branch) {
        this.branch = branch;
    }

    /** Zero oznacza duplikat: ten sam model, marka i rok. */
    @Override
    public int compareTo(Laptop other) {
        return ORDER.compare(this, other);
    }
}
