package br.com.joshuamaia.datashield.processing.domain;

public enum JobStatus {
    RECEIVED, VALIDATING, SCANNING, CLASSIFYING, PROTECTING, GENERATING_OUTPUT, COMPLETED, FAILED, CANCELLED;

    public boolean terminal() { return this.compareTo(COMPLETED) >= 0; }

    /** Stages only move forward; a job may fail or be cancelled from any of them. */
    public boolean canMoveTo(JobStatus next) {
        if (terminal()) return false;
        return next == FAILED || next == CANCELLED || next.ordinal() == ordinal() + 1;
    }
}
