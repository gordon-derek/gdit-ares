package com.example.fafsa.api;

import java.util.List;

/**
 * Body of every non-2xx response. {@code code} is stable for clients to branch on; {@code details}
 * names the offending JSON paths where known.
 */
public record ApiError(String requestId, String code, String message, List<String> details) {}
