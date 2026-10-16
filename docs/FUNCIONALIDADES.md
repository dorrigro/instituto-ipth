# Funcionalidades e permissões

## Papéis

### ADMINISTRADOR

Pode:

- acessar painel, pacientes e agenda;
- criar, atualizar, ativar, desativar e excluir usuários;
- alterar papéis e redefinir senhas;
- manter os dados da instituição;
- consultar os 200 eventos de auditoria mais recentes;
- acessar o financeiro e confirmar cobranças;
- cadastrar e editar pacientes;
- agendar e atualizar sessões.

Restrições importantes:

- não pode excluir o próprio usuário;
- o sistema impede a remoção ou reclassificação do último administrador ativo;
- prontuários clínicos são protegidos pela rota `/prontuario/**`, reservada ao
  papel `TERAPEUTA`.

### FINANCEIRO

Pode:

- acessar contas, caixa, lançamentos e sessões financeiras;
- criar contas e controlar contas ativas;
- lançar entradas e retiradas;
- baixar ou cancelar lançamentos;
- consultar e exportar extrato;
- gerar e confirmar cobranças;
- consultar e-mail e CPF mascarado necessários ao fluxo financeiro.

Não pode acessar cadastro administrativo, prontuário nem as páginas gerais de
pacientes e agenda.

### RECEPCAO

Pode:

- cadastrar, editar, localizar e excluir pacientes;
- consultar telefone e e-mail;
- agendar sessões;
- atualizar situação de recepção;
- gerar e cancelar cobranças;
- registrar itens no histórico do paciente.

Não acessa o módulo financeiro, auditoria ou conteúdo de prontuário.

### TERAPEUTA

Pode:

- consultar pacientes e agenda;
- registrar conclusão da sessão;
- criar prontuário de terapia e constelação;
- criar registros clínicos e anexar documentos ou imagens;
- baixar e excluir anexos clínicos;
- configurar conta, notificações e tema.

Dados de contato são ocultados para esse papel.

O acesso clínico é institucional por definição: qualquer usuário com papel
`TERAPEUTA` pode consultar os pacientes e registros clínicos da instituição.
O terapeuta de referência organiza a agenda e a responsabilidade de
atendimento; ele não isola o prontuário. Na agenda diária, cada terapeuta vê as
próprias sessões.

## Painel

`/painel` resume o dia:

- sessões agendadas;
- presentes;
- pacientes e usuários, conforme o papel;
- entradas, retiradas e saldo para administração;
- notificações internas.

Usuários financeiros são enviados diretamente para `/financeiro`.

## Equipe

Em `/admin/usuarios`, o administrador:

- cria login com 3 a 64 caracteres usando letras minúsculas, números, ponto,
  sublinhado ou hífen;
- define nome, e-mail, papel e estado ativo;
- troca papel;
- redefine senha;
- exclui membro. A autoria de cobranças, anexos e fichas passa para o administrador, e as sessões em que a pessoa era terapeuta são removidas.

Política de senha:

- 8 a 80 caracteres;
- ao menos uma letra minúscula;
- ao menos uma maiúscula;
- ao menos um número;
- ao menos um símbolo.

Ao excluir um membro, pacientes ficam sem terapeuta de referência e os
prontuários ligados às sessões em que ele era o terapeuta podem ser removidos.
Cobranças, anexos e registros de ficha permanecem, com a autoria transferida
para o administrador que exclui. Essa operação deve ser precedida de backup e
revisão administrativa.

## Minha conta

`/conta` permite:

- atualizar e-mail e telefone;
- atualizar nome quando o usuário é administrador;
- escolher tema azul, verde ou lilás;
- ativar notificações de terapia, financeiro e recepção;
- alterar a própria senha.

Redirecionamentos de tema aceitam somente caminhos locais para impedir saída
para domínio externo.

## Instituição

`/admin/clinica` mantém:

- nome;
- telefone;
- cidade;
- texto “Sobre”.

O texto “Sobre” aparece na tela de login.

## Pacientes

Cadastro:

- nome;
- CPF;
- telefone;
- e-mail;
- nascimento;
- terapeuta de referência;
- observação de recepção;
- status;
- método de pagamento;
- valor padrão de sessão.

Regras:

- CPF deve ter 11 dígitos e ser único;
- um novo paciente exige os campos operacionais obrigatórios;
- terapeuta precisa existir e ter papel `TERAPEUTA`;
- métodos de recepção aceitos: Pix, cartão ou dinheiro;
- busca aceita nome ou CPF completo;
- CPF é sempre apresentado mascarado.

A exclusão é em cascata pela camada de serviço e remove dependências clínicas e
financeiras. Faça backup antes de excluir.

## Agenda

`/agenda` trabalha por data e permite:

- selecionar paciente e terapeuta;
- definir início, fim e tipo;
- rejeitar conflito de horário do terapeuta;
- acompanhar estados da sessão;
- registrar valor, pagamento, método e conta;
- refletir sessão paga no caixa.

Estados existentes:

- agendada;
- confirmada;
- aguardando atendimento;
- presente/em atendimento;
- concluída;
- remarcada;
- cancelada;
- falta.

Remarcação exige nova data. Sessões canceladas ou remarcadas deixam de bloquear
o intervalo original no cálculo de conflito.

## Prontuário e fichas

Somente `TERAPEUTA` abre `/prontuario/**` e a tela detalhada de fichas.

Conteúdo suportado:

- nota da sessão;
- observação de constelação;
- registro histórico de terapia;
- registro histórico de constelação;
- arquivos PDF, TXT, DOC e DOCX;
- imagens reconhecidas pelo validador de conteúdo.

Limites:

- até 30 documentos por paciente;
- documento com no máximo 8 MiB;
- até 40 imagens por paciente;
- imagem com no máximo 2 MiB;
- prontuário textual ligado a sessão com 8 a 4.000 caracteres.

O servidor não confia apenas na extensão. O tipo é detectado pelo conteúdo,
o nome é sanitizado e os bytes são cifrados antes da gravação.

Existe uma divergência conhecida: o service aceita os limites acima, mas o
conector Tomcat está configurado com POST máximo de 1 MiB. Arquivos maiores
podem ser rejeitados antecipadamente até essa configuração ser alinhada.

## Financeiro

`/financeiro` apresenta:

- até dez contas;
- entradas;
- retiradas;
- valor atual;
- pendências;
- lançamentos;
- sessões e pagamentos.

Uma conta pode ser ativada ou inativada, mas ao menos uma deve permanecer
ativa. Excluir uma conta também remove seus lançamentos; a operação deve ser
tratada como destrutiva.

Lançamentos registram:

- paciente, quando aplicável;
- conta;
- tipo de entrada ou retirada;
- descrição;
- valor em centavos;
- método;
- estado;
- autoria e datas.

A marca do Sicredi aparece no cartão da conta e no extrato quando o campo
Banco contém “Sicredi”. Outros nomes usam o ícone genérico. O saldo não é
buscado no banco: ele é a soma dos lançamentos pagos.

Exportações:

- `/financeiro/extrato.csv`;
- `/financeiro/extrato.xlsx`.

## Cobranças

Métodos do link:

- Pix, sempre em uma parcela;
- cartão de crédito, de 1 a 12 parcelas.

Sem token do Mercado Pago, a cobrança interna e seu link público ainda podem ser
gerados, mas não haverá URL externa de Checkout Pro.

Estados:

- pendente;
- paga;
- cancelada.

Confirmação manual é restrita a administração e financeiro. Recepção pode
gerar e cancelar cobrança pendente.

Rotas públicas:

- `GET /pagar/{token}`: página pública de uma cobrança;
- `GET|POST /api/cobrancas/notificacao`: callback do Mercado Pago.

## Notificações internas

O sistema monta até 20 itens por usuário:

- terapias do dia;
- pagamentos recentes a conferir;
- sessões agendadas para o dia seguinte.

As notificações são calculadas a partir do banco quando a página é carregada;
não são push, e-mail ou WhatsApp.

## Rotas principais

Públicas:

- `/entrar`;
- `/pagar/{token}`;
- `/api/cobrancas/notificacao`;
- recursos estáticos e páginas de erro.

Autenticadas:

- `/painel`;
- `/conta`;
- `/sair`.

Por módulo:

- `/admin/**`;
- `/pacientes/**`;
- `/agenda/**`;
- `/prontuario/**`;
- `/financeiro/**`;
- `/api/cobrancas/**`.
