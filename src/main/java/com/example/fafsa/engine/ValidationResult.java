package com.example.fafsa.engine;

import java.util.List;

/** Response for one application: every enabled rule's result, in rule id order. */
public record ValidationResult(
    String requestId,
    String ruleSetVersion,
    OverallStatus status,
    Summary summary,
    List<RuleResult> results) {}
