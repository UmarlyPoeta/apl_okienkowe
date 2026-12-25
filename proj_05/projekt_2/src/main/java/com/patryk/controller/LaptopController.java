package com.patryk.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.patryk.dto.LaptopRequest;
import com.patryk.dto.LaptopResponse;
import com.patryk.model.LaptopCondition;
import com.patryk.service.LaptopService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/laptop")
public class LaptopController {

    private final LaptopService laptopService;

    // wstrzykiwanie przez konstruktor; przy jednym konstruktorze @Autowired jest zbędne
    public LaptopController(LaptopService laptopService) {
        this.laptopService = laptopService;
    }

    @PostMapping
    public ResponseEntity<LaptopResponse> add(@Valid @RequestBody LaptopRequest request) {
        LaptopResponse created = laptopService.add(request);
        return ResponseEntity.created(URI.create("/api/laptop/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    public LaptopResponse get(@PathVariable Long id) {
        return laptopService.get(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        laptopService.delete(id);
    }

    // ---------- własne ----------

    @PutMapping("/{id}")
    public LaptopResponse update(@PathVariable Long id, @Valid @RequestBody LaptopRequest request) {
        return laptopService.update(id, request);
    }

    /** Np. /api/laptop?brand=dell&condition=WORKING */
    @GetMapping
    public List<LaptopResponse> search(
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) LaptopCondition condition) {
        return laptopService.search(brand, condition);
    }
}
