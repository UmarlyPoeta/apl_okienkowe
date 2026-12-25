package com.patryk.model;

import java.time.LocalDate;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Ocena wystawiona oddziałowi przez klienta. */
@Entity
@Table(name = "ratings")
public class Rating {

    public static final int MIN_SCORE = 0;
    public static final int MAX_SCORE = 5;
    public static final int MAX_COMMENT_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, check = @CheckConstraint(
            name = "ck_rating_score", constraint = "score between " + MIN_SCORE + " and " + MAX_SCORE))
    private int score;

    @Column(name = "rated_on", nullable = false)
    private LocalDate ratedOn;

    // komentarz jest opcjonalny, ale jego brak zapisujemy jako '' zamiast NULL
    @Column(name = "rating_comment", nullable = false, length = MAX_COMMENT_LENGTH)
    private String comment = "";

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    /** Wymagany przez Hibernate. */
    protected Rating() {
    }

    public Rating(Branch branch, int score, LocalDate ratedOn, String comment) {
        this.branch = branch;
        this.score = score;
        this.ratedOn = ratedOn;
        this.comment = comment == null ? "" : comment.trim();
    }

    public Long getId() {
        return id;
    }

    public int getScore() {
        return score;
    }

    public LocalDate getRatedOn() {
        return ratedOn;
    }

    public String getComment() {
        return comment;
    }

    public Branch getBranch() {
        return branch;
    }
}
