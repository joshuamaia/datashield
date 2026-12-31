package br.com.joshuamaia.datashield.reporting.application.ports.out;

import br.com.joshuamaia.datashield.reporting.domain.Dashboard;

import java.time.Instant;

public interface DashboardQuery {
    /** @param ownerId null aggregates every user */
    Dashboard load(String ownerId, Instant since);
}
