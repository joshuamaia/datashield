package br.com.joshuamaia.datashield.playground.application.ports.in;

import br.com.joshuamaia.datashield.playground.domain.*;
import br.com.joshuamaia.datashield.processing.application.ports.in.ProcessFiles.PreviewRow;
import br.com.joshuamaia.datashield.protection.domain.KAnonymity;
import br.com.joshuamaia.datashield.risk.domain.RiskAssessor;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface Playground {
    record Sample(String name, String extension, long size) { }
    /** Starting point: which fields exist and which types were found, without saying where. */
    record Opened(Scenario scenario, String content, List<String> fields, List<Feedback> data, RiskAssessor.Assessment risk) { }
    record Identification(int score, List<String> correct, List<String> missed, List<String> unexpected) { }
    record Result(Identification identification, List<Feedback> feedback, RiskAssessor.Assessment risk, String output, List<PreviewRow> changes,
                  UUID encryptionKeyId, KAnonymity.Report kBefore, KAnonymity.Report kAfter, boolean riskReached, boolean solved) { }

    List<Scenario> scenarios();
    Opened open(CurrentUser user, String id);
    Result evaluate(CurrentUser user, String id, List<String> identifiedFields, Map<DataType, ProtectionTechnique> choices);
    List<Sample> samples();
    byte[] sample(String name);
}
