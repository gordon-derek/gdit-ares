package com.example.fafsa.engine;

/**
 * What a failed rule found.
 *
 * @param field JSON path of the offending field, e.g. {@code studentInfo.ssn}
 * @param message what is wrong, in terms the applicant understands
 * @param howToFix what to change so the rule passes
 */
public record Violation(String field, String message, String howToFix) {}
