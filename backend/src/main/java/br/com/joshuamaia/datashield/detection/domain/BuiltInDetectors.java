package br.com.joshuamaia.datashield.detection.domain;

import br.com.joshuamaia.datashield.shared.domain.DataType;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static br.com.joshuamaia.datashield.detection.domain.DetectionMethod.*;
import static br.com.joshuamaia.datashield.detection.domain.FieldDictionary.mentions;

/**
 * Catalogue of native detectors. Every quantifier is bounded, so scanning cost grows linearly with the input.
 */
public final class BuiltInDetectors {

    private static final String NOT_AFTER_WORD = "(?<![\\p{Alnum}])";
    private static final String NOT_BEFORE_WORD = "(?![\\p{Alnum}])";

    private BuiltInDetectors() { }

    public static List<Detector> all() {
        return List.of(new Cpf(), new Cnpj(), new Email(), new Phone(), new Cep(), new CreditCard(), new IpV4(), new IpV6(),
                new Url(), new BirthDate(), new PixKey(), new Jwt(), new AccessToken(), new ApiKey(), new Credential(),
                new ConnectionString(), new StreetAddress(), new FieldName());
    }

    private static Optional<Detection> found(Detection detection) { return Optional.of(detection); }

    static final class Cpf extends RegexDetector {
        Cpf() { super("cpf.check-digit", "(?<![\\p{Alnum}.\\-])(?:\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}|\\d{11})(?![\\p{Alnum}]|[.\\-]\\d)"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            boolean formatted = m.group().indexOf('.') > 0;
            boolean context = mentions(unit.contextBefore(m.start()), "cpf", "documento", "taxpayer");
            if (Validators.cpf(m.group())) {
                int confidence = context ? 99 : formatted ? 95 : 75;
                return found(Detection.confirmed(DataType.CPF, m.start(), m.end(), confidence, CHECK_DIGIT, id()));
            }
            if (context || formatted) {
                return found(Detection.possible(DataType.CPF, m.start(), m.end(), context && formatted ? 55 : 40, HEURISTIC, "cpf.shape-only"));
            }
            return Optional.empty();
        }
    }

    static final class Cnpj extends RegexDetector {
        Cnpj() { super("cnpj.check-digit", NOT_AFTER_WORD + "(?:[0-9A-Z]{2}\\.[0-9A-Z]{3}\\.[0-9A-Z]{3}/[0-9A-Z]{4}-\\d{2}|[0-9A-Z]{12}\\d{2})" + NOT_BEFORE_WORD); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            boolean formatted = m.group().indexOf('/') > 0;
            boolean context = mentions(unit.contextBefore(m.start()), "cnpj");
            boolean numeric = m.group().chars().noneMatch(Character::isLetter);
            if (Validators.cnpj(m.group()) && (formatted || context || numeric)) {
                return found(Detection.confirmed(DataType.CNPJ, m.start(), m.end(), context ? 99 : formatted ? 95 : 75, CHECK_DIGIT, id()));
            }
            if (formatted || context) {
                return found(Detection.possible(DataType.CNPJ, m.start(), m.end(), 45, HEURISTIC, "cnpj.shape-only"));
            }
            return Optional.empty();
        }
    }

    static final class Email extends RegexDetector {
        Email() { super("email.format", "(?<![\\p{Alnum}._%+\\-])[\\p{Alnum}][\\p{Alnum}._%+\\-]{0,63}@(?:[\\p{Alnum}](?:[\\p{Alnum}\\-]{0,61}[\\p{Alnum}])?\\.){1,5}\\p{Alpha}{2,24}" + NOT_BEFORE_WORD); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            if (m.group().contains("..") || m.group().contains(".@")) return Optional.empty();
            return found(Detection.confirmed(DataType.EMAIL, m.start(), m.end(), 96, FORMAT, id()));
        }
    }

    static final class Phone extends RegexDetector {
        private static final Set<Integer> UNASSIGNED = Set.of(20, 23, 25, 26, 29, 30, 36, 39, 40, 50, 52, 56, 57, 58, 59, 60, 70, 72, 76, 78, 80, 90);

        Phone() { super("phone.br-numbering-plan", "(?<![\\p{Alnum}.\\-/])(?:\\+?55[ \\-]?)?(?:\\((\\d{2})\\)|(\\d{2}))[ \\-]?(9\\d{4}|[2-5]\\d{3})([ \\-]?)\\d{4}(?![\\p{Alnum}]|[.\\-/]\\d)"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            int area = Integer.parseInt(m.group(1) != null ? m.group(1) : m.group(2));
            if (area < 11 || UNASSIGNED.contains(area)) return Optional.empty();
            boolean context = mentions(unit.contextBefore(m.start()), "telefone", "tel", "celular", "phone", "mobile", "whatsapp", "fone", "contato");
            boolean formatted = m.group(1) != null || m.group().startsWith("+") || !m.group(4).isEmpty();
            if (formatted) return found(Detection.confirmed(DataType.PHONE, m.start(), m.end(), context ? 95 : 80, FORMAT, id()));
            // Bare digits are far too common (ids, order numbers) to report without context.
            return context ? found(Detection.possible(DataType.PHONE, m.start(), m.end(), 70, FIELD_CONTEXT, "phone.context")) : Optional.empty();
        }
    }

    static final class Cep extends RegexDetector {
        Cep() { super("cep.format", "(?<![\\p{Alnum}.\\-])\\d{5}-?\\d{3}(?![\\p{Alnum}]|[.\\-]\\d)"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            boolean context = mentions(unit.contextBefore(m.start()), "cep", "postal", "zip", "zipcode");
            boolean formatted = m.group().indexOf('-') > 0;
            if (formatted) return found(Detection.confirmed(DataType.CEP, m.start(), m.end(), context ? 96 : 65, FORMAT, id()));
            return context ? found(Detection.possible(DataType.CEP, m.start(), m.end(), 75, FIELD_CONTEXT, "cep.context")) : Optional.empty();
        }
    }

    static final class CreditCard extends RegexDetector {
        CreditCard() { super("card.luhn", "(?<![\\p{Alnum}.\\-])(?:[2-6]\\d{3}([ \\-]?)\\d{4}\\1\\d{4}\\1\\d{4}(?:\\1\\d{1,3})?|3[47]\\d{2}([ \\-]?)\\d{6}\\2\\d{5})" + NOT_BEFORE_WORD); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            boolean context = mentions(unit.contextBefore(m.start()), "cartao", "card", "credito", "credit", "pan");
            if (Validators.luhn(m.group())) return found(Detection.confirmed(DataType.CREDIT_CARD, m.start(), m.end(), context ? 99 : 90, LUHN, id()));
            return context ? found(Detection.possible(DataType.CREDIT_CARD, m.start(), m.end(), 45, HEURISTIC, "card.shape-only")) : Optional.empty();
        }
    }

    static final class IpV4 extends RegexDetector {
        private static final String OCTET = "(?:25[0-5]|2[0-4]\\d|1\\d{2}|[1-9]?\\d)";
        IpV4() { super("ip.v4", "(?<![\\p{Alnum}.])(?:" + OCTET + "\\.){3}" + OCTET + "(?![\\p{Alnum}]|\\.\\d)"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            String context = unit.contextBefore(m.start());
            // "version 1.2.3.4" has the shape of an address but is not one.
            if (mentions(context, "version", "versao", "release", "build")) return Optional.empty();
            return found(Detection.confirmed(DataType.IP_ADDRESS, m.start(), m.end(), mentions(context, "ip", "host", "address", "server", "servidor") ? 97 : 85, FORMAT, id()));
        }
    }

    static final class IpV6 extends RegexDetector {
        IpV6() { super("ip.v6", "(?<![\\p{Alnum}:.])(?=[0-9a-fA-F]{0,4}:[0-9a-fA-F:]{2,36})[0-9a-fA-F:]{3,39}(?![\\p{Alnum}:.])"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            return isIpV6(m.group()) ? found(Detection.confirmed(DataType.IP_ADDRESS, m.start(), m.end(), 92, FORMAT, id())) : Optional.empty();
        }

        static boolean isIpV6(String value) {
            int compressed = value.indexOf("::");
            if (compressed >= 0 && value.indexOf("::", compressed + 1) >= 0) return false;
            int groups = 0;
            for (String part : value.split(":", -1)) {
                if (part.isEmpty()) continue;
                if (part.length() > 4) return false;
                groups++;
            }
            if (compressed < 0) return groups == 8 && value.charAt(0) != ':' && !value.endsWith(":");
            return groups >= 2 && groups <= 7;
        }
    }

    static final class Url extends RegexDetector {
        Url() { super("url.format", "(?i)(?<![\\p{Alnum}])(?:https?|ftp)://[^\\s\"'<>,;|]{3,2000}"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            // Embedded credentials are more relevant than the address itself and have their own detector.
            if (m.group().matches("(?i)[a-z]{3,5}://[^/@\\s]{1,200}:[^/@\\s]{1,200}@.*")) return Optional.empty();
            return found(Detection.confirmed(DataType.URL, m.start(), m.end(), 97, FORMAT, id()));
        }
    }

    static final class BirthDate extends RegexDetector {
        BirthDate() { super("birth-date.context", "(?<![\\p{Alnum}/\\-])(?:(\\d{2})[/\\-.](\\d{2})[/\\-.](\\d{4})|(\\d{4})-(\\d{2})-(\\d{2}))(?![\\d/])"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            String context = unit.contextBefore(m.start());
            // A date alone proves nothing: it is reported only when the surroundings talk about birth.
            if (!mentions(context, "nascimento", "nasc", "nascido", "nascida", "birth", "birthdate", "birthday", "born", "dob")) return Optional.empty();
            LocalDate date = parse(m);
            if (date == null || date.isAfter(LocalDate.now()) || date.isBefore(LocalDate.now().minusYears(125))) return Optional.empty();
            return found(Detection.possible(DataType.BIRTH_DATE, m.start(), m.end(), 90, FIELD_CONTEXT, id()));
        }

        private static LocalDate parse(Matcher m) {
            try {
                if (m.group(4) != null) return LocalDate.of(num(m, 4), num(m, 5), num(m, 6));
                return num(m, 2) > 12 ? LocalDate.of(num(m, 3), num(m, 1), num(m, 2)) : LocalDate.of(num(m, 3), num(m, 2), num(m, 1));
            } catch (DateTimeException e) {
                return null;
            }
        }

        private static int num(Matcher m, int group) { return Integer.parseInt(m.group(group)); }
    }

    static final class PixKey extends RegexDetector {
        PixKey() {
            super("pix.context", "(?i)(?<![\\p{Alnum}])(?:([0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12})"
                    + "|(\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}|\\d{11})|(\\+55\\d{10,11})|([\\p{Alnum}._%+\\-]{1,64}@[\\p{Alnum}.\\-]{3,190}))(?![\\p{Alnum}])");
        }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            if (!mentions(unit.contextBefore(m.start()), "pix")) return Optional.empty();
            if (m.group(2) != null && !Validators.cpf(m.group(2))) return Optional.empty();
            return found(Detection.confirmed(DataType.PIX_KEY, m.start(), m.end(), 100, STRUCTURE, id()));
        }
    }

    static final class Jwt extends RegexDetector {
        Jwt() { super("jwt.structure", "(?<![\\p{Alnum}_\\-.])(eyJ[\\p{Alnum}_\\-]{5,2000})\\.(eyJ[\\p{Alnum}_\\-]{5,8000})\\.([\\p{Alnum}_\\-]{0,2000})"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            try {
                String header = new String(Base64.getUrlDecoder().decode(m.group(1)), StandardCharsets.UTF_8);
                if (header.startsWith("{") && header.contains("\"alg\"")) {
                    return found(Detection.confirmed(DataType.JWT, m.start(), m.end(), 100, STRUCTURE, id()));
                }
            } catch (IllegalArgumentException ignored) {
                // Not Base64URL: keep it as a mere possibility.
            }
            return found(Detection.possible(DataType.JWT, m.start(), m.end(), 50, HEURISTIC, "jwt.shape-only"));
        }
    }

    static final class AccessToken extends RegexDetector {
        AccessToken() { super("token.known-prefix", "(?<![\\p{Alnum}])(?:gh[pousr]_[\\p{Alnum}_]{16,255}|github_pat_[\\p{Alnum}_]{20,255}|glpat-[\\p{Alnum}_\\-]{16,64}|xox[abprs]-[\\p{Alnum}\\-]{10,200}|(?i:bearer)\\s([\\p{Alnum}._~+/\\-]{16,2000}=*))"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            int start = m.group(1) != null ? m.start(1) : m.start();
            return found(Detection.possible(DataType.ACCESS_TOKEN, start, m.end(), 92, KNOWN_PREFIX, id()));
        }
    }

    static final class ApiKey extends RegexDetector {
        private static final Pattern FIELD = Pattern.compile("(?i).*(?:api|access|client|secret|private|encryption|signing).?key.*");

        ApiKey() { super("api-key.known-prefix-or-entropy", "(?<![\\p{Alnum}])(?:((?:AKIA|ASIA)[0-9A-Z]{16}|AIza[\\p{Alnum}_\\-]{30,40}|[spr]k_(?:live|test)_[\\p{Alnum}_]{10,120})|([\\p{Alnum}_\\-+/]{20,200}={0,2}))(?![\\p{Alnum}])"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            if (m.group(1) != null) return found(Detection.possible(DataType.API_KEY, m.start(), m.end(), 93, KNOWN_PREFIX, id()));
            ScanUnit.Field field = unit.field();
            boolean named = field != null && m.start() >= field.start() && FIELD.matcher(field.name()).matches();
            return named && Validators.entropy(m.group(2)) >= 3.0
                    ? found(Detection.possible(DataType.API_KEY, m.start(), m.end(), 85, HEURISTIC, "api-key.field-entropy")) : Optional.empty();
        }
    }

    /** {@code password = value} pairs, ignoring placeholders and references to a secret store. */
    static final class Credential extends RegexDetector {
        private static final Pattern PLACEHOLDER = Pattern.compile("(?i)\\$\\{.*|\\$\\(.*|<.*>|\\{\\{.*|\\*+|null|true|false|none|\"\"|''");

        Credential() { super("credential.assignment", "(?i)(?<![\\p{Alnum}])[\\p{Alnum}_.\\-]{0,60}(?:password|passwd|pwd|senha|secret|token|credential|passphrase)[\\p{Alnum}_\\-]{0,20}[\"']?\\s{0,5}[:=]\\s{0,5}[\"']?([^\\s\"',;]{4,500})"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            if (PLACEHOLDER.matcher(m.group(1)).matches()) return Optional.empty();
            return found(Detection.possible(DataType.CREDENTIAL, m.start(1), m.end(1), 82, FIELD_CONTEXT, id()));
        }
    }

    static final class ConnectionString extends RegexDetector {
        ConnectionString() { super("credential.connection-string", "(?i)[a-z][a-z0-9+.\\-]{1,30}://[^/:@\\s]{0,100}:([^/@\\s]{1,200})@"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            if (m.group(1).startsWith("$")) return Optional.empty();
            return found(Detection.confirmed(DataType.CREDENTIAL, m.start(1), m.end(1), 97, STRUCTURE, id()));
        }
    }

    static final class StreetAddress extends RegexDetector {
        StreetAddress() { super("address.street-pattern", "(?iu)(?<![\\p{L}\\d])(?:rua|avenida|av\\.|travessa|alameda|pra[cç]a|rodovia|estrada)\\s[\\p{L}\\d .º°]{2,60}?,?\\s(?:n[º°.]?\\s?)?\\d{1,5}(?!\\d)"); }

        @Override Optional<Detection> evaluate(ScanUnit unit, Matcher m) {
            return found(Detection.possible(DataType.ADDRESS, m.start(), m.end(), 70, HEURISTIC, id()));
        }
    }

    /** Uses the name of the field (or the key of a {@code key: value} line) when the value has no format of its own. */
    static final class FieldName implements Detector {
        private static final Pattern NUMERIC = Pattern.compile("(?:[A-Z]{2,3}|[$€£]|R\\$)?\\s?-?[\\d.,\\- ]{1,30}[\\dxX]");
        private static final Pattern NAME = Pattern.compile("\\p{L}[\\p{L}'.\\-]{0,40}(?:\\s\\p{L}[\\p{L}\\d'.\\-]{0,40}){0,7}(?:\\s\\d{1,4})?");
        private static final Pattern AGE = Pattern.compile("\\d{1,3}");

        @Override public String id() { return "field-name.dictionary"; }

        @Override public List<Detection> detect(ScanUnit unit) {
            ScanUnit.Field field = unit.field();
            if (field == null || field.end() - field.start() > 300) return List.of();
            String value = unit.text().substring(field.start(), field.end());
            return FieldDictionary.typeOf(field.name())
                    .filter(type -> plausible(type, value))
                    .map(type -> List.of(Detection.possible(type, field.start(), field.end(), 72, FIELD_CONTEXT, id())))
                    .orElse(List.of());
        }

        private static boolean plausible(DataType type, String value) {
            return switch (type) {
                case PERSON_NAME -> NAME.matcher(value).matches();
                case FINANCIAL_DATA -> NUMERIC.matcher(value).matches();
                case AGE -> AGE.matcher(value).matches() && Integer.parseInt(value) <= 125;
                case BIRTH_DATE -> false; // needs a valid date, handled by BirthDate
                default -> value.length() > 1 || type == DataType.DEMOGRAPHIC_ATTRIBUTE;
            };
        }
    }
}
