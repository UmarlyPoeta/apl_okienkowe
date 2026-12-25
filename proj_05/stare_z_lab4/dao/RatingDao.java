package com.patryk.dao;

import java.util.List;

import org.hibernate.Session;

import com.patryk.Rating;

public class RatingDao {

    private final Session session;

    public RatingDao(Session session) {
        this.session = session;
    }

    public List<Rating> findByBranch(String branchName) {
        return session.createSelectionQuery("""
                from Rating r
                where r.branch.branchName = :name
                order by r.ratedOn desc, r.id desc
                """, Rating.class)
                .setParameter("name", branchName)
                .getResultList();
    }

    public void save(Rating rating) {
        session.persist(rating);
    }
}
