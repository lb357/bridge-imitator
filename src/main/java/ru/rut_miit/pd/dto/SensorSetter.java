package ru.rut_miit.pd.dto;

import java.time.Instant;

public record SensorSetter(
   Instant time,
   int id,
   double value
) {}
