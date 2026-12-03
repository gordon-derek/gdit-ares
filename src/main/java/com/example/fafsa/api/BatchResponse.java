package com.example.fafsa.api;

import com.example.fafsa.engine.OverallStatus;
import com.example.fafsa.engine.ValidationResult;
import java.util.List;
import java.util.Map;

/**
 * One item per submitted application, in submission order. {@code statusCounts} gives the batch at
 * a glance; each item's {@code index} points back into the request's {@code applications} array.
 */
public record BatchResponse(
    String requestId, Map<OverallStatus, Long> statusCounts, List<Item> items) {

  public record Item(int index, ValidationResult result) {}
}
