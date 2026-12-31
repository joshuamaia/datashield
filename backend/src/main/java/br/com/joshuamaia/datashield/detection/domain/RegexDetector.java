package br.com.joshuamaia.datashield.detection.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Template for detectors that find candidates with a regular expression and then validate each one. */
abstract class RegexDetector implements Detector {

    private final String id;
    private final Pattern pattern;

    RegexDetector(String id, String regex) {
        this.id = id;
        this.pattern = Pattern.compile(regex);
    }

    @Override
    public final String id() { return id; }

    @Override
    public final List<Detection> detect(ScanUnit unit) {
        List<Detection> found = new ArrayList<>();
        Matcher matcher = pattern.matcher(unit.text());
        while (matcher.find()) evaluate(unit, matcher).ifPresent(found::add);
        return found;
    }

    abstract Optional<Detection> evaluate(ScanUnit unit, Matcher match);
}
