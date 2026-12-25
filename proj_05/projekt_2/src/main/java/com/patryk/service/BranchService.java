package com.patryk.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.patryk.dto.BranchRequest;
import com.patryk.dto.BranchResponse;
import com.patryk.dto.FillResponse;
import com.patryk.exception.ConflictException;
import com.patryk.exception.NotFoundException;
import com.patryk.model.Branch;
import com.patryk.repository.BranchRepository;
import com.patryk.repository.LaptopRepository;

@Service
@Transactional(readOnly = true)
public class BranchService {

    private final BranchRepository branches;
    private final LaptopRepository laptops;

    public BranchService(BranchRepository branches, LaptopRepository laptops) {
        this.branches = branches;
        this.laptops = laptops;
    }

    public List<BranchResponse> getAll() {
        return branches.findSummaries();
    }

    public BranchResponse get(Long id) {
        return branches.findSummary(id).orElseThrow(() -> NotFoundException.branch(id));
    }

    public FillResponse getFill(Long id) {
        BranchResponse branch = get(id);
        double percent = branch.laptopCount() * 100.0 / branch.capacity();
        return new FillResponse(id, branch.laptopCount(), branch.capacity(), Math.round(percent * 100) / 100.0);
    }

    @Transactional
    public BranchResponse add(BranchRequest request) {
        String name = request.name().trim();
        if (branches.existsByBranchName(name)) {
            throw new ConflictException("Oddział \"" + name + "\" już istnieje.");
        }
        Branch branch = branches.save(new Branch(name, request.capacity()));
        return new BranchResponse(branch.getId(), name, branch.getMaxCapacity(), 0L, null);
    }

    /** Usuwa tylko pusty oddział, żeby nie skasować po cichu laptopów. Oceny znikają razem z nim. */
    @Transactional
    public void delete(Long id) {
        Branch branch = branches.findByIdForUpdate(id).orElseThrow(() -> NotFoundException.branch(id));
        long count = laptops.countByBranchId(id);
        if (count > 0) {
            throw new ConflictException("Oddział \"" + branch.getBranchName() + "\" nie jest pusty (laptopy: "
                    + count + "). Najpierw usuń lub przenieś laptopy.");
        }
        branches.delete(branch);
    }
}
