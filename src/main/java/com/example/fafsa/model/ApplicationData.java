package com.example.fafsa.model;

/**
 * A FAFSA application as submitted. Every component is nullable: missing data is reported by the
 * edit rules (HTTP 200), not rejected at deserialization (HTTP 400).
 */
public record ApplicationData(
    StudentInfo studentInfo,
    DependencyStatus dependencyStatus,
    MaritalStatus maritalStatus,
    SpouseInfo spouseInfo,
    Household household,
    Income income,
    String stateOfResidence) {}
