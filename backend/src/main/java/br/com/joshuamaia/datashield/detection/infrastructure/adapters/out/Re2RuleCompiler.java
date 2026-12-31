package br.com.joshuamaia.datashield.detection.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.detection.application.ports.out.RuleCompiler;
import br.com.joshuamaia.datashield.detection.domain.*;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import br.com.joshuamaia.datashield.shared.domain.DataType;
import com.google.re2j.Matcher;
import com.google.re2j.Pattern;
import com.google.re2j.PatternSyntaxException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** RE2 guarantees linear time, so a user pattern can never cause catastrophic backtracking (ReDoS). */
@Component
class Re2RuleCompiler implements RuleCompiler {

    private static final int MAX_MATCHES_PER_UNIT = 1_000;

    @Override
    public Detector compile(DetectionRule rule) {
        if (rule.pattern() == null || rule.pattern().isBlank() || rule.pattern().length() > DetectionRule.MAX_PATTERN_LENGTH) {
            throw DataShieldException.invalid("INVALID_PATTERN", "The expression is empty or too long");
        }
        Pattern pattern;
        try {
            pattern = Pattern.compile(rule.pattern());
        } catch (PatternSyntaxException e) {
            throw DataShieldException.invalid("INVALID_PATTERN", "Invalid or unsupported expression: " + e.getDescription());
        }
        if (pattern.matcher("").find()) {
            throw DataShieldException.invalid("PATTERN_MATCHES_EMPTY", "The expression must not match empty text");
        }
        String hint = rule.fieldHint() == null ? "" : FieldDictionary.normalize(rule.fieldHint());
        return new CustomDetector("custom." + rule.id(), pattern, hint, rule);
    }

    private record CustomDetector(String id, Pattern pattern, String hint, DetectionRule rule) implements Detector {
        @Override
        public List<Detection> detect(ScanUnit unit) {
            if (!hint.isEmpty()) {
                ScanUnit.Field field = unit.field();
                if (field == null || !FieldDictionary.normalize(field.name()).contains(hint)) return List.of();
            }
            List<Detection> found = new ArrayList<>();
            Matcher m = pattern.matcher(unit.text());
            while (found.size() < MAX_MATCHES_PER_UNIT && m.find()) {
                if (m.end() > m.start()) {
                    found.add(new Detection(DataType.CUSTOM, m.start(), m.end(), rule.confidence(), DetectionMethod.CUSTOM_RULE,
                            false, id, rule.classification()));
                }
            }
            return found;
        }
    }
}
