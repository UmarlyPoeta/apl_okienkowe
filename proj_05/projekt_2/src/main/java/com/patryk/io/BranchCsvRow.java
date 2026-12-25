package com.patryk.io;

import com.patryk.model.LaptopCondition;

/** Wiersz cennika: oddział i jeden z jego laptopów. Pola laptopa są nullami, gdy oddział jest pusty. */
public record BranchCsvRow(
        @CsvColumn("oddzial") String branch,
        @CsvColumn("pojemnosc") Integer capacity,
        @CsvColumn("model") String model,
        @CsvColumn("marka") String brand,
        @CsvColumn("stan") LaptopCondition condition,
        @CsvColumn("rok") Integer year,
        @CsvColumn("cena") Double price,
        @CsvColumn("ram_gb") Integer ramGb,
        @CsvColumn("bateria_procent") Integer batteryHealth
) {}
