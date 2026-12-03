package com.example.fafsa.model;

/** Spouse identity, expected when {@link MaritalStatus#MARRIED}. */
public record SpouseInfo(String firstName, String lastName, String ssn) {}
