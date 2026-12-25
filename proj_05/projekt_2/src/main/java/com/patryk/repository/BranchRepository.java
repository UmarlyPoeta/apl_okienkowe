package com.patryk.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.patryk.dto.BranchResponse;
import com.patryk.io.BranchCsvRow;
import com.patryk.model.Branch;

import jakarta.persistence.LockModeType;

/** Implementację generuje Spring Data: z nazwy metody albo z zapytania JPQL w @Query. */
public interface BranchRepository extends JpaRepository<Branch, Long> {

    String SUMMARY = """
            select new com.patryk.dto.BranchResponse(b.id, b.branchName, b.maxCapacity,
                (select count(l) from Laptop l where l.branch = b),
                (select avg(r.score) from Rating r where r.branch = b))
            from Branch b
            """;

    String CSV = """
            select new com.patryk.io.BranchCsvRow(b.branchName, b.maxCapacity,
                l.model, l.brand, l.condition, l.year, l.price, l.ramGb, l.batteryHealth)
            from Branch b left join b.laptopList l
            """;

    boolean existsByBranchName(String branchName);

    /** SELECT ... FOR UPDATE: dwa równoczesne żądania nie zajmą razem ostatniego wolnego miejsca. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Branch b where b.id = :id")
    Optional<Branch> findByIdForUpdate(Long id);

    @Query(SUMMARY + "order by b.branchName")
    List<BranchResponse> findSummaries();

    @Query(SUMMARY + "where b.id = :id")
    Optional<BranchResponse> findSummary(Long id);

    @Query(CSV + "order by b.branchName, l.brand, l.model, l.year")
    List<BranchCsvRow> findCsvRows();

    /** LEFT JOIN: pusty oddział daje jeden wiersz, więc pusta lista oznacza brak oddziału. */
    @Query(CSV + "where b.id = :id order by l.brand, l.model, l.year")
    List<BranchCsvRow> findCsvRows(Long id);
}
