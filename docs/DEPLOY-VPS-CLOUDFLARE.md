# Deploy em VPS com Cloudflare

## Arquitetura recomendada

```text
Internet
   │
   ▼
Cloudflare DNS, TLS e proteção
   │ túnel de saída
   ▼
cloudflared na VPS
   │ 127.0.0.1:8080
   ▼
Spring Boot
   │ 127.0.0.1:5432
   ▼
PostgreSQL
```

O computador de desenvolvimento pode ficar desligado. A aplicação, o banco e
o conector Cloudflare ficam na VPS.

Não altere os nameservers do domínio para a Hostinger. O domínio permanece na
Cloudflare.

## VPS sugerida

- Ubuntu 24.04 LTS.
- Datacenter no Brasil.
- 1 vCPU e 4 GiB de RAM como mínimo inicial.
- 2 vCPU e 8 GiB se houver mais usuários, exportações ou margem operacional.
- 50 GiB NVMe ou mais.
- backup do provedor ativo, além do backup próprio.

Use uma VPS, não hospedagem compartilhada, construtor de site, Pages ou Worker
comum.

## Preparação

Entre como root apenas na configuração inicial:

```bash
ssh root@IP_DA_VPS
```

Atualize e instale dependências:

```bash
apt update
apt upgrade -y
apt install -y openjdk-21-jre-headless postgresql postgresql-contrib \
  apache2-utils curl ca-certificates
timedatectl set-timezone America/Sao_Paulo
```

Crie usuário sem login interativo para a aplicação:

```bash
adduser --system --group --home /opt/ipth ipth
install -d -o ipth -g ipth -m 700 /opt/ipth/data/fichas
```

## PostgreSQL

Gere uma senha fora do histórico do shell e abra:

```bash
sudo -u postgres psql
```

Execute substituindo o valor:

```sql
CREATE USER ipth WITH PASSWORD 'SENHA_FORTE';
CREATE DATABASE harmonia OWNER ipth;
\q
```

Confirme que o PostgreSQL não aceita conexões públicas. Para banco local na
mesma VPS, `listen_addresses = 'localhost'` é suficiente.

## Build e envio

No Windows:

```bat
cd /d D:\Sistema
.tools\apache-maven-3.9.11\bin\mvn.cmd -f pom.xml -DskipTests clean package
scp target\IPTH.jar root@IP_DA_VPS:/opt/ipth/IPTH.jar
```

Na VPS:

```bash
chown ipth:ipth /opt/ipth/IPTH.jar
chmod 500 /opt/ipth/IPTH.jar
```

## Ambiente

Crie `/opt/ipth/.env`:

```dotenv
SPRING_PROFILES_ACTIVE=prod
HARMONIA_PORT=8080
HARMONIA_PUBLIC_URL=https://sysipth.com.br
HARMONIA_MASTER_KEY=
HARMONIA_DB_URL=jdbc:postgresql://127.0.0.1:5432/harmonia
HARMONIA_DB_USER=ipth
HARMONIA_DB_PASSWORD=
HARMONIA_SICREDI_CLIENT_ID=
HARMONIA_SICREDI_CLIENT_SECRET=
HARMONIA_SICREDI_CHAVE_PIX=
HARMONIA_SICREDI_CERT_P12=
HARMONIA_SICREDI_CERT_SENHA=
```

Gere a chave mestra uma única vez:

```bash
openssl rand -base64 32
```

Guarde cópia offline e aplique:

```bash
chown ipth:ipth /opt/ipth/.env
chmod 600 /opt/ipth/.env
```

Não mostre o conteúdo do arquivo em suporte, log ou captura de tela.

## Serviço systemd

Crie `/etc/systemd/system/ipth.service`:

```ini
[Unit]
Description=Instituto Centro Terapeutico IPTH
After=network-online.target postgresql.service
Wants=network-online.target

[Service]
Type=simple
User=ipth
Group=ipth
WorkingDirectory=/opt/ipth
EnvironmentFile=/opt/ipth/.env
ExecStart=/usr/bin/java -Xms256m -Xmx768m -jar /opt/ipth/IPTH.jar
Restart=always
RestartSec=5
SuccessExitStatus=143
UMask=0077
NoNewPrivileges=true
PrivateTmp=true
ProtectHome=true
ProtectSystem=strict
ReadWritePaths=/opt/ipth/data

[Install]
WantedBy=multi-user.target
```

Ative:

```bash
systemctl daemon-reload
systemctl enable --now ipth
systemctl status ipth --no-pager
journalctl -u ipth -n 100 --no-pager
```

Teste somente na VPS:

```bash
curl -I http://127.0.0.1:8080/entrar
```

## Primeiro administrador

Produção usa `harmonia.seed=false`; nenhuma conta de teste é criada.

Gere hash BCrypt:

```bash
read -s -p "Senha inicial do administrador: " ADMIN_PASSWORD
echo
ADMIN_HASH="$(htpasswd -bnBC 12 "" "$ADMIN_PASSWORD" | tr -d ':\n')"
unset ADMIN_PASSWORD
```

Insira usando variável do `psql`:

```bash
sudo -u postgres psql -d harmonia -v hash="$ADMIN_HASH" <<'SQL'
INSERT INTO usuarios
  (login, senha_hash, nome_completo, papel, ativo)
VALUES
  ('admin', :'hash', 'Administrador', 'ADMINISTRADOR', true);
SQL
unset ADMIN_HASH
```

Se o login já existir, não execute novamente. Use o próprio sistema para criar
os demais usuários.

## Cloudflare Tunnel

No Cloudflare Zero Trust:

1. abra Networks → Tunnels;
2. use o túnel `sysipth` ou crie um túnel remoto de produção;
3. escolha conector Linux;
4. copie o comando com token;
5. execute somente na VPS;
6. não salve o token no repositório.

O comando fornecido normalmente instala o serviço:

```bash
cloudflared service install TOKEN_FORNECIDO_PELA_CLOUDFLARE
systemctl status cloudflared --no-pager
```

Configure hostnames:

- `sysipth.com.br` → `http://127.0.0.1:8080`;
- `www.sysipth.com.br` → `http://127.0.0.1:8080`.

Depois que a VPS responder:

- pare o `cloudflared` no computador local;
- mantenha apenas o conector da VPS;
- confirme no dashboard que o túnel está saudável.

Não publique registros A/AAAA com o IP da VPS se todo o tráfego entra pelo
túnel.

## Firewall e SSH

Com Cloudflare Tunnel, a aplicação não precisa de portas 80, 443 ou 8080
abertas.

Exemplo com UFW:

```bash
ufw default deny incoming
ufw default allow outgoing
ufw allow OpenSSH
ufw enable
ufw status
```

Depois de validar uma chave SSH:

- desabilite login SSH por senha;
- desabilite login root remoto;
- use usuário administrativo com `sudo`;
- mantenha uma sessão aberta ao testar para evitar bloqueio.

O túnel precisa sair para a Cloudflare. Não bloqueie HTTPS de saída e, para
QUIC, UDP 7844.

## Cloudflare

Configurações recomendadas:

- SSL/TLS em modo Full;
- Always Use HTTPS;
- sem cache para páginas e APIs dinâmicas;
- cache somente para recursos estáticos;
- WAF e proteção de bots com cuidado para não bloquear webhook;
- regra específica para permitir o webhook Pix do Sicredi;
- nenhuma página de autenticação Cloudflare Access diante de `/pagar/**` ou
  `/api/cobrancas/pix`.

Não use modo Flexible: a aplicação precisa reconhecer a requisição original
como HTTPS para cookies e URLs.

## Atualização

No computador:

```bat
git pull
.tools\apache-maven-3.9.11\bin\mvn.cmd -f pom.xml -DskipTests clean package
scp target\IPTH.jar root@IP_DA_VPS:/tmp/IPTH.jar
```

Na VPS:

```bash
systemctl stop ipth
install -o ipth -g ipth -m 500 /tmp/IPTH.jar /opt/ipth/IPTH.jar
systemctl start ipth
journalctl -u ipth -n 100 --no-pager
```

Faça backup antes de versões com migração. Para reduzir indisponibilidade,
prepare o novo JAR e mantenha instruções de rollback compatíveis com o schema.

## Verificação

- `https://sysipth.com.br/entrar` abre com o computador local desligado.
- Certificado HTTPS é válido.
- Cookie de sessão possui `Secure`, `HttpOnly` e `SameSite=Strict`.
- Login local de demonstração não funciona.
- Administrador de produção entra.
- Paciente, sessão, prontuário e anexo funcionam.
- Entrada/retirada e exportação funcionam.
- Cobrança Pix gera o link interno e, com credencial, o QR do Sicredi.
- A página pública e o webhook só baixam depois de consultar a cobrança no Sicredi.
- Conta com banco `Sicredi` mostra a marca verde no caixa e no extrato.
- Reiniciar a VPS preserva banco e anexos.
- Backup pode ser restaurado.

## Diagnóstico

Aplicação:

```bash
systemctl status ipth --no-pager
journalctl -u ipth -f
ss -lntp | grep 8080
curl -I http://127.0.0.1:8080/entrar
```

Banco:

```bash
systemctl status postgresql --no-pager
sudo -u postgres psql -d harmonia -c 'select version();'
```

Túnel:

```bash
systemctl status cloudflared --no-pager
journalctl -u cloudflared -n 100 --no-pager
```

Se a página externa falhar, verifique nessa ordem: Spring Boot, PostgreSQL,
porta local, cloudflared e dashboard da Cloudflare.
