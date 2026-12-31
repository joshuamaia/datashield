package br.com.joshuamaia.datashield.cryptography.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.cryptography.application.ports.out.PasswordHasher;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
class SpringPasswordHasher implements PasswordHasher {

    private static final Pattern ARGON2 = Pattern.compile("\\$argon2id\\$v=19\\$m=(\\d{1,6}),t=(\\d{1,2}),p=(\\d)\\$.+");
    private static final Pattern BCRYPT = Pattern.compile("\\$2[aby]\\$(\\d{2})\\$.{53}");

    // OWASP baseline: 19 MiB, 2 iterations, 1 lane.
    private final Argon2PasswordEncoder argon2 = new Argon2PasswordEncoder(16, 32, 1, 19_456, 2);
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(12);

    @Override
    public String hash(Scheme scheme, String password) {
        return scheme == Scheme.ARGON2ID ? argon2.encode(password) : bcrypt.encode(password);
    }

    /** The cost inside a pasted hash is attacker controlled, so it is capped before any work is done. */
    @Override
    public boolean verify(String password, String hash) {
        Matcher a = ARGON2.matcher(hash);
        if (a.matches()) return cost(a, 1) <= 65_536 && cost(a, 2) <= 10 && cost(a, 3) <= 4 && argon2.matches(password, hash);
        Matcher b = BCRYPT.matcher(hash);
        return b.matches() && cost(b, 1) <= 14 && bcrypt.matches(password, hash);
    }

    private static int cost(Matcher m, int group) { return Integer.parseInt(m.group(group)); }
}
