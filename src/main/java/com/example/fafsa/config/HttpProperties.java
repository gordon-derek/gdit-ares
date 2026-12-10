package com.example.fafsa.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * {@code fafsa.http.*}: transport limits.
 *
 * @param maxRequestSize largest request body accepted; bigger ones get 413. The default fits a full
 *     batch of 1000 applications (about 400 KB) with room to spare, and caps what one request can
 *     make the service read.
 */
@ConfigurationProperties("fafsa.http")
public record HttpProperties(@DefaultValue("1MB") DataSize maxRequestSize) {}
