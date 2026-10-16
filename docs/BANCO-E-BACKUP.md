# Banco de dados, arquivos e backup

## Bancos suportados

### Desenvolvimento

O perfil `local` usa H2 em arquivo:

```text
data/harmonia.mv.db
```

Ele é configurado em modo de compatibilidade com PostgreSQL. Não execute duas
instâncias locais simultaneamente: o H2 mantém lock do arquivo e a segunda
aplicação falhará ao iniciar.

### Produção

O perfil `prod` exige PostgreSQL. Use banco e usuário dedicados, sem acesso
remoto público.

Exemplo:

```sql
CREATE USER ipth WITH PASSWORD 'senha-gerada-fora-do-repositorio';
CREATE DATABASE harmonia OWNER ipth;
```

O usuário precisa criar e alterar objetos para o Flyway executar migrações. Não
use o superusuário `postgres` na aplicação.

## Flyway

Migrações são executadas na inicialização. O Hibernate apenas valida o schema.

Histórico:

- `V1__init.sql`: usuários, pacientes, sessões, prontuários, lançamentos,
  auditoria e instituição.
- `V2__conta.sql`: telefone, registro profissional e especialidade do usuário.
- `V3__nome_clinica.sql`: nome da instituição.
- `V4__tema.sql`: preferência visual.
- `V5__recepcao_fichas.sql`: estados de recepção, pagamento da sessão e
  constelações.
- `V6__contas_bancarias.sql`: contas e vínculo dos lançamentos.
- `V7__movimento_conta.sql`: entrada e retirada.
- `V8__open_finance.sql`: campos antigos de sincronização, removidos em `V17`.
- `V9__logo_banco.sql`: coluna antiga de logo externo, removida em `V17`.
- `V10__fichas_paciente.sql`: notas e anexos.
- `V11__ficha_registros.sql`: registros clínicos históricos.
- `V12__ficha_registros_atualizado.sql`: data de atualização.
- `V13__notificacoes.sql`: preferências de notificação.
- `V14__pagamento_paciente_cobranca.sql`: padrão de pagamento e cobranças.
- `V15__cobranca_metodos_checkout.sql`: métodos aceitos na cobrança.
- `V18__pix_sicredi.sql`: troca a referência externa pelo txid e pelo copia e cola.
- `V16__papel_administrador.sql`: migração de `ADMIN` para `ADMINISTRADOR`.
- `V17__remove_open_finance.sql`: remove colunas e índice do Open Finance.

Regras:

- nunca altere uma migração que já rodou em ambiente compartilhado;
- crie `V17`, `V18` e assim por diante;
- faça backup antes de migração destrutiva;
- teste a migração em cópia do banco;
- não use `ddl-auto=update`.

## Entidades principais

### Usuário

Identidade, senha BCrypt, papel, perfil, tema, preferências, falhas de login,
bloqueio e último acesso.

### Paciente

Dados cadastrais, CPF pesquisável por HMAC, campos cifrados, terapeuta de
referência, observação de recepção, método e valor padrão.

### Sessão

Relaciona paciente e terapeuta, intervalo, tipo, estado, pagamento, método,
valor e autoria.

### Prontuário e constelação

Registros clínicos ligados a sessão e paciente. Conteúdo textual cifrado.

### FichaRegistro

Registro histórico por data e tipo. O HTML clínico é cifrado.

### FichaAnexo

Metadados de documentos e imagens. O conteúdo não fica nessa tabela; fica no
filesystem cifrado.

### ContaBancaria e Lancamento

Contas operacionais e movimentos de entrada/retirada. Lançamentos podem estar
ligados a paciente e sessão.

### Cobranca

Token público, paciente, sessão opcional, valor, método, estado, txid Pix e
autoria.

### Auditoria

Evento operacional com ator, ação, entidade, IP e detalhe sanitizado.

## Integridade entre banco e arquivos

Anexos usam dois recursos:

1. linha em `fichas_anexos`;
2. arquivo cifrado em `data/fichas`.

Copiar somente o banco perde os anexos. Copiar somente a pasta perde metadados,
nomes, tipo e vínculo com paciente.

Uma exclusão pode remover o arquivo antes de concluir a transação do banco.
O filesystem não participa da transação JPA. Após falha de disco, verifique
arquivos órfãos ou metadados sem arquivo.

## Backup de produção

Itens obrigatórios:

- dump PostgreSQL;
- `/opt/ipth/data/fichas`;
- configuração de serviço sem segredos expostos;
- `HARMONIA_MASTER_KEY` em cofre separado;
- inventário das versões do JAR e das migrações.

Exemplo de script manual:

```bash
set -euo pipefail
STAMP="$(date +%Y%m%d-%H%M%S)"
DEST="/var/backups/ipth/$STAMP"
install -d -m 700 "$DEST"

sudo -u postgres pg_dump -Fc harmonia > "$DEST/harmonia.dump"
tar -C /opt/ipth -czf "$DEST/fichas.tar.gz" data/fichas
sha256sum "$DEST/"* > "$DEST/SHA256SUMS"
```

Esse diretório ainda está no mesmo servidor e não é proteção contra perda da
VPS. Depois, envie-o cifrado para armazenamento externo.

Não coloque a chave mestra dentro do mesmo arquivo de backup dos dados. Guarde-a
em cofre de senhas ou mídia offline com acesso controlado.

## Política sugerida

- backup diário;
- retenção diária por 14 dias;
- retenção semanal por 8 semanas;
- retenção mensal conforme obrigação institucional;
- cópia fora da VPS;
- verificação de hash;
- teste de restauração periódico;
- registro de quem executou e acessou o backup.

Defina retenção e descarte com base na LGPD e nas obrigações profissionais da
instituição.

## Restauração

Em servidor limpo:

1. instale a mesma versão principal do PostgreSQL ou uma compatível;
2. crie usuário e banco;
3. pare o serviço IPTH;
4. restaure o dump;
5. restaure `data/fichas` com proprietário `ipth`;
6. configure exatamente a mesma `HARMONIA_MASTER_KEY`;
7. instale o JAR esperado;
8. inicie a aplicação;
9. confirme Flyway e Hibernate nos logs;
10. teste login, paciente, prontuário, anexo e cobrança.

Exemplo:

```bash
systemctl stop ipth
sudo -u postgres pg_restore --clean --if-exists -d harmonia harmonia.dump
tar -C /opt/ipth -xzf fichas.tar.gz
chown -R ipth:ipth /opt/ipth/data
systemctl start ipth
journalctl -u ipth -n 100 --no-pager
```

`--clean` é destrutivo. Use somente no banco correto e após confirmar o backup.

## Backup local

Pare a aplicação antes de copiar:

```text
data/harmonia.mv.db
data/fichas/
```

O perfil local usa uma chave fixa de desenvolvimento. Dados locais não devem
ser promovidos diretamente para produção.
