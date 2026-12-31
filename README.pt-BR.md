<div align="center">

# DataShield

**Data Privacy & Security Platform**

Detectar. Classificar. Proteger. Governar.

![Java 25](https://img.shields.io/badge/Java-25-1d4ed8) ![Spring Boot 4](https://img.shields.io/badge/Spring_Boot-4.2-1d4ed8) ![NestJS 11](https://img.shields.io/badge/NestJS-11-1d4ed8) ![Angular 21](https://img.shields.io/badge/Angular-21-1d4ed8) ![PostgreSQL 18](https://img.shields.io/badge/PostgreSQL-18-1d4ed8) ![Licença MIT](https://img.shields.io/badge/licença-MIT-1d4ed8)

[English](README.md) · [Arquitetura](docs/architecture.md) · [Modelo de ameaças](docs/threat-model.md) · [API](docs/api.md) · [Desenvolvimento](docs/development.md)

</div>

![Painel de segurança](docs/images/dashboard-dark.png)

O DataShield encontra dados sensíveis em textos e arquivos, explica o risco, protege conforme políticas e guarda evidências
do que foi feito. Roda inteiro na sua máquina, com componentes de código aberto, sem API paga, sem serviço de IA e sem
telemetria.

É um projeto de portfólio. O objetivo é mostrar, em código que funciona, como conceitos de segurança e privacidade (DLP,
privacidade desde a concepção, confiança zero entre serviços, princípios da LGPD e do GDPR) viram decisões de arquitetura.

> Projeto educacional. Não certifica organizações, não garante conformidade jurídica e não promete anonimização
> irreversível. Use dados sintéticos.

## Como rodar

Você precisa do Docker com Compose e de cerca de 4 GB de memória para os contêineres.

```bash
git clone <este repositório> datashield && cd datashield
docker compose up --build
```

Abra <http://localhost:4200> e entre com um dos usuários de demonstração. A primeira construção baixa as dependências e leva
alguns minutos.

| Usuário | Senha | Perfil | Pode |
|---|---|---|---|
| `admin.dev` | `dev-only-admin` | Administrador | Tudo |
| `analyst.dev` | `dev-only-analyst` | Analista de segurança | Analisar, proteger, gerir políticas e controles |
| `auditor.dev` | `dev-only-auditor` | Auditor | Ler, trilha de auditoria, relatórios |
| `viewer.dev` | `dev-only-viewer` | Leitor | Ler, laboratórios, cenários |

**Essas contas e todos os valores `dev-only-` são públicos e existem só para desenvolvimento local.** Leia o
[SECURITY.md](SECURITY.md) antes de expor a plataforma.

## O que ele faz

| Módulo | Destaques |
|---|---|
| **Painel** | Indicadores e gráficos só com análises reais, todos com visão em tabela |
| **Scanner** | Vinte tipos de dado com dígito verificador e contexto, regras RE2 próprias, posição, confiança, confirmado ou possível |
| **Classificação** | Público, Interno, Confidencial, Restrito; matriz editável; ajuste manual exige motivo |
| **Mascaramento** | Por tipo ou personalizado, com antes e depois |
| **Anonimização** | Generalização, supressão, tokens, pseudônimos HMAC, k-anonimato antes e depois |
| **Criptografia** | AES-256-GCM, RSA-OAEP, criptografia híbrida, chaves temporárias |
| **Hash** | SHA-2, HMAC, Argon2id, bcrypt e por que hash de CPF não é anonimização |
| **Proteção de arquivos** | CSV, JSON, XML, XLSX e TXT em segundo plano, progresso real por SSE, download que expira |
| **Políticas** | Condições visuais, prioridades, versões, simulação, conflitos, importação e exportação |
| **Análise de risco** | Índice de 0 a 100 com os pontos de cada fator |
| **Conformidade** | Dez conceitos da LGPD e do GDPR, verificações automáticas separadas das declarações manuais, relatório de lacunas |
| **Auditoria e relatórios** | Trilha pesquisável, só de inclusão, com cadeia de hash verificável; CSV, PDF e JSON |

Há ainda seis **cenários práticos**, com dados sintéticos, uma meta e retorno para cada escolha.

<table>
<tr><td width="50%"><img src="docs/images/scanner.png" alt="Resultado do scanner com valores mascarados e confiança"><p align="center">Scanner</p></td><td width="50%"><img src="docs/images/files.png" alt="Proteção de arquivos com um processamento concluído"><p align="center">Proteção de arquivos</p></td></tr>
<tr><td><img src="docs/images/policies.png" alt="Lista de políticas com prioridades e versões"><p align="center">Políticas</p></td><td><img src="docs/images/compliance.png" alt="Controles de conformidade"><p align="center">Conformidade</p></td></tr>
<tr><td><img src="docs/images/audit.png" alt="Trilha de auditoria com filtros"><p align="center">Auditoria</p></td><td><img src="docs/images/anonymization.png" alt="Laboratório de anonimização"><p align="center">Anonimização</p></td></tr>
</table>

Mais imagens: [análise de risco](docs/images/risk.png), [cenário](docs/images/scenario.png), [hash](docs/images/hashing.png),
[criptografia](docs/images/cryptography.png), [celular](docs/images/phone.png), [Grafana](docs/images/grafana.png).
A interface existe em português e inglês.

### Experimente primeiro

1. Entre como `analyst.dev`, abra o **Scanner**, carregue o exemplo `application-config.txt` e analise.
2. Abra **Proteção de arquivos**, escolha o exemplo `customers.csv` e baixe o arquivo protegido.
3. Entre como `auditor.dev`, abra **Auditoria** e verifique a cadeia: as duas operações estão lá.
4. Abra o **Laboratório prático** e tente levar o risco do primeiro cenário até a meta.

## Arquitetura

```mermaid
flowchart LR
  user([Navegador]) --> web[Angular + Nginx]
  user -- login --> kc[Keycloak]
  web -- sessão por cookie --> bff[BFF NestJS]
  bff -- OIDC + PKCE --> kc
  bff -- access token --> api[Spring Boot<br/>monólito modular]
  api --> db[(PostgreSQL)]
  api --> tmp[/tmpfs/]
```

- **Back-end:** Java 25, Spring Boot 4, treze módulos hexagonais com domínio livre de framework, verificado pelo ArchUnit.
- **BFF:** NestJS 11. Guarda os tokens e a sessão, confere CSRF, perfil e entrada, repassa uploads e eventos. Nenhuma regra de proteção de dados.
- **Front-end:** Angular 21 com componentes standalone, signals e rotas sob demanda, PrimeNG e Chart.js.
- **Dados:** o banco não tem coluna para conteúdo de arquivo nem para valor identificado.

Como um arquivo é protegido:

```mermaid
flowchart LR
  A[Envio] --> B[Confere conteúdo<br/>e tamanho] --> C[Detecta] --> D[Classifica] --> E[Aplica políticas] --> F[Arquivo protegido<br/>expira em 30 min]
  B -. original .-> X[Apagado ao fim do<br/>processamento]
  E --> G[Metadados, risco<br/>e evento de auditoria]
```

Diagramas de sequência, mapa de módulos e modelo de dados estão em [docs/architecture.md](docs/architecture.md). Os motivos das
principais escolhas estão nos [registros de decisão](docs/adr/README.md). A documentação técnica está em inglês.

## Segurança e privacidade

- Os tokens nunca chegam ao navegador. O cookie é `HttpOnly`, `SameSite` e, em HTTPS, `Secure`.
- O perfil é conferido no BFF **e** no back-end. Todo registro é filtrado pelo dono.
- O original é apagado após o processamento, o resultado expira em 30 minutos e, no Docker, os arquivos só existem em memória.
- Expressões dos usuários rodam em tempo linear. Arquivos compactados são medidos antes da leitura. Macros e entidades externas de XML são recusadas.
- Só a criptografia padrão do Java. As chaves são temporárias e nunca são gravadas.
- Logs, erros e métricas não levam valores. Um identificador de correlação acompanha cada requisição de ponta a ponta.
- Os contêineres rodam sem root, sem privilégios e com sistema de arquivos somente leitura. Banco e back-end não são publicados.

O que continua em aberto está escrito: [modelo de ameaças](docs/threat-model.md) e [privacidade e retenção](docs/privacy.md).

**Limitações conhecidas**

- A detecção usa padrões, dígitos verificadores, nomes de campo e contexto. Ela deixa passar casos e aponta coisas que não são dados pessoais.
- Nomes e endereços são reconhecidos principalmente pelo nome do campo e por rótulos, não em texto livre.
- Planilhas perdem macros, gráficos, comentários e metadados, e fórmulas viram texto.
- Um valor cifrado em arquivo só pode ser decifrado enquanto a chave temporária existir: 60 minutos ou até reiniciar.
- Sessões, chaves e processamentos ficam em memória, então a plataforma roda em uma única instância.
- Os metadados das análises ficam até o usuário apagar. Não há expiração automática para eles.

## Testes

| Suíte | Resultado em 31/12/2026 | Cobertura de linhas |
|---|---|---|
| Back-end: unidade, arquitetura, integração com PostgreSQL real | 316 passaram | 96,3%, domínio 96,9% |
| BFF: unidade, autorização, contrato, streaming | 93 passaram | 98,4% |
| Front-end: serviços, componentes, formulários, navegação, traduções | 54 passaram | 74,8% |
| Ponta a ponta e acessibilidade (axe, regras WCAG 2.2 A e AA, tema claro e escuro) | 58 passaram | |

A construção falha se o domínio ficar abaixo de 80%. Regras automáticas de acessibilidade acham só parte dos problemas, então
isso não é uma declaração de conformidade com a WCAG. Os comandos estão em [docs/development.md](docs/development.md#tests).

O CI também roda lint, npm audit, Gitleaks, Trivy e gera o SBOM; o OWASP Dependency-Check roda toda semana.

## Projeto

```
frontend/         Aplicação Angular e testes de ponta a ponta
bff/              Backend for frontend em NestJS
backend/          API Spring Boot
infrastructure/   Realm do Keycloak, PostgreSQL, Prometheus, Grafana
samples/          Arquivos sintéticos, também disponíveis dentro da aplicação
docs/             Arquitetura, ameaças, privacidade, risco, API, decisões
scripts/          Testes, exemplos e arquivos gerados
```

```bash
docker compose --profile observability up --build     # Prometheus :9090 e Grafana :3001 (admin / dev-only-grafana)
```

Referência da API e exemplos em cURL: [docs/api.md](docs/api.md). Fórmula do risco: [docs/risk-model.md](docs/risk-model.md).

## Próximos passos

Ideias, ainda não implementadas:

- Retenção configurável para os metadados das análises
- Publicar o último hash da auditoria em um lugar externo
- Armazenamento compartilhado de sessões, para mais de uma instância
- l-diversidade e t-proximidade ao lado do k-anonimato
- PDF e DOCX como entrada

## Licença e autor

[MIT](LICENSE). Criado por **Joshua Maia Rodrigues**. Contribuições seguem o [CONTRIBUTING.md](CONTRIBUTING.md).
