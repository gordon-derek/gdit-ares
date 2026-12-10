package com.example.fafsa.engine;

/**
 * What a failed rule found.
 *
 * @param field JSON path of the offending field, e.g. {@code studentInfo.ssn}; when several fields
 *     of one object are at fault together, the path of that object, e.g. {@code income}. Always a
 *     single path, so clients can use it to highlight a form field.
 * @param message what is wrong, in terms the applicant understands
 * @param howToFix what to change so the rule passes
 */
public record Violation(String field, String message, String howToFix) {}
