package com.solar.miuix.data

data class SolarReading(
    val voltage: Double,
    val current: Double,
    val power: Double,
    val energyWh: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis()
)
