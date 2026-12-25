package com.patryk.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.patryk.model.Laptop;
import com.patryk.model.LaptopCondition;

public interface LaptopRepository extends JpaRepository<Laptop, Long> {

    long countByBranchId(Long branchId);

    List<Laptop> findByBranchIdOrderById(Long branchId);

    Optional<Laptop> findByBranchIdAndModelAndBrandAndYear(Long branchId, String model, String brand, int year);

    /** Oba filtry są opcjonalne: null oznacza brak filtra. */
    @Query("""
            select l from Laptop l
            where (:brand is null or lower(l.brand) = lower(:brand))
              and (:condition is null or l.condition = :condition)
            order by l.id
            """)
    List<Laptop> search(String brand, LaptopCondition condition);
}
