package br.com.joshuamaia.datashield.playground.application.ports.out;

import br.com.joshuamaia.datashield.playground.application.ports.in.Playground.Sample;
import br.com.joshuamaia.datashield.playground.domain.Scenario;

import java.util.List;

/** Read-only content packaged with the application. */
public interface ScenarioCatalog {
    List<Scenario> scenarios();
    List<Sample> samples();
    /** Fails with NOT_FOUND unless the name is in the catalogue. */
    byte[] sample(String name);
}
