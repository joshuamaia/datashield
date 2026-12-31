package br.com.joshuamaia.datashield.shared.infrastructure.web;

/** Normalises paging parameters received from clients. */
public record Paging(Integer page, Integer size) {
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    public int number() { return page == null ? 0 : Math.clamp(page, 0, 100_000); }
    public int length() { return size == null ? DEFAULT_SIZE : Math.clamp(size, 1, MAX_SIZE); }
}
