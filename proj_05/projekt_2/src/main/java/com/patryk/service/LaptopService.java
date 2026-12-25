package com.patryk.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.patryk.dto.LaptopRequest;
import com.patryk.dto.LaptopResponse;
import com.patryk.exception.ConflictException;
import com.patryk.exception.NotFoundException;
import com.patryk.model.Branch;
import com.patryk.model.Laptop;
import com.patryk.model.LaptopCondition;
import com.patryk.repository.BranchRepository;
import com.patryk.repository.LaptopRepository;

@Service
@Transactional(readOnly = true)
public class LaptopService {

    private final LaptopRepository laptops;
    private final BranchRepository branches;

    public LaptopService(LaptopRepository laptops, BranchRepository branches) {
        this.laptops = laptops;
        this.branches = branches;
    }

    public LaptopResponse get(Long id) {
        return LaptopResponse.from(find(id));
    }

    public List<LaptopResponse> search(String brand, LaptopCondition condition) {
        return laptops.search(brand, condition).stream().map(LaptopResponse::from).toList();
    }

    public List<LaptopResponse> getByBranch(Long branchId) {
        if (!branches.existsById(branchId)) {
            throw NotFoundException.branch(branchId);
        }
        return laptops.findByBranchIdOrderById(branchId).stream().map(LaptopResponse::from).toList();
    }

    @Transactional
    public LaptopResponse add(LaptopRequest request) {
        Branch branch = lockBranch(request.branchId());
        requireFreeSpace(branch);
        requireUnique(request, null);
        Laptop laptop = new Laptop(branch, request.model().trim(), request.brand().trim(), request.condition(),
                request.year(), request.price(), request.ramGb(), request.batteryHealth());
        return LaptopResponse.from(laptops.save(laptop));
    }

    /** Zastępuje dane laptopa; inne branchId przenosi go do innego oddziału. */
    @Transactional
    public LaptopResponse update(Long id, LaptopRequest request) {
        Laptop laptop = find(id);
        Branch branch = lockBranch(request.branchId());
        if (!laptop.getBranch().getId().equals(branch.getId())) {
            requireFreeSpace(branch);
        }
        requireUnique(request, id);
        // encja jest zarządzana: Hibernate sam wykona UPDATE przy commicie (dirty checking)
        laptop.update(branch, request.model().trim(), request.brand().trim(), request.condition(),
                request.year(), request.price(), request.ramGb(), request.batteryHealth());
        return LaptopResponse.from(laptop);
    }

    @Transactional
    public void delete(Long id) {
        laptops.delete(find(id));
    }

    private Laptop find(Long id) {
        return laptops.findById(id).orElseThrow(() -> NotFoundException.laptop(id));
    }

    private Branch lockBranch(Long id) {
        return branches.findByIdForUpdate(id).orElseThrow(() -> NotFoundException.branch(id));
    }

    private void requireFreeSpace(Branch branch) {
        if (laptops.countByBranchId(branch.getId()) >= branch.getMaxCapacity()) {
            throw new ConflictException("Oddział \"" + branch.getBranchName() + "\" jest pełny ("
                    + branch.getMaxCapacity() + " miejsc).");
        }
    }

    /** @param ownId id edytowanego laptopa (nie jest duplikatem samego siebie) albo null przy dodawaniu */
    private void requireUnique(LaptopRequest request, Long ownId) {
        laptops.findByBranchIdAndModelAndBrandAndYear(request.branchId(), request.model().trim(),
                        request.brand().trim(), request.year())
                .filter(found -> !found.getId().equals(ownId))
                .ifPresent(found -> {
                    throw new ConflictException("W tym oddziale jest już taki laptop (id " + found.getId() + ").");
                });
    }
}
