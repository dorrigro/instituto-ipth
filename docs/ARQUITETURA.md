# Arquitetura

## Visão geral

O IPTH é um monólito modular Spring Boot. Todas as páginas são renderizadas no
servidor e compartilham a mesma aplicação, sessão HTTP e transação com o banco.

```text
Navegador
   │ HTTPS
   ▼
Cloudflare / proxy reverso
   │ HTTP privado com cabeçalhos encaminhados
   ▼
Tomcat + Spring Security
   ▼
Controllers MVC
   ▼
Services transacionais
   ▼
Repositories JPA
   ▼
PostgreSQL ou H2
```

Não existe uma SPA separada. Os endpoints JSON existentes servem ações
específicas, como cobrança e atualização de totais, e não constituem uma API
pública geral.

## Camadas

### Entrada da aplicação

`HarmoniaApplication`:

1. carrega um `.env` local, caso exista;
2. valida variáveis obrigatórias quando o perfil contém `prod`;
3. inicializa o contexto Spring.

O carregador de `.env` facilita desenvolvimento. Em produção, as variáveis
devem ser injetadas pelo serviço do sistema operacional; o `StartupGuard`
consulta o ambiente real antes de o Spring iniciar.

### Web

O pacote `web` contém:

- controllers MVC para páginas e formulários;
- controllers de cobrança e retorno público;
- filtros de cache e tratamento de erro;
- `UiAdvice`, que injeta usuário, clínica, CSRF, tema e notificações nos modelos.

Formulários mutáveis usam `POST` e token CSRF. Depois da operação, os
controllers normalmente usam redirect e mensagens flash.

### Segurança

O pacote `security` concentra:

- configuração de rotas por papel;
- autenticação por login e senha;
- controle de sessão;
- bloqueio e contabilização de falhas;
- rate limiting em memória;
- cabeçalhos de segurança;
- criptografia clínica;
- identificação do usuário e IP da sessão.

As regras de URL são complementadas por verificações nos services. Essa dupla
validação é importante para impedir que chamadas diretas contornem a interface.

### Serviços

O pacote `service` contém as regras de negócio. Operações que alteram mais de
uma entidade são transacionais. Exemplos:

- uma sessão paga gera ou atualiza um lançamento;
- uma cobrança aprovada marca a cobrança e a sessão;
- excluir paciente remove cobranças, sessões, lançamentos, prontuários,
  constelações, fichas e anexos associados;
- excluir terapeuta remove vínculos clínicos dependentes e transfere autoria
  administrativa quando necessário.

Exceções de negócio são traduzidas para mensagens controladas, sem expor stack
trace ao usuário.

### Persistência

O pacote `domain` contém entidades JPA e enums. O pacote `repo` contém
interfaces Spring Data e consultas específicas.

O Hibernate opera em modo `validate`: ele não cria nem altera o schema. Toda
mudança estrutural deve ser uma nova migração Flyway em
`src/main/resources/db/migration`.

Anexos clínicos são uma exceção ao armazenamento relacional:

- metadados ficam em `fichas_anexos`;
- bytes cifrados ficam em `data/fichas/<arquivoId>.bin`.

Isso exige disco persistente e backup coordenado entre banco e filesystem.

### Interface

Templates ficam em `src/main/resources/templates`. O layout compartilhado
define navegação, usuário, notificações e tema.

Recursos estáticos ficam em `src/main/resources/static`:

- `css/app.css`: layout responsivo e temas;
- `js/app.js`: interações progressivas;
- `img/`: logos e marcas;
- `fonts/`: fontes locais.

A interface deve continuar funcional sem depender de scripts externos. A CSP
permite apenas scripts do próprio domínio.

## Fluxos principais

### Login

1. `GET /entrar` apresenta o formulário.
2. `POST /entrar` é processado pelo Spring Security.
3. A senha é comparada com BCrypt.
4. Em sucesso, falhas são zeradas, último acesso é gravado e a sessão é
   migrada.
5. Financeiro é redirecionado para `/financeiro`; os demais, para `/painel`.
6. Em falha, o contador do usuário aumenta. Após cinco falhas, a conta fica
   bloqueada por 20 minutos.

### Paciente e agenda

1. Administração ou recepção cadastra o paciente.
2. CPF é normalizado, indexado por HMAC e armazenado cifrado.
3. Telefone e e-mail são cifrados.
4. O paciente recebe terapeuta, método e valor padrão.
5. Administração ou recepção agenda uma sessão.
6. O sistema rejeita conflito de horário para o terapeuta.
7. Recepção atualiza presença, falta, cancelamento ou remarcação.
8. Terapeuta conclui a sessão ao registrar o prontuário.

### Prontuário

Existem dois modelos de registro:

- prontuário e constelação ligados a uma sessão;
- registros clínicos históricos em `ficha_registros`.

Textos clínicos são cifrados antes de persistir. Uploads têm tipo real
validado, limite de tamanho, nome sanitizado e conteúdo cifrado em disco.

Registros históricos de evolução são tratados como imutáveis pela rota de
gravação: uma tentativa de alterar um `registroId` existente é recusada.

### Financeiro

1. Administração ou financeiro cadastra até dez contas.
2. Entradas e retiradas são gravadas como lançamentos.
3. Pagamentos de sessões são refletidos no caixa.
4. Totais consideram lançamentos pagos da clínica quando Open Finance está
   desligado.
5. Extratos podem ser filtrados e exportados em CSV ou XLSX.

### Cobrança

1. Administração, recepção ou financeiro cria cobrança Pix/cartão.
2. É gerado token público aleatório.
3. Com Mercado Pago configurado, a Orders API devolve a URL do Checkout Pro.
4. O paciente abre `/pagar/{token}` e é encaminhado ao checkout.
5. Retorno ou webhook consulta a API do Mercado Pago.
6. Somente um pagamento efetivamente aprovado baixa a cobrança.
7. Se houver sessão vinculada, ela também é marcada como paga.

O webhook não confia apenas no corpo recebido; o identificador é consultado no
Mercado Pago antes da baixa.

## Integrações externas

### Mercado Pago

Implementado no pacote `pagamento`, usando o SDK Java e a Orders API. A
integração depende de URL pública HTTPS estável para retorno e webhook.

### Open Finance

O código de Pluggy e do simulador está preservado no pacote `openfinance`, mas
`harmonia.openfinance.enabled` é `false` por padrão e também no perfil de
produção. Não habilite sem credenciais, consentimento e revisão operacional.

### Cloudflare

Cloudflare não executa este JAR em Pages ou Worker comum. No desenho recomendado
ela fornece DNS, TLS, proteção e túnel até uma VPS que executa a JVM.

## Decisões e consequências

- Monólito: implantação simples e transações locais; escala horizontal exige
  externalizar sessão e rate limit.
- Sessão em memória: adequada para uma instância; múltiplas instâncias precisam
  afinidade ou Spring Session.
- Rate limit em memória: protege uma instância; não é compartilhado entre nós.
- Anexos no disco: simples e cifrado, mas exige volume persistente e backup.
- Criptografia na aplicação: reduz exposição no banco, porém torna a chave
  mestra um ativo crítico.
