package com.patryk.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.patryk.model.Rating;

public interface RatingRepository extends JpaRepository<Rating, Long> {

    List<Rating> findByBranchIdOrderByIdDesc(Long branchId);
}
