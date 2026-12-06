package com.gt3.race_engineer.model.dto;

public record TelemetrySnapshot(
        int carIndex,
        int gear,
        int speedKmh,
        int laps,
        int currentLapTimeMs,
        String carLocation) {

}
