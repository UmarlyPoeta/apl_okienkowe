package com.patryk;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;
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
public class Branch implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final int MAX_NAME_LENGTH = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = MAX_NAME_LENGTH)
    private String branchName;

    @Column(name = "max_capacity", nullable = false)
    private int maxCapacity;

    // mappedBy: kluczem obcym zarządza pole "branch" w klasie Laptop (strona właścicielska)
    @OneToMany(mappedBy = "branch", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Laptop> laptopList = new ArrayList<>();

    @OneToMany(mappedBy = "branch", cascade = CascadeType.ALL, orphanRemoval = true)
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

    public void setMaxCapacity(int maxCapacity) {
        this.maxCapacity = maxCapacity;
    }

    public List<Laptop> getLaptopList() {
        return laptopList;
    }

    public List<Rating> getRatings() {
        return ratings;
    }

    /** Ustawia obie strony relacji. */
    public void addLaptop(Laptop laptop) {
        laptopList.add(laptop);
        laptop.setBranch(this);
    }

    /** Ustawia obie strony relacji. */
    public void addRating(Rating rating) {
        ratings.add(rating);
        rating.setBranch(this);
    }

    /**
     * Personalizacja serializacji: Hibernate podmienia listy na własne kolekcje (PersistentBag).
     * Do pliku zapisujemy zwykłe ArrayList, żeby nie zależał on od klas Hibernate.
     */
    @Serial
    private void writeObject(ObjectOutputStream out) throws IOException {
        ObjectOutputStream.PutField fields = out.putFields();
        fields.put("id", id);
        fields.put("branchName", branchName);
        fields.put("maxCapacity", maxCapacity);
        fields.put("laptopList", new ArrayList<>(laptopList));
        fields.put("ratings", new ArrayList<>(ratings));
        out.writeFields();
    }
}
