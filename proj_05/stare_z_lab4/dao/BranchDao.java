package com.patryk.dao;

import java.util.List;
import java.util.Optional;

import org.hibernate.Session;

import com.patryk.Branch;
import com.patryk.io.BranchCsvRow;

public class BranchDao {

    /** Oddział z wartościami wyliczonymi w bazie; averageRating jest nullem, gdy brak ocen. */
    public record Summary(
            String name,
            Integer capacity,
            Long laptopCount,
            Double totalValue,
            Long ratingCount,
            Double averageRating
    ) {}

    private final Session session;

    public BranchDao(Session session) {
        this.session = session;
    }

    public Optional<Branch> findByName(String name) {
        return session.createSelectionQuery("from Branch b where b.branchName = :name", Branch.class)
                .setParameter("name", name)
                .uniqueResultOptional();
    }

    public List<Branch> findAll() {
        return session.createSelectionQuery("from Branch b order by b.branchName", Branch.class)
                .getResultList();
    }

    public List<String> findNames() {
        return session.createSelectionQuery("select b.branchName from Branch b order by b.branchName", String.class)
                .getResultList();
    }

    /** Podzapytania zamiast dwóch JOIN-ów, bo te przemnożyłyby laptopy przez oceny i zawyżyły sumy. */
    public List<Summary> findSummaries() {
        return session.createSelectionQuery("""
                select b.branchName,
                       b.maxCapacity,
                       (select count(l) from Laptop l where l.branch = b),
                       (select coalesce(sum(l.price), 0.0) from Laptop l where l.branch = b),
                       (select count(r) from Rating r where r.branch = b),
                       (select avg(r.score) from Rating r where r.branch = b)
                from Branch b
                order by b.branchName
                """, Summary.class)
                .getResultList();
    }

    /** Dane do CSV. Dzięki LEFT JOIN pusty oddział też daje jeden wiersz (z pustymi polami laptopa). */
    public List<BranchCsvRow> findCsvRows(String branchName) {
        return session.createSelectionQuery("""
                select l.id, b.branchName, b.maxCapacity,
                       l.model, l.brand, l.condition, l.year, l.price, l.ramGb, l.batteryHealth
                from Branch b
                left join b.laptopList l
                where b.branchName = :name
                order by l.brand, l.model, l.year
                """, BranchCsvRow.class)
                .setParameter("name", branchName)
                .getResultList();
    }

    public void save(Branch branch) {
        session.persist(branch);
    }

    /** Kaskadowo usuwa też laptopy i oceny oddziału. */
    public void delete(Branch branch) {
        session.remove(branch);
    }
}
