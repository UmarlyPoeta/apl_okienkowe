package com.patryk.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.patryk.dto.BranchResponse;
import com.patryk.service.BranchService;

@RestController
@RequestMapping("/api/storemanager")
public class StoreManagerController {

    private final BranchService branchService;

    public StoreManagerController(BranchService branchService) {
        this.branchService = branchService;
    }

    @GetMapping
    public List<BranchResponse> getBranches() {
        return branchService.getAll();
    }
}
