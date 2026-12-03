package com.example.fafsa.model;

/** Household counts. Wrapper types so a missing count is distinguishable from zero. */
public record Household(Integer numberInHousehold, Integer numberInCollege) {}
