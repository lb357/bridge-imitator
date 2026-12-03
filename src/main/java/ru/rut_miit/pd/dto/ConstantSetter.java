package ru.rut_miit.pd.dto;

import java.time.Instant;

public record ConstantSetter<T>(
   int id,
   T value
) {}
