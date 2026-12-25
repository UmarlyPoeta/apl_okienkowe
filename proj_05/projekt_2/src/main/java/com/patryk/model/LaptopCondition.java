package com.patryk.model;

// Bez własnego toString(): Jackson 3 zapisuje i czyta enumy w JSON-ie właśnie przez toString().
public enum LaptopCondition {
    WORKING,
    DAMAGED,
    IN_REPAIR,
    IN_TESTING
}
