package br.com.joshuamaia.datashield.detection.application.ports.out;

import br.com.joshuamaia.datashield.detection.domain.DetectionRule;
import br.com.joshuamaia.datashield.detection.domain.Detector;

/** Turns a user expression into a detector whose execution time is linear, rejecting invalid or oversized patterns. */
public interface RuleCompiler {
    Detector compile(DetectionRule rule);
}
