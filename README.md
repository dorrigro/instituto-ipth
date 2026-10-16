# Instituto Centro Terapêutico IPTH

Sistema web interno para operação clínica, recepção, agenda, prontuário,
financeiro e cobranças do Instituto Centro Terapêutico IPTH.

O projeto é uma aplicação monolítica com renderização no servidor. O navegador
recebe HTML produzido por Thymeleaf; regras de negócio, autorização, criptografia
e acesso ao banco permanecem no backend Java.

## Tecnologias

- Java 21 e Spring Boot 4.1.1.
- Spring MVC, Thymeleaf e Tomcat embarcado.
- Spring Security com autenticação por sessão.
- Spring Data JPA e Hibernate.
- Flyway para evolução do banco.
- H2 persistido em arquivo no perfil local.
- PostgreSQL no perfil de produção.
- Mercado Pago SDK para Checkout Pro.
- HTML5, CSS e JavaScript sem framework frontend.

## Módulos

- Administração da equipe, papéis, instituição e auditoria.
- Cadastro de pacientes e dados de recepção.
- Agenda diária, presença, falta, remarcação e conclusão.
- Prontuários de terapia e constelação, notas e anexos cifrados.
- Contas, entradas, retiradas, saldo, extratos CSV/XLSX e pagamentos.
- Cobranças públicas por Pix ou cartão via Mercado Pago.
- Preferências da conta, temas e notificações internas.
- Marca do Sicredi no caixa e no extrato, quando o nome do banco contém “Sicredi”.

## Execução rápida

Pré-requisitos:

- JDK 21 ou superior.
- Maven 3.9 ou superior.

No Windows, usando o Maven incluído localmente quando disponível:

```bat
.tools\apache-maven-3.9.11\bin\mvn.cmd -f pom.xml -DskipTests spring-boot:run "-Dspring-boot.run.profiles=local"
```

Com Maven no `PATH`:

```bat
mvn -f pom.xml -DskipTests spring-boot:run "-Dspring-boot.run.profiles=local"
```

Abra [http://127.0.0.1:8080/entrar](http://127.0.0.1:8080/entrar).

O perfil local cria dados demonstrativos. Eles nunca devem ser usados em
produção:

- Administrador: `admin` / `Harmonia#Admin2026!`
- Financeiro: `financeiro` / `Harmonia#Finan2026!`
- Recepção: `recepcao` / `Harmonia#Recep2026!`
- Terapeuta: `terapeuta` / `Harmonia#Tera2026!`

Para gerar o artefato:

```bat
.tools\apache-maven-3.9.11\bin\mvn.cmd -f pom.xml -DskipTests package
```

O JAR executável é produzido em `target/IPTH.jar`.

## Estrutura principal

```text
src/main/java/br/com/harmonia/
├── config/        inicialização e dados locais
├── domain/        entidades e enums
├── pagamento/     integração com Mercado Pago
├── repo/          repositórios JPA
├── security/      autenticação, autorização e proteção de dados
├── service/       regras de negócio e transações
└── web/           controllers, filtros e composição da interface

src/main/resources/
├── db/migration/  migrações Flyway
├── static/        CSS, JavaScript, imagens e fontes
└── templates/     páginas Thymeleaf

data/
├── harmonia.mv.db banco H2 local
└── fichas/        anexos clínicos cifrados
```

`data/`, `.env`, `.tools/`, certificados e chaves são ignorados pelo Git.

## Documentação

- [Arquitetura e fluxos](docs/ARQUITETURA.md)
- [Funcionalidades e permissões](docs/FUNCIONALIDADES.md)
- [Configuração e variáveis de ambiente](docs/CONFIGURACAO.md)
- [Observações de operação](docs/OBSERVACOES.md)
- [Banco de dados, arquivos e backup](docs/BANCO-E-BACKUP.md)
- [Segurança e limitações conhecidas](docs/SEGURANCA.md)
- [Deploy em VPS com Cloudflare](docs/DEPLOY-VPS-CLOUDFLARE.md)
- [Desenvolvimento e utilitários](docs/DESENVOLVIMENTO.md)

## Produção

O projeto não pode ser publicado diretamente no Cloudflare Pages ou em um
Worker comum, pois depende de JVM, sessões, PostgreSQL e filesystem persistente.
A implantação recomendada é:

```text
Navegador → Cloudflare → Cloudflare Tunnel → VPS → Spring Boot → PostgreSQL
```

O domínio público configurado é `https://sysipth.com.br`. Consulte o
[guia de deploy](docs/DEPLOY-VPS-CLOUDFLARE.md) antes de publicar.

## Avisos importantes

- Nunca versione `.env`, credenciais do Mercado Pago, senha do banco, JSON de
  túnel, certificados ou `HARMONIA_MASTER_KEY`.
- A chave mestra é necessária para decifrar CPF, contato, prontuários e anexos.
  Perder a chave significa perder o acesso aos dados cifrados.
- O backup completo exige PostgreSQL, diretório `data/fichas` e uma cópia
  separada da chave mestra.
- Produção não cria usuário automaticamente. O primeiro administrador deve ser
  provisionado de forma controlada.
- Este repositório contém controles técnicos, mas a operação ainda precisa de
  política de acesso, retenção, resposta a incidentes e adequação à LGPD.
