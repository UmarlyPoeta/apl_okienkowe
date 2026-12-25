package com.patryk.dao;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.hibernate.Session;

import com.patryk.Branch;
import com.patryk.Laptop;
import com.patryk.LaptopCondition;

import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

public class LaptopDao {

    public record BrandStat(String brand, Long count, Double averagePrice) {}

    private static final char LIKE_ESCAPE = '!';

    private final Session session;

    public LaptopDao(Session session) {
        this.session = session;
    }

    public Optional<Laptop> findById(long id) {
        return Optional.ofNullable(session.find(Laptop.class, id));
    }

    /** Filtry są opcjonalne (null = bez filtra), więc zapytanie składa się dynamicznie przez Criteria API. */
    public List<Laptop> search(String branchName, String fragment, LaptopCondition condition) {
        CriteriaBuilder cb = session.getCriteriaBuilder();
        CriteriaQuery<Laptop> query = cb.createQuery(Laptop.class);
        Root<Laptop> laptop = query.from(Laptop.class);
        laptop.fetch("branch"); // jeden SELECT z JOIN zamiast problemu N+1

        List<Predicate> filters = new ArrayList<>();
        if (branchName != null) {
            filters.add(cb.equal(laptop.get("branch").get("branchName"), branchName));
        }
        if (condition != null) {
            filters.add(cb.equal(laptop.get("condition"), condition));
        }
        if (fragment != null && !fragment.isBlank()) {
            String pattern = "%" + escapeLike(fragment.trim().toLowerCase(Locale.ROOT)) + "%";
            filters.add(cb.or(
                    cb.like(cb.lower(laptop.get("model")), pattern, LIKE_ESCAPE),
                    cb.like(cb.lower(laptop.get("brand")), pattern, LIKE_ESCAPE)));
        }

        query.select(laptop)
                .where(filters.toArray(Predicate[]::new))
                .orderBy(cb.asc(laptop.get("branch").get("branchName")), cb.asc(laptop.get("id")));
        return session.createQuery(query).getResultList();
    }

    /** Criteria API + GROUP BY: liczba laptopów w każdym stanie (null = wszystkie oddziały). */
    public Map<LaptopCondition, Long> countByCondition(String branchName) {
        CriteriaBuilder cb = session.getCriteriaBuilder();
        CriteriaQuery<Tuple> query = cb.createTupleQuery();
        Root<Laptop> laptop = query.from(Laptop.class);
        Expression<LaptopCondition> condition = laptop.get("condition");

        query.select(cb.tuple(condition, cb.count(laptop))).groupBy(condition);
        if (branchName != null) {
            query.where(cb.equal(laptop.get("branch").get("branchName"), branchName));
        }

        Map<LaptopCondition, Long> result = new EnumMap<>(LaptopCondition.class);
        for (LaptopCondition c : LaptopCondition.values()) {
            result.put(c, 0L); // GROUP BY nie zwraca grup bez wierszy
        }
        for (Tuple row : session.createQuery(query).getResultList()) {
            result.put(row.get(0, LaptopCondition.class), row.get(1, Long.class));
        }
        return result;
    }

    /** Criteria API + GROUP BY: liczba i średnia cena laptopów każdej marki (null = wszystkie oddziały). */
    public List<BrandStat> statsByBrand(String branchName) {
        CriteriaBuilder cb = session.getCriteriaBuilder();
        CriteriaQuery<BrandStat> query = cb.createQuery(BrandStat.class);
        Root<Laptop> laptop = query.from(Laptop.class);
        Expression<String> brand = laptop.get("brand");

        query.select(cb.construct(BrandStat.class, brand, cb.count(laptop), cb.avg(laptop.get("price"))))
                .groupBy(brand)
                .orderBy(cb.asc(brand));
        if (branchName != null) {
            query.where(cb.equal(laptop.get("branch").get("branchName"), branchName));
        }
        return session.createQuery(query).getResultList();
    }

    public long countInBranch(Branch branch) {
        return session.createSelectionQuery("select count(l) from Laptop l where l.branch = :branch", Long.class)
                .setParameter("branch", branch)
                .getSingleResult();
    }

    /** @param ignoredId ID laptopa pomijanego przy porównaniu (edytowany laptop) albo null */
    public boolean existsInBranch(Branch branch, String model, String brand, int year, Long ignoredId) {
        return session.createSelectionQuery("""
                select l.id from Laptop l
                where l.branch = :branch and l.model = :model and l.brand = :brand and l.year = :year
                """, Long.class)
                .setParameter("branch", branch)
                .setParameter("model", model)
                .setParameter("brand", brand)
                .setParameter("year", year)
                .getResultList().stream()
                .anyMatch(id -> !id.equals(ignoredId));
    }

    public void save(Laptop laptop) {
        session.persist(laptop);
    }

    public void delete(Laptop laptop) {
        session.remove(laptop);
    }

    private static String escapeLike(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
