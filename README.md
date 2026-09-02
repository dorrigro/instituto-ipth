# Instituto Centro Terapêutico IPTH

Sistema interno para instituição psicoterapêutica: **Administração**, **Financeiro**, **Recepção** e **Terapeutas**.

Stack: HTML5 + CSS + Java (Spring Boot) + SQL (Flyway). A interface é gerada no servidor. Não há API pública, nem console de banco, nem exposição de `.env`, código-fonte ou stack traces.

## Como executar (desenvolvimento)

Com Maven 3.9+ e JDK 21+ (testado com JDK 26):

```bat
mvn -f pom.xml spring-boot:run -Dspring-boot.run.profiles=local
```

Ou, se o Maven estiver em `.tools` após o primeiro setup:

```bat
.tools\apache-maven-3.9.11\bin\mvn.cmd -f pom.xml spring-boot:run -Dspring-boot.run.profiles=local
```

Abra `http://127.0.0.1:8080/entrar`

Contas **somente locais** (troque em produção):

| Papel | Login | Senha |
|---|---|---|
| Administração | admin | Harmonia#Admin2026! |
| Financeiro | financeiro | Harmonia#Finan2026! |
| Recepção | recepcao | Harmonia#Recep2026! |
| Terapeuta | terapeuta | Harmonia#Tera2026! |

## Produção

1. PostgreSQL dedicado, usuário com permissão mínima.
2. Variáveis de ambiente (nunca em arquivo versionado): `HARMONIA_MASTER_KEY` (32 bytes em Base64), `HARMONIA_DB_URL`, `HARMONIA_DB_USER`, `HARMONIA_DB_PASSWORD`.
3. HTTPS na frente (reverse proxy). Cookie `Secure` já entra no perfil `prod`.
4. `harmonia.seed=false` (padrão em produção). Crie o primeiro admin no banco com hash BCrypt, fora deste repositório.
5. `java -jar harmonia.jar --spring.profiles.active=prod`

## Defesa incluída

- Papéis isolados: prontuário só o terapeuta; CPF/contato cifrados (AES-GCM); busca de CPF por HMAC.
- CSRF, sessão HttpOnly + SameSite, sessão de 20 min, 1 sessão por usuário, migração de sessão.
- Bloqueio após falhas de login, rate limit, headers CSP/HSTS/Referrer/Permissions, TRACE desligado.
- Erros genéricos, cache `no-store` em páginas, bloqueio de caminhos `.env` / `.git` / actuator / dumps.
- Auditoria sem conteúdo clínico. Senhas com BCrypt (custo 12) e política mínima.
