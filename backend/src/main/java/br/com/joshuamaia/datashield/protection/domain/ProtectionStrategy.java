package br.com.joshuamaia.datashield.protection.domain;

import br.com.joshuamaia.datashield.shared.domain.DataType;
import br.com.joshuamaia.datashield.shared.domain.ProtectionTechnique;

/** Strategy pattern: one implementation for each protection technique. */
public interface ProtectionStrategy {

    /** Parameters that a policy or laboratory may adjust. */
    record Options(MaskingConfig masking, int generalizationLevel) {
        public static final Options DEFAULT = new Options(MaskingConfig.DEFAULT, 1);
        public Options {
            if (masking == null) masking = MaskingConfig.DEFAULT;
            generalizationLevel = Math.clamp(generalizationLevel, 1, 3);
        }
    }

    ProtectionTechnique technique();
    String protect(String value, DataType type, Options options, ProtectionContext context);
}
