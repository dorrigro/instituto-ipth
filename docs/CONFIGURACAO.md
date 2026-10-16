# Configuração

Variáveis, perfis e a conta Sicredi. As observações de cada módulo estão em
[OBSERVACOES.md](OBSERVACOES.md).

## Perfis Spring

### `local`

Usado para desenvolvimento:

- porta 8080;
- H2 persistido em `data/harmonia.mv.db`;
- Thymeleaf sem cache;
- cookie de sessão sem atributo `Secure`;
- dados demonstrativos habilitados;
- chave mestra fixa exclusivamente local.

O banco usa modo de compatibilidade PostgreSQL para reduzir diferenças de SQL,
mas H2 não substitui um teste real em PostgreSQL.

### `prod`

Usado em servidor:

- porta definida por `HARMONIA_PORT`, padrão 8443;
- PostgreSQL obrigatório;
- Thymeleaf com cache;
- cookie de sessão `Secure`;
- dados demonstrativos desabilitados;
- chave mestra e credenciais do banco obrigatórias.

Execute produção somente atrás de HTTPS. O perfil `prod` escuta em
`127.0.0.1`. O túnel Cloudflare é quem publica o site. O IP do visitante sai de
`CF-Connecting-IP` apenas quando a conexão TCP chega do próprio servidor. Um
cliente da internet não consegue forjar esse cabeçalho.

## Variáveis obrigatórias em produção

### `SPRING_PROFILES_ACTIVE`

Valor esperado: `prod`.

### `HARMONIA_MASTER_KEY`

Chave AES-256 codificada em Base64. Deve representar exatamente 32 bytes.

Geração em Linux:

```bash
openssl rand -base64 32
```

Não gere uma nova chave após começar a usar o sistema. A nova chave não
decifrará os dados antigos.

### `HARMONIA_DB_URL`

URL JDBC PostgreSQL. Exemplo para banco no mesmo servidor:

```text
jdbc:postgresql://127.0.0.1:5432/harmonia
```

### `HARMONIA_DB_USER`

Usuário PostgreSQL dedicado à aplicação.

### `HARMONIA_DB_PASSWORD`

Senha forte do usuário PostgreSQL.

## Variáveis operacionais

### `HARMONIA_PORT`

Porta interna do Tomcat. Em VPS com Cloudflare Tunnel, use `8080` e exponha
somente em loopback/firewall.

### `HARMONIA_PUBLIC_URL`

URL pública sem barra final. Valor esperado:

```text
https://sysipth.com.br
```

É usada no link público da cobrança e no webhook Pix do Sicredi.

### `HARMONIA_LOCAL_DB_PASSWORD`

Substitui a senha do H2 no perfil local. Não tem efeito no PostgreSQL de
produção.

## Pix Sicredi

A cobrança online usa a API Pix do Sicredi (`PUT /cob/{txid}`), com OAuth2
client credentials e certificado mTLS. Sem essas credenciais, o link interno
ainda é criado e a baixa fica manual.

### `HARMONIA_SICREDI_CLIENT_ID` e `HARMONIA_SICREDI_CLIENT_SECRET`

Par gerado no Portal do Desenvolvedor, sobre o certificado validado.

### `HARMONIA_SICREDI_CHAVE_PIX`

Chave Pix da conta recebedora, cadastrada no Internet Banking. Até 77 caracteres.

### `HARMONIA_SICREDI_CERT_P12` e `HARMONIA_SICREDI_CERT_SENHA`

Arquivo PKCS12 do certificado e da chave privada usados no mTLS. Para montar o
arquivo a partir do PEM entregue pelo Sicredi:

```bash
openssl pkcs12 -export -out sicredi.p12 -inkey chave.key -in certificado.crt
```

### `HARMONIA_SICREDI_API_BASE` e `HARMONIA_SICREDI_TOKEN_URL`

Opcionais. O padrão de produção é `https://api-pix.sicredi.com.br/api/v2` e
`https://api-pix.sicredi.com.br/oauth/token`. Homologação usa o host informado
pelo Sicredi, sempre em `*.sicredi.com.br` e HTTPS.

### `HARMONIA_SICREDI_EXPIRACAO`

Segundos de validade da cobrança imediata. Padrão: 86400.

Regras:

- nunca grave segredo, certificado ou chave Pix no Git, no YAML ou no log;
- a baixa só ocorre depois de `GET /cob/{txid}` com status `CONCLUIDA` e o mesmo valor;
- o webhook é `POST /api/cobrancas/pix`.

## Conta Sicredi

O caixa e o extrato exibem a marca verde do Sicredi quando o campo Banco da
conta contém `Sicredi`, sem diferenciar maiúsculas. Qualquer outro nome usa o
ícone genérico. O saldo do caixa continua sendo a soma dos lançamentos; a API
Pix não importa extrato nem saldo.

Ao vincular a conta da clínica, use por exemplo:

- Nome da conta: `PJ Sicredi`
- Banco: `Sicredi`
- Agência, número e chave Pix reais da instituição

O número completo fica no banco. Na tela e no extrato impresso aparecem a
agência e apenas os três últimos dígitos da conta.

## Rate limit

Valores padrão:

- login: 8 requisições por IP em 300 segundos;
- geral: 80 requisições por IP em 10 segundos.

As rotas de totais financeiros e webhook são excluídas do limite geral.

O contador fica em memória. Reiniciar a aplicação apaga as janelas; executar
mais de uma instância cria limites independentes.

## Sessão

Configuração padrão:

- duração: 20 minutos;
- cookie: `HARMONIASESS`;
- `HttpOnly`;
- `SameSite=Strict`;
- caminho `/`;
- `Secure` no perfil de produção;
- uma sessão concorrente por usuário, substituindo a anterior.

O token CSRF usa o cookie `HARMONIA-CSRF`, com `HttpOnly`, `SameSite=Strict` e
`Secure` em produção.

## Uploads

Limites globais Spring:

- arquivo: 8 MiB;
- requisição multipart: 8 MiB.

O serviço clínico aplica limites menores para imagens e quantidade por
paciente. O Tomcat aceita corpo de até 9 MiB para caber um arquivo de 8 MiB
mais o envelope do formulário. O service continua recusando o arquivo acima de
8 MiB.

## Arquivo `.env`

`.env.example` lista apenas nomes e exemplos não secretos. Para produção em
systemd:

```ini
EnvironmentFile=/opt/ipth/.env
```

Permissões recomendadas:

```bash
chown ipth:ipth /opt/ipth/.env
chmod 600 /opt/ipth/.env
```

O arquivo real é ignorado pelo Git. Confirme antes de cada commit:

```bash
git status --short
git diff --cached
```

## Exemplo de produção sem valores

```dotenv
SPRING_PROFILES_ACTIVE=prod
HARMONIA_PORT=8080
HARMONIA_PUBLIC_URL=https://sysipth.com.br
HARMONIA_MASTER_KEY=
HARMONIA_DB_URL=jdbc:postgresql://127.0.0.1:5432/harmonia
HARMONIA_DB_USER=
HARMONIA_DB_PASSWORD=
HARMONIA_SICREDI_CLIENT_ID=
HARMONIA_SICREDI_CLIENT_SECRET=
HARMONIA_SICREDI_CHAVE_PIX=
HARMONIA_SICREDI_CERT_P12=
HARMONIA_SICREDI_CERT_SENHA=
```

Deixar um valor vazio em um arquivo não satisfaz as validações de produção.
