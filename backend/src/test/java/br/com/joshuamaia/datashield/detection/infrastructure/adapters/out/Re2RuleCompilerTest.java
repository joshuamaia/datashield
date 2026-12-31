package br.com.joshuamaia.datashield.detection.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.detection.domain.*;
import br.com.joshuamaia.datashield.shared.domain.ClassificationLevel;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class Re2RuleCompilerTest {

    private static Detector compile(String pattern, String hint) {
        return new Re2RuleCompiler().compile(new DetectionRule(UUID.randomUUID(), "u", "rule", null, pattern, hint, 80, ClassificationLevel.RESTRICTED, true, Instant.EPOCH, Instant.EPOCH, 0));
    }

    @Test void detectsWithUserLevel() {
        assertThat(compile("EMP-\\d{4}", null).detect(ScanUnit.line(1, "id EMP-1234"))).singleElement()
                .satisfies(d -> assertThat(d.customLevel()).isEqualTo(ClassificationLevel.RESTRICTED));
    }

    @Test void fieldHintRestrictsTheRule() {
        Detector detector = compile("\\d{4}", "matricula");
        assertThat(detector.detect(new ScanUnit(1, 1, "matricula", "1234"))).hasSize(1);
        assertThat(detector.detect(new ScanUnit(1, 1, "ano", "1234"))).isEmpty();
    }

    @Test void catastrophicPatternRunsInLinearTime() {
        Detector detector = compile("(a+)+$", null);
        assertTimeoutPreemptively(Duration.ofSeconds(3), () -> detector.detect(ScanUnit.line(1, "a".repeat(20_000) + "!")));
    }

    @ParameterizedTest @ValueSource(strings = {"(", "(?=x)y", "(a)\\1", "a*", "", " "})
    void rejectsUnsafeOrUselessPatterns(String pattern) {
        assertThatThrownBy(() -> compile(pattern, null)).isInstanceOf(DataShieldException.class);
    }
}
