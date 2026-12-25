package com.patryk.dto;

import com.patryk.model.Laptop;
import com.patryk.model.LaptopCondition;

public record LaptopResponse(
        Long id,
        Long branchId,
        String model,
        String brand,
        LaptopCondition condition,
        int year,
        double price,
        int ramGb,
        int batteryHealth
) {
    public static LaptopResponse from(Laptop laptop) {
        return new LaptopResponse(
                laptop.getId(),
                laptop.getBranch().getId(),
                laptop.getModel(),
                laptop.getBrand(),
                laptop.getCondition(),
                laptop.getYear(),
                laptop.getPrice(),
                laptop.getRamGb(),
                laptop.getBatteryHealth());
    }
}
