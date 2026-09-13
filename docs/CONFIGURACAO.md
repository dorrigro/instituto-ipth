# Configuração

## Perfis Spring

### `local`

Usado para desenvolvimento:

- porta 8080;
- H2 persistido em `data/harmonia.mv.db`;
- Thymeleaf sem cache;
- cookie de sessão sem atributo `Secure`;
- dados demonstrativos habilitados;
- chave mestra fixa exclusivamente local;
- Open Finance desativado.

O banco usa modo de compatibilidade PostgreSQL para reduzir diferenças de SQL,
mas H2 não substitui um teste real em PostgreSQL.

### `prod`

Usado em servidor:

- porta definida por `HARMONIA_PORT`, padrão 8443;
- PostgreSQL obrigatório;
- Thymeleaf com cache;
- cookie de sessão `Secure`;
- dados demonstrativos desabilitados;
- chave mestra e credenciais do banco obrigatórias;
- Open Finance desativado.

Execute produção somente atrás de HTTPS e com
`server.forward-headers-strategy=framework`, já definido na configuração base.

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

É usada em links de cobrança, retorno do checkout e webhook.

### `HARMONIA_LOCAL_DB_PASSWORD`

Substitui a senha do H2 no perfil local. Não tem efeito no PostgreSQL de
produção.

## Mercado Pago

### `HARMONIA_MP_ACCESS_TOKEN`

Token privado usado pelo SDK Java para criar e consultar pedidos/pagamentos.
Sem ele, Checkout Pro fica inativo.

### `HARMONIA_MP_PUBLIC_KEY`

Chave pública reservada à integração. A implementação atual cria checkout no
backend e não deve usar o access token no navegador.

Regras:

- use credenciais do ambiente correto;
- configure no painel do Mercado Pago a URL pública HTTPS;
- nunca grave tokens no YAML, Git, log ou documentação;
- valide o webhook em produção com uma cobrança de baixo valor;
- rotacione imediatamente qualquer token exposto.

## Open Finance

### `HARMONIA_OPENFINANCE_ENABLED`

Valor atual recomendado: `false`.

### `HARMONIA_OPENFINANCE_PROVIDER`

Código preservado para `pluggy` ou `sandbox`. Não habilite sandbox em produção.

### `HARMONIA_PLUGGY_CLIENT_ID`

Identificador privado da integração Pluggy.

### `HARMONIA_PLUGGY_CLIENT_SECRET`

Segredo privado da integração Pluggy.

### `HARMONIA_OF_REDIRECT_URI`

URI de retorno prevista para Open Finance:

```text
https://sysipth.com.br/financeiro/open-finance/retorno
```

Mesmo com essas variáveis, a funcionalidade continua desligada no
`application-prod.yml`. A habilitação exige mudança consciente, homologação e
teste do fluxo de consentimento.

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

O token CSRF usa cookie `HARMONIA-CSRF`.

## Uploads

Limites globais Spring:

- arquivo: 8 MiB;
- requisição multipart: 8 MiB.

O serviço clínico aplica limites menores para imagens e quantidade por
paciente. A configuração do Tomcat também limita o corpo de formulário.

Atenção: `SegurancaConfig` atualmente aplica `maxPostSize` de 1 MiB diretamente
no conector, enquanto Spring e YAML permitem até 8 MiB. Dependendo de como o
multipart for interpretado pelo Tomcat, uploads acima de 1 MiB podem ser
recusados antes de chegar ao service. Antes de prometer os limites máximos da
interface, alinhe essas configurações e execute teste real de upload.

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
HARMONIA_OPENFINANCE_ENABLED=false
HARMONIA_MP_ACCESS_TOKEN=
HARMONIA_MP_PUBLIC_KEY=
```

Deixar um valor vazio em um arquivo não satisfaz as validações de produção.
