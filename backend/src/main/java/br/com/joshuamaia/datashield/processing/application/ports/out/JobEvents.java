package br.com.joshuamaia.datashield.processing.application.ports.out;

import br.com.joshuamaia.datashield.processing.domain.ProcessingJob;

/** Publishes the real progress of a job to whoever is watching. */
public interface JobEvents {
    void publish(ProcessingJob job);
}
