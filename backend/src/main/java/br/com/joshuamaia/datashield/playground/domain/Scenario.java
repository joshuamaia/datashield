package br.com.joshuamaia.datashield.playground.domain;

import br.com.joshuamaia.datashield.policy.domain.PolicySubject.Purpose;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import br.com.joshuamaia.datashield.risk.domain.Exposure;
import br.com.joshuamaia.datashield.shared.domain.*;

import java.util.List;

/**
 * @param simulatedRecords size of the fictitious data set the sample stands for
 * @param targetRisk       residual risk that solves the scenario
 * @param mustKeep         types whose analytical value has to survive the protection
 * @param quasiIdentifiers columns measured with k-anonymity, empty when it does not apply
 */
public record Scenario(String id, int number, LocalizedText title, LocalizedText context, LocalizedText objective, LocalizedText explanation,
                       FileFormat format, String sample, Purpose purpose, Exposure exposure, long simulatedRecords, int targetRisk,
                       List<DataType> mustKeep, List<String> quasiIdentifiers, List<ProtectionTechnique> techniques) { }
