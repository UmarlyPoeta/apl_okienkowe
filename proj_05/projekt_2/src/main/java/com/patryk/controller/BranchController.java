package com.patryk.controller;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.patryk.dto.BranchRequest;
import com.patryk.dto.BranchResponse;
import com.patryk.dto.FillResponse;
import com.patryk.dto.LaptopResponse;
import com.patryk.dto.RatingResponse;
import com.patryk.service.BranchService;
import com.patryk.service.CsvService;
import com.patryk.service.LaptopService;
import com.patryk.service.RatingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/branch")
public class BranchController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final BranchService branchService;
    private final LaptopService laptopService;
    private final RatingService ratingService;
    private final CsvService csvService;

    public BranchController(BranchService branchService, LaptopService laptopService,
            RatingService ratingService, CsvService csvService) {
        this.branchService = branchService;
        this.laptopService = laptopService;
        this.ratingService = ratingService;
        this.csvService = csvService;
    }

    @PostMapping
    public ResponseEntity<BranchResponse> add(@Valid @RequestBody BranchRequest request) {
        BranchResponse created = branchService.add(request);
        return ResponseEntity.created(URI.create("/api/branch/" + created.id())).body(created);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        branchService.delete(id);
    }

    @GetMapping("/{id}/laptop")
    public List<LaptopResponse> getLaptops(@PathVariable Long id) {
        return laptopService.getByBranch(id);
    }

    @GetMapping("/{id}/fill")
    public FillResponse getFill(@PathVariable Long id) {
        return branchService.getFill(id);
    }

    @GetMapping("/{id}/csv")
    public ResponseEntity<String> getCsv(@PathVariable Long id) {
        return csvFile("oddzial_" + id + ".csv", csvService.exportBranch(id));
    }

    @GetMapping("/csv")
    public ResponseEntity<String> getAllCsv() {
        return csvFile("oddzialy.csv", csvService.exportAll());
    }

    // ---------- własne ----------

    @GetMapping("/{id}")
    public BranchResponse get(@PathVariable Long id) {
        return branchService.get(id);
    }

    @GetMapping("/{id}/rating")
    public List<RatingResponse> getRatings(@PathVariable Long id) {
        return ratingService.getByBranch(id);
    }

    /** Nagłówek Content-Disposition: attachment każe przeglądarce pobrać plik zamiast go wyświetlić. */
    private static ResponseEntity<String> csvFile(String fileName, String content) {
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName).build().toString())
                .body(content);
    }
}
