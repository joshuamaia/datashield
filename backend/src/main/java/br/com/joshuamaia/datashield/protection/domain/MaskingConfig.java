package br.com.joshuamaia.datashield.protection.domain;

import br.com.joshuamaia.datashield.shared.domain.DataShieldException;

import java.util.BitSet;

/**
 * @param mode           how the visible characters are chosen; TYPE_DEFAULT uses the convention of the data type
 * @param visibleStart   characters kept at the beginning
 * @param visibleEnd     characters kept at the end
 * @param positions      1-based positions to hide, such as {@code 1-3,7}
 * @param maskCharacter  replacement character
 * @param preserveFormat keeps separators visible and does not count them
 */
public record MaskingConfig(Mode mode, int visibleStart, int visibleEnd, String positions, char maskCharacter, boolean preserveFormat) {

    public enum Mode { TYPE_DEFAULT, FULL, KEEP_PREFIX, KEEP_SUFFIX, KEEP_BOTH, POSITIONS }

    public static final MaskingConfig DEFAULT = new MaskingConfig(Mode.TYPE_DEFAULT, 0, 0, null, '*', true);
    public static final MaskingConfig FULL = new MaskingConfig(Mode.FULL, 0, 0, null, '*', false);
    private static final int MAX_POSITION = 10_000;

    public MaskingConfig {
        if (mode == null) mode = Mode.TYPE_DEFAULT;
        if (visibleStart < 0 || visibleEnd < 0) throw DataShieldException.invalid("INVALID_MASK", "Visible characters cannot be negative");
        if (Character.isLetterOrDigit(maskCharacter) || Character.isISOControl(maskCharacter) || Character.isWhitespace(maskCharacter)) {
            throw DataShieldException.invalid("INVALID_MASK_CHARACTER", "The mask character must be a visible symbol");
        }
        if (mode == Mode.POSITIONS) parse(positions);
    }

    BitSet hiddenPositions() { return parse(positions); }

    private static BitSet parse(String positions) {
        BitSet set = new BitSet();
        if (positions == null || !positions.matches("\\s*\\d{1,5}(\\s*-\\s*\\d{1,5})?(\\s*,\\s*\\d{1,5}(\\s*-\\s*\\d{1,5})?){0,50}\\s*")) {
            throw DataShieldException.invalid("INVALID_POSITIONS", "Use positions such as 1-3,7");
        }
        for (String part : positions.split(",")) {
            String[] range = part.strip().split("\\s*-\\s*");
            int from = Integer.parseInt(range[0]);
            int to = range.length > 1 ? Integer.parseInt(range[1]) : from;
            if (from < 1 || to < from || to > MAX_POSITION) throw DataShieldException.invalid("INVALID_POSITIONS", "Invalid position range");
            set.set(from - 1, to);
        }
        return set;
    }
}
