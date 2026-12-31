package br.com.joshuamaia.datashield.detection.domain;

import br.com.joshuamaia.datashield.shared.domain.DataType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class DetectionEngineTest {

    private final DetectionEngine engine = new DetectionEngine(BuiltInDetectors.all());

    private List<Detection> scan(String text) { return engine.scan(ScanUnit.line(1, text)); }

    private static String value(String text, Detection d) { return text.substring(d.start(), d.end()); }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            Cliente com CPF 123.456.789-09 ativo       | CPF           | 123.456.789-09                       | true
            CNPJ 12.ABC.345/01DE-35                    | CNPJ          | 12.ABC.345/01DE-35                   | true
            fale com maria@example.com.                | EMAIL         | maria@example.com                    | true
            ligue (83) 99999-0000 hoje                 | PHONE         | (83) 99999-0000                      | true
            celular 83999990000                        | PHONE         | 83999990000                          | false
            CEP 58000-000                              | CEP           | 58000-000                            | true
            pago com 4111 1111 1111 1111 ontem         | CREDIT_CARD   | 4111 1111 1111 1111                  | true
            acesso de 192.0.2.10                       | IP_ADDRESS    | 192.0.2.10                           | true
            acesso de 2001:db8::1                      | IP_ADDRESS    | 2001:db8::1                          | true
            veja https://example.com/a?b=1             | URL           | https://example.com/a?b=1            | true
            nascimento: 10/02/1985                     | BIRTH_DATE    | 10/02/1985                           | false
            born 1985-02-10                            | BIRTH_DATE    | 1985-02-10                           | false
            chave pix 123e4567-e89b-42d3-a456-426614174000 | PIX_KEY   | 123e4567-e89b-42d3-a456-426614174000 | true
            pix: maria@example.com                     | PIX_KEY       | maria@example.com                    | true
            token ghp_EXAMPLEnotARealToken000          | ACCESS_TOKEN  | ghp_EXAMPLEnotARealToken000          | false
            chave AKIAIOSFODNN7EXAMPLE                 | API_KEY       | AKIAIOSFODNN7EXAMPLE                 | false
            db.password=Synthetic-Pass                 | CREDENTIAL    | Synthetic-Pass                       | false
            redis://default:example-pass@cache.example.com | CREDENTIAL | example-pass                        | true
            nome: Pessoa Exemplo                       | PERSON_NAME   | Pessoa Exemplo                       | false
            Entrega na Rua das Flores, 123             | ADDRESS       | Rua das Flores, 123                  | false
            salario: 4500.00                           | FINANCIAL_DATA| 4500.00                              | false
            diagnostico: Condição A                    | HEALTH_DATA   | Condição A                           | false
            """)
    void findsEachKindOfData(String text, DataType type, String expected, boolean confirmed) {
        assertThat(scan(text)).singleElement().satisfies(d -> {
            assertThat(d.type()).isEqualTo(type);
            assertThat(value(text, d)).isEqualTo(expected);
            assertThat(d.confirmed()).isEqualTo(confirmed);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "pedido 12345678901 enviado",               // 11 digits with invalid check digits and no context
            "protocolo 20240115123456",                 // 14 digits, not a CNPJ
            "app.version=1.2.3.4",                      // version, not an address
            "reunião em 10/02/2024",                    // date without birth context
            "nascimento: 31/02/1990",                   // impossible date
            "nascimento: 10/02/2999",                   // future date
            "mail.password=${MAIL_PASSWORD}",           // reference to a secret, not a secret
            "senha: ********",
            "código 58000000",                          // 8 digits without postal context
            "pedido 4111111111111112",                  // fails Luhn and has no context
            "nome_arquivo: relatorio.csv",
            "user name: admin",
            "ref 2024.10.05 às 12:30:45",
            "id 550e8400-e29b-41d4-a716-446655440000",  // UUID without PIX context
            ""})
    void avoidsFalsePositives(String text) { assertThat(scan(text)).isEmpty(); }

    @Test void separatesConfirmedFromPossible() {
        assertThat(scan("cpf 123.456.789-00")).singleElement().satisfies(d -> {
            assertThat(d.confirmed()).isFalse();
            assertThat(d.confidence()).isLessThan(60);
            assertThat(d.ruleId()).isEqualTo("cpf.shape-only");
        });
    }

    @Test void recognisesJwtByStructure() {
        String jwt = "eyJhbGciOiJub25lIn0.eyJzdWIiOiJ4In0.synthetic";
        assertThat(scan("session.token=" + jwt)).singleElement().satisfies(d -> {
            assertThat(d.type()).isEqualTo(DataType.JWT);
            assertThat(d.confirmed()).isTrue();
        });
    }

    @Test void usesColumnNameAsContext() {
        assertThat(engine.scan(new ScanUnit(2, 3, "celular", "83999990000"))).singleElement().extracting(Detection::type).isEqualTo(DataType.PHONE);
        assertThat(engine.scan(new ScanUnit(2, 3, "customerName", "Pessoa Exemplo"))).singleElement().extracting(Detection::type).isEqualTo(DataType.PERSON_NAME);
        assertThat(engine.scan(new ScanUnit(2, 3, "idade", "38"))).singleElement().extracting(Detection::type).isEqualTo(DataType.AGE);
    }

    @Test void findsSeveralValuesWithoutOverlap() {
        String text = "maria@example.com, 123.456.789-09 e (83) 99999-0000";
        List<Detection> found = scan(text);
        assertThat(found).extracting(Detection::type).containsExactly(DataType.EMAIL, DataType.CPF, DataType.PHONE);
        for (int i = 1; i < found.size(); i++) assertThat(found.get(i).start()).isGreaterThanOrEqualTo(found.get(i - 1).end());
    }

    @Test void hostileInputStaysLinear() {
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            for (String piece : List.of("a", "1", "a@", "1.", "eyJ", "=", "rua a ", ":", "x://", "password")) scan(piece.repeat(100_000 / piece.length()));
        });
    }
}
