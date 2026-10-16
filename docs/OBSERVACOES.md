# Observações do sistema

Este texto descreve como o Instituto IPTH se comporta na operação da VPS e o
que ficou de fora desse lançamento. A configuração das variáveis está em
[CONFIGURACAO.md](CONFIGURACAO.md). O deploy está em
[DEPLOY-VPS-CLOUDFLARE.md](DEPLOY-VPS-CLOUDFLARE.md).

## O que vai para a VPS

- Aplicação Spring Boot em uma JVM, atrás de Cloudflare Tunnel.
- PostgreSQL no mesmo servidor, sem porta pública.
- Anexos clínicos cifrados em `/opt/ipth/data/fichas`.
- API Pix do Sicredi para a cobrança da sessão, quando o certificado e as credenciais estiverem no `.env`.
- Marca visual do Sicredi no caixa e no extrato.

## O que não vai para a VPS

- Open Finance, Pluggy e o simulador de consentimento. O código, as rotas e as
  colunas foram removidos. O saldo do caixa é só o dos lançamentos da clínica.
- Logos de outros bancos. Permanecem `sicredi.svg` e o ícone genérico.
- Dados demonstrativos do perfil `local`. Produção não cria `admin`,
  `financeiro`, `recepcao` nem `terapeuta`.
- H2. Produção exige PostgreSQL.

## Sicredi

A cobrança da sessão usa a API Pix. O caixa não consulta saldo nem extrato no
banco: entrada, retirada e pagamento de sessão continuam lançados no sistema.

Para a marca verde aparecer:

1. abra Financeiro;
2. vincule a conta;
3. preencha o campo Banco com `Sicredi`.

Agência e número podem ser informados. O extrato impresso, o CSV e o Excel
mostram a agência e só os três últimos dígitos da conta. O número completo
permanece na tabela `contas_bancarias`.

Se o campo Banco estiver vazio ou tiver outro nome, o cartão usa o ícone
genérico e a cor padrão. O cálculo do saldo não muda.

Há no máximo dez contas. Pelo menos uma precisa permanecer ativa. Excluir uma
conta apaga os lançamentos dela.

## Acesso

- Login em `/entrar`, sessão de 20 minutos, um acesso por vez.
- Papéis: administrador, financeiro, recepção e terapeuta.
- Administrador vê equipe, auditoria e dados da clínica.
- Financeiro vê o caixa e não vê prontuário.
- Recepção vê pacientes e agenda, sem prontuário clínico.
- Terapeuta vê a própria agenda e os prontuários dos pacientes vinculados.
- Cinco senhas erradas bloqueiam o usuário por 20 minutos.
- O primeiro administrador de produção é criado à parte. Não reuse as senhas
  do perfil local.

## Pacientes

CPF, telefone e e-mail são cifrados com a chave mestra. O CPF também gera um
HMAC para impedir cadastro duplicado sem guardar o número em claro.

Um paciente novo exige nome, CPF, telefone, e-mail, nascimento, terapeuta de
referência, forma de pagamento, valor da sessão e observação de recepção.
A observação de recepção não é prontuário.

## Agenda

A agenda é diária. Presença, falta, remarcação e conclusão alteram a sessão.
Quando uma sessão é marcada como paga, o sistema cria ou atualiza o
lançamento correspondente no caixa. Cancele o lançamento na tela financeira se
a baixa tiver sido indevida; a exclusão da conta também remove esses
movimentos.

## Prontuário e anexos

Notas e arquivos ficam cifrados. O diretório `data/fichas` não é servido como
arquivo estático. O download passa pelo serviço autorizado.

Perder `HARMONIA_MASTER_KEY` torna CPF, contato, prontuário e anexos
ilegíveis. Não gere outra chave depois que a clínica começar a gravar dados.
O backup precisa do PostgreSQL, da pasta de fichas e de uma cópia separada
dessa chave.

## Financeiro

Entrada paga menos retirada paga forma o valor atual. Pendências aparecem à
parte e não entram no saldo.

O extrato filtra por conta e período. CSV e Excel saem com o mesmo recorte.
Não há coluna de origem externa: todo movimento nasce na clínica.

## Cobranças

Sem certificado e credenciais do Sicredi, o Pix fica inativo e a cobrança
permanece só como link interno. Com a API configurada:

- a URL pública em `HARMONIA_PUBLIC_URL` precisa ser HTTPS e sem barra final;
- a página `/pagar/{token}` mostra o QR e o copia e cola;
- abrir a página ou receber o webhook consulta `GET /cob/{txid}` antes da baixa;
- só status `CONCLUIDA` com o mesmo valor confirma;
- o corpo do webhook sozinho não confirma pagamento;
- a página pública mostra só o primeiro nome e a inicial do último.

A cobrança online é Pix à vista. Cartão e dinheiro seguem como registro de
recepção, sem checkout.

## Sessão, tema e notificações

Cada usuário escolhe tema e quais avisos internos quer ver. Os avisos são
calculados ao abrir a página. Não há e-mail, WhatsApp nem push.

## Auditoria

Login, falha de login, contas, lançamentos e alterações administrativas
geram registro com ator, ação e IP. A auditoria não guarda conteúdo clínico.

## Limites que continuam valendo

- Uma instância. Sessão e rate limit ficam na memória.
- Login: 8 tentativas por IP em 5 minutos. Conta já bloqueada não tem o prazo
  renovado a cada tentativa.
- Demais rotas: 80 requisições por IP em 10 segundos.
- Webhook de cobrança: 120 avisos por IP em 1 minuto.
- Upload de arquivo até 8 MiB. O pedido HTTP pode chegar a 9 MiB por causa do
  formulário.
- Cookie de sessão `Secure` apenas no perfil `prod`, atrás de HTTPS.
