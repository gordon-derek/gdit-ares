package com.example.fafsa.engine;

/** How much a failed rule matters. Only ERROR failures make an application INVALID. */
public enum Severity {
  /** Blocks processing: the application must be corrected. */
  ERROR,
  /** Likely data-entry problem worth reviewing; does not block processing. */
  WARNING
}
