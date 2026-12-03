package com.example.fafsa.model;

import java.math.BigDecimal;

/** Income amounts in dollars. {@link BigDecimal} rather than {@code double} for money. */
public record Income(BigDecimal studentIncome, BigDecimal parentIncome) {}
