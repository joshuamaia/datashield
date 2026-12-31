// Generates the synthetic demonstration data in samples/. Deterministic: running it again produces the same text files.
// Documents only satisfy the public check-digit algorithms; nothing here comes from a real person.
import { writeFileSync, mkdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const dir = fileURLToPath(new URL('../samples/', import.meta.url));
mkdirSync(dir, { recursive: true });
const pad = (n, size) => String(n).padStart(size, '0');
const digit = (d) => { const r = [...d].reduce((s, c, i) => s + Number(c) * (d.length + 1 - i), 0) % 11; return r < 2 ? 0 : 11 - r; };
const cpf = (n) => { let d = pad(n, 9); d += digit(d); d += digit(d); return `${d.slice(0, 3)}.${d.slice(3, 6)}.${d.slice(6, 9)}-${d.slice(9)}`; };
const csv = (rows) => rows.map((r) => r.join(',')).join('\n') + '\n';
const save = (name, text) => writeFileSync(dir + name, text);
const cities = ['Cidade Exemplo', 'Vila Fictícia', 'Porto Modelo'];
const cards = ['4111 1111 1111 1111', '5555 5555 5555 4444', '3782 822463 10005', '4012 8888 8888 1881'];
const range = (n) => Array.from({ length: n }, (_, i) => i + 1);

save('customers.csv', csv([
  ['codigo', 'nome', 'cpf', 'email', 'telefone', 'data_nascimento', 'idade', 'cep', 'cidade', 'pedidos'],
  ...range(20).map((i) => [`C${pad(i, 4)}`, `Cliente Fictício ${pad(i, 2)}`, cpf(100 + i), `cliente${pad(i, 2)}@example.com`, `(83) 99999-${pad(i, 4)}`,
    `${pad((i % 28) + 1, 2)}/${pad((i % 12) + 1, 2)}/${1960 + i * 2}`, 66 - i * 2, `58000-${pad(i, 3)}`, cities[i % 3], i % 7]),
]));

save('financial-data.json', JSON.stringify({
  aviso: 'Dados sintéticos para demonstração',
  transacoes: range(12).map((i) => ({
    codigo: `T${pad(i, 5)}`, titular: `Titular Exemplo ${pad(i, 2)}`, cartao: cards[i % 4], chave_pix: i % 2 ? `titular${i}@example.com` : cpf(300 + i),
    saldo: Number((1500.5 + i * 731.25).toFixed(2)), limite: 5000 + i * 500, canal: i % 3 ? 'app' : 'web', ip_origem: `192.0.2.${i}`,
  })),
}, null, 2) + '\n');

save('healthcare.xml', `<?xml version="1.0" encoding="UTF-8"?>
<!-- Registros sintéticos para demonstração -->
<prontuarios>
${range(8).map((i) => `  <registro codigo="R${pad(i, 3)}">
    <paciente>Paciente Exemplo ${pad(i, 2)}</paciente>
    <cpf>${cpf(500 + i)}</cpf>
    <nascimento>${1950 + i * 6}-0${(i % 9) + 1}-15</nascimento>
    <telefone>(11) 98888-${pad(i, 4)}</telefone>
    <diagnostico>${['Condição fictícia A', 'Condição fictícia B', 'Condição fictícia C'][i % 3]}</diagnostico>
    <medicamento>Medicamento Exemplo ${i % 4}</medicamento>
    <setor>${['Triagem', 'Ambulatório'][i % 2]}</setor>
  </registro>`).join('\n')}
</prontuarios>
`);

const jwt = [{ alg: 'none', typ: 'JWT' }, { sub: 'synthetic-user', iss: 'https://example.com', exp: 1 }]
  .map((o) => Buffer.from(JSON.stringify(o)).toString('base64url')).join('.') + '.synthetic';
save('application-config.txt', `# Fictitious configuration. Every credential below is synthetic and does not work anywhere.
app.name=example-store
app.environment=staging
app.version=2.4.1
server.port=8443
server.host=192.0.2.10
db.url=jdbc:postgresql://db.example.com:5432/store
db.username=store_app
db.password=Synthetic-Passw0rd-Example
cache.uri=redis://default:synthetic-cache-pass@cache.example.com:6379
aws.access.key=AKIAIOSFODNN7EXAMPLE
payment.api_key=sk_test_EXAMPLE_NOT_A_REAL_KEY
github.token=ghp_EXAMPLEnotARealToken000
session.jwt=${jwt}
support.email=support@example.com
docs.url=https://docs.example.com/setup
feature.checkout=true
mail.password=\${MAIL_PASSWORD}
`);

// Three people for each combination once age (bands of 10) and postal code (3 digits) are generalised.
save('analytics-customers.csv', csv([
  ['codigo', 'nome', 'email', 'idade', 'cep', 'sexo', 'compras', 'segmento'],
  ...range(24).map((i) => { const g = Math.floor((i - 1) / 3); const k = (i - 1) % 3;
    return [`A${pad(i, 3)}`, `Pessoa Exemplo ${pad(i, 2)}`, `pessoa${pad(i, 2)}@example.com`, 21 + Math.floor(g / 2) * 10 + k * 3,
      `580${pad(10 + i * 3, 2)}-${pad(i * 7, 3)}`, g % 2 ? 'F' : 'M', 3 + ((i * 5) % 17), ['Bronze', 'Prata', 'Ouro'][i % 3]]; }),
]));

save('mixed-sensitive-data.csv', csv([
  ['registro', 'nome', 'documento', 'email', 'telefone', 'cartao', 'salario', 'diagnostico', 'senha', 'ip', 'site', 'observacao'],
  ...range(15).map((i) => [i, `Pessoa Modelo ${pad(i, 2)}`, i % 5 ? cpf(700 + i) : '12.ABC.345/01DE-35', `modelo${i}@example.org`, `(21) 97777-${pad(i, 4)}`, cards[i % 4],
    `${2000 + i * 350}.00`, `Condição fictícia ${'ABC'[i % 3]}`, `Synthetic#Pass${pad(i, 2)}`, `198.51.100.${i}`, `https://example.com/perfil/${i}`,
    i % 4 ? 'Sem pendências' : 'Entrega na Rua Exemplo 100']),
]));
console.log('samples written to', dir);
