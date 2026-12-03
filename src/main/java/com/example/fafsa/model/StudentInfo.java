package com.example.fafsa.model;

import java.time.LocalDate;

/** Student identity. {@code ssn} is kept as raw text so format problems reach the SSN rule. */
public record StudentInfo(String firstName, String lastName, String ssn, LocalDate dateOfBirth) {}
