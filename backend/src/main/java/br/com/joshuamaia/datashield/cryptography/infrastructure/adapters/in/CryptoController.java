package br.com.joshuamaia.datashield.cryptography.infrastructure.adapters.in;

import br.com.joshuamaia.datashield.cryptography.application.ports.in.CryptoLab;
import br.com.joshuamaia.datashield.cryptography.application.ports.in.CryptoLab.*;
import br.com.joshuamaia.datashield.cryptography.application.ports.out.PasswordHasher.Scheme;
import br.com.joshuamaia.datashield.cryptography.domain.*;
import br.com.joshuamaia.datashield.detection.domain.Validators;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import br.com.joshuamaia.datashield.shared.domain.LocalizedText;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/crypto")
class CryptoController {

    private static final int MAX_TEXT = 50_000;

    record KeyRequest(@NotNull CipherAlgorithm algorithm) { }
    record CipherRequest(@NotNull CipherAlgorithm algorithm, @NotNull UUID keyId, @NotEmpty @Size(max = 200_000) String content) { }
    record EncodingRequest(@NotNull @Size(max = MAX_TEXT) String content, boolean decode) { }
    record EncodingResponse(String result, LocalizedText notice) { }
    /** With {@code secret} the result is an HMAC-SHA256. */
    record HashRequest(Hashing.Algorithm algorithm, @NotNull @Size(max = MAX_TEXT) String content, @Size(min = 8, max = 200) String secret) { }
    record VerifyRequest(@NotNull Hashing.Algorithm algorithm, @NotNull @Size(max = MAX_TEXT) String content, @Size(min = 8, max = 200) String secret, @NotBlank @Size(max = 128) String expected) { }
    record VerifyResponse(boolean matches, String actual) { }
    record AvalancheRequest(@NotNull Hashing.Algorithm algorithm, @NotNull @Size(max = MAX_TEXT) String first, @NotNull @Size(max = MAX_TEXT) String second) { }
    record AvalancheResponse(String first, String second, int differentBits, int totalBits, double percentage) { }
    record PasswordRequest(@NotNull Scheme scheme, @NotEmpty @Size(max = 72) String password) { }
    record PasswordVerifyRequest(@NotEmpty @Size(max = 72) String password, @NotBlank @Size(max = 300) String hash) { }
    record TextRequest(@NotNull @Size(max = 10_000) String content) { }
    record LegacyResponse(List<HashResult> hashes, LocalizedText warning) { }
    record CpfRequest(@NotBlank @Pattern(regexp = "\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}") String cpf) { }
    record FileHashResponse(HashResult hash, Boolean matches) { }

    private final CryptoLab lab;

    CryptoController(CryptoLab lab) { this.lab = lab; }

    @GetMapping("/keys") List<KeyInfo> keys(CurrentUser user) { return lab.keys(user); }

    @PostMapping("/keys") @ResponseStatus(HttpStatus.CREATED)
    KeyInfo generate(CurrentUser user, @Valid @RequestBody KeyRequest request) { return lab.generateKey(user, request.algorithm()); }

    @DeleteMapping("/keys/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void discard(CurrentUser user, @PathVariable UUID id) { lab.discardKey(user, id); }

    @PostMapping("/encrypt")
    CipherResult encrypt(CurrentUser user, @Valid @RequestBody CipherRequest r) {
        if (r.content().length() > MAX_TEXT) throw DataShieldException.invalid("CONTENT_TOO_LONG", "The text is too long");
        return lab.encrypt(user, r.algorithm(), r.keyId(), r.content());
    }

    @PostMapping("/decrypt")
    CipherResult decrypt(CurrentUser user, @Valid @RequestBody CipherRequest r) { return lab.decrypt(user, r.algorithm(), r.keyId(), r.content()); }

    @PostMapping("/base64")
    EncodingResponse base64(@Valid @RequestBody EncodingRequest r) {
        LocalizedText notice = LocalizedText.of("Base64 é apenas uma representação: qualquer pessoa pode revertê-la, sem chave.", "Base64 is only a representation: anyone can reverse it, no key required.");
        if (!r.decode()) return new EncodingResponse(Base64.getEncoder().encodeToString(r.content().getBytes(StandardCharsets.UTF_8)), notice);
        try {
            byte[] decoded = Base64.getMimeDecoder().decode(r.content());
            return new EncodingResponse(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(decoded)).toString(), notice);
        } catch (IllegalArgumentException | CharacterCodingException e) {
            throw DataShieldException.invalid("INVALID_BASE64", "The content is not Base64 encoded text");
        }
    }

    @PostMapping("/hash")
    HashResult hash(CurrentUser user, @Valid @RequestBody HashRequest r) {
        return r.secret() != null ? lab.hmac(user, r.secret(), r.content()) : lab.hash(user, r.algorithm() == null ? Hashing.Algorithm.SHA_256 : r.algorithm(), r.content());
    }

    @PostMapping("/verify")
    VerifyResponse verify(CurrentUser user, @Valid @RequestBody VerifyRequest r) {
        String actual = hash(user, new HashRequest(r.algorithm(), r.content(), r.secret())).hash();
        return new VerifyResponse(Hashing.matches(r.expected(), actual), actual);
    }

    @PostMapping(value = "/files/hash", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    FileHashResponse fileHash(CurrentUser user, @RequestPart MultipartFile file, @RequestParam(defaultValue = "SHA_256") Hashing.Algorithm algorithm,
                              @RequestParam(required = false) @Size(max = 128) String expected) throws IOException {
        try (InputStream in = file.getInputStream()) {
            HashResult result = lab.fileHash(user, algorithm, in);
            return new FileHashResponse(result, expected == null || expected.isBlank() ? null : Hashing.matches(expected, result.hash()));
        }
    }

    @PostMapping("/avalanche")
    AvalancheResponse avalanche(@Valid @RequestBody AvalancheRequest r) {
        Hashing.Avalanche a = lab.avalanche(r.algorithm(), r.first(), r.second());
        return new AvalancheResponse(a.first(), a.second(), a.differentBits(), a.totalBits(), Math.round(a.percentage() * 10) / 10.0);
    }

    @PostMapping("/passwords/hash")
    PasswordResult hashPassword(CurrentUser user, @Valid @RequestBody PasswordRequest r) {
        if (r.password().getBytes(StandardCharsets.UTF_8).length > 72) throw DataShieldException.invalid("CONTENT_TOO_LONG", "The password exceeds 72 bytes");
        return lab.hashPassword(user, r.scheme(), r.password());
    }

    @PostMapping("/passwords/verify")
    VerifyResponse verifyPassword(CurrentUser user, @Valid @RequestBody PasswordVerifyRequest r) { return new VerifyResponse(lab.verifyPassword(user, r.password(), r.hash()), null); }

    @PostMapping("/benchmark") List<Benchmark> benchmark(@Valid @RequestBody TextRequest r) { return lab.benchmark(r.content()); }

    /** Educational only: these algorithms are not accepted by any other operation. */
    @PostMapping("/legacy")
    LegacyResponse legacy(@Valid @RequestBody TextRequest r) {
        return new LegacyResponse(lab.legacy(r.content()), LocalizedText.of("MD5 e SHA-1 são obsoletos: colisões são práticas. Não os use para proteger dados.",
                "MD5 and SHA-1 are obsolete: collisions are practical. Do not use them to protect data."));
    }

    @PostMapping("/low-entropy")
    CpfBruteForce.Result lowEntropy(CurrentUser user, @Valid @RequestBody CpfRequest r) {
        if (!Validators.cpf(r.cpf())) throw DataShieldException.invalid("INVALID_CPF", "Use a synthetic CPF with valid check digits");
        return lab.bruteForceCpf(user, r.cpf());
    }
}
