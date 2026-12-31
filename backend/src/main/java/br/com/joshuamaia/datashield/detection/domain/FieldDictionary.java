package br.com.joshuamaia.datashield.detection.domain;

import br.com.joshuamaia.datashield.shared.domain.DataType;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Portuguese and English vocabulary that links a field name to the kind of data it usually carries. */
public final class FieldDictionary {

    private record Hint(Set<String> words, Set<String> unless) { }

    private static final Map<DataType, Hint> HINTS = new EnumMap<>(DataType.class);

    static {
        hint(DataType.HEALTH_DATA, "diagnostico diagnosis cid icd medicamento medication alergia allergy doenca disease tratamento treatment exame exam sangue blood prontuario condition condicao", "");
        hint(DataType.BIRTH_DATE, "nascimento birth birthdate birthday dob nasc", "place local city cidade");
        hint(DataType.FINANCIAL_DATA, "saldo balance salario salary renda income limite fatura agencia iban conta account receita", "manager gerente rate name nome tipo type status id email");
        hint(DataType.ADDRESS, "endereco address logradouro rua street avenida", "ip mac email mail web url network");
        hint(DataType.PERSON_NAME, "nome name paciente patient titular cliente customer holder fullname firstname lastname sobrenome surname responsavel",
                "user usuario file arquivo host produto product empresa company fantasia table tabela app application aplicacao server service servico database db class display domain city cidade bucket queue id code codigo status type tipo date data email phone telefone segment segmento since url age idade");
        hint(DataType.AGE, "idade age", "");
        hint(DataType.DEMOGRAPHIC_ATTRIBUTE, "sexo genero gender sex cidade city profissao occupation estado state etnia ethnicity religiao religion", "ip application machine");
    }

    private FieldDictionary() { }

    private static void hint(DataType type, String words, String unless) {
        HINTS.put(type, new Hint(split(words), split(unless)));
    }

    private static Set<String> split(String words) {
        return new HashSet<>(Arrays.asList(words.split(" ")));
    }

    /** Lower-cases, strips accents and splits camelCase, snake_case and punctuation into words. */
    public static String normalize(String value) {
        String spaced = value.replaceAll("(?<=[\\p{Ll}\\d])(?=\\p{Lu})", " ");
        return Normalizer.normalize(spaced, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip();
    }

    public static Optional<DataType> typeOf(String fieldName) {
        if (fieldName == null || fieldName.length() > 80) return Optional.empty();
        Set<String> words = split(normalize(fieldName));
        return HINTS.entrySet().stream()
                .filter(e -> words.stream().anyMatch(e.getValue().words()::contains))
                .filter(e -> words.stream().noneMatch(e.getValue().unless()::contains))
                .map(Map.Entry::getKey).findFirst();
    }

    static boolean mentions(String normalizedContext, String... words) {
        String padded = " " + normalizedContext + " ";
        for (String word : words) if (padded.contains(" " + word + " ")) return true;
        return false;
    }
}
