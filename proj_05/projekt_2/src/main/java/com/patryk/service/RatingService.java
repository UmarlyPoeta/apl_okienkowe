package com.patryk.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.patryk.dto.RatingRequest;
import com.patryk.dto.RatingResponse;
import com.patryk.exception.NotFoundException;
import com.patryk.model.Branch;
import com.patryk.model.Rating;
import com.patryk.repository.BranchRepository;
import com.patryk.repository.RatingRepository;

@Service
@Transactional(readOnly = true)
public class RatingService {

    private final RatingRepository ratings;
    private final BranchRepository branches;

    public RatingService(RatingRepository ratings, BranchRepository branches) {
        this.ratings = ratings;
        this.branches = branches;
    }

    public List<RatingResponse> getByBranch(Long branchId) {
        if (!branches.existsById(branchId)) {
            throw NotFoundException.branch(branchId);
        }
        return ratings.findByBranchIdOrderByIdDesc(branchId).stream().map(RatingResponse::from).toList();
    }

    @Transactional
    public RatingResponse add(RatingRequest request) {
        Branch branch = branches.findById(request.branchId())
                .orElseThrow(() -> NotFoundException.branch(request.branchId()));
        Rating rating = new Rating(branch, request.score(), LocalDate.now(), request.comment());
        return RatingResponse.from(ratings.save(rating));
    }
}
