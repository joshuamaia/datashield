package br.com.joshuamaia.datashield.processing.application.usecases;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

import java.time.Duration;

@ConfigurationProperties("datashield.processing")
public record ProcessingLimits(@DefaultValue("10MB") DataSize maxFileSize, @DefaultValue("100MB") DataSize maxExpandedSize,
                               @DefaultValue("4") int workers, @DefaultValue("50") int queueCapacity,
                               @DefaultValue("5") int maxActivePerUser, @DefaultValue("30m") Duration retention,
                               @DefaultValue("5m") Duration maxDuration) { }
