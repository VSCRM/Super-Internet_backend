package net.superinternet.backend.dto;

import java.time.LocalDate;

public record BillingSummary(LocalDate period, int charged, int debt, int skipped, int failed) {}
