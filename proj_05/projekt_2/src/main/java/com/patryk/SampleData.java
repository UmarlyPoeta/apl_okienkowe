package com.patryk;

import java.time.LocalDate;
import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.patryk.model.Branch;
import com.patryk.model.Laptop;
import com.patryk.model.LaptopCondition;
import com.patryk.model.Rating;
import com.patryk.repository.BranchRepository;
import com.patryk.repository.LaptopRepository;
import com.patryk.repository.RatingRepository;

/** Przy starcie wypełnia pustą bazę przykładowymi danymi (poza testami). */
@Component
@Profile("!test")
public class SampleData implements ApplicationRunner {

    private final BranchRepository branches;
    private final LaptopRepository laptops;
    private final RatingRepository ratings;

    public SampleData(BranchRepository branches, LaptopRepository laptops, RatingRepository ratings) {
        this.branches = branches;
        this.laptops = laptops;
        this.ratings = ratings;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (branches.count() > 0) {
            return;
        }
        Branch krakow = branches.save(new Branch("Kraków", 10));
        Branch warszawa = branches.save(new Branch("Warszawa", 15));
        Branch gdansk = branches.save(new Branch("Gdańsk", 2));
        branches.save(new Branch("Wrocław", 12));

        laptops.saveAll(List.of(
                new Laptop(krakow, "ThinkPad T480", "Lenovo", LaptopCondition.WORKING, 2018, 1199.0, 16, 87),
                new Laptop(krakow, "Latitude 7490", "Dell", LaptopCondition.IN_TESTING, 2018, 999.0, 8, 100),
                new Laptop(krakow, "MacBook Pro 13", "Apple", LaptopCondition.WORKING, 2020, 3499.0, 16, 92),
                new Laptop(warszawa, "ThinkPad T14", "Lenovo", LaptopCondition.WORKING, 2021, 2199.0, 16, 95),
                new Laptop(warszawa, "XPS 13", "Dell", LaptopCondition.IN_REPAIR, 2020, 2799.0, 16, 78),
                // Gdańsk jest celowo pełny, żeby łatwo pokazać błąd 409
                new Laptop(gdansk, "Pavilion 15", "HP", LaptopCondition.WORKING, 2020, 1399.0, 8, 90),
                new Laptop(gdansk, "ThinkPad X1 Carbon", "Lenovo", LaptopCondition.WORKING, 2017, 1499.0, 16, 70)));

        ratings.saveAll(List.of(
                new Rating(krakow, 5, LocalDate.now(), "Szybka obsługa, polecam"),
                new Rating(krakow, 4, LocalDate.now(), ""),
                new Rating(warszawa, 3, LocalDate.now(), "Długa kolejka")));
    }
}
