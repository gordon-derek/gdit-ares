package com.example.fafsa.api;

import com.example.fafsa.model.ApplicationData;
import java.util.List;

/** Several applications validated in one call. */
public record BatchRequest(List<ApplicationData> applications) {}
