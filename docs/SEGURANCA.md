# Segurança

## Modelo de ameaça

O sistema trata dados pessoais, clínicos e financeiros. Os controles do código
reduzem exposição acidental e abuso comum, mas não substituem:

- gestão de identidade da instituição;
- atualização do sistema operacional;
- monitoramento;
- backup testado;
- política de retenção;
- treinamento de usuários;
- plano de resposta a incidentes;
- análise jurídica e adequação à LGPD.

## Autenticação

- Login e senha processados pelo Spring Security.
- Senhas armazenadas com BCrypt, custo 12.
- Política mínima de complexidade aplicada na criação e troca.
- Após cinco falhas válidas para um usuário ativo, a conta é bloqueada por
  20 minutos.
- Falhas e sucessos de login entram na auditoria.
- Em sucesso, o identificador da sessão é migrado para reduzir fixation.
- Apenas uma sessão concorrente é mantida por usuário.

O rate limit de login opera por IP e, por padrão, aceita oito tentativas em
cinco minutos. Ele é adicional ao bloqueio por usuário.

## Autorização

As rotas são protegidas por quatro papéis:

- `ADMINISTRADOR`;
- `FINANCEIRO`;
- `RECEPCAO`;
- `TERAPEUTA`.

Existem verificações tanto na cadeia HTTP quanto nos services. Operações
sensíveis, como alterar usuário, confirmar cobrança e editar prontuário, não
devem depender apenas de esconder botões.

### Escopo clínico institucional

O modelo de autorização é intencionalmente baseado em papel. Qualquer usuário
com papel `TERAPEUTA` recebe acesso clínico ao conjunto de pacientes e
prontuários da instituição.

O campo de terapeuta de referência é usado para organização da agenda,
responsabilidade de atendimento e visualização das sessões do dia. Ele não é
uma fronteira de segurança entre prontuários.

Consequências operacionais:

- conceda `TERAPEUTA` somente a profissionais autorizados ao acervo clínico;
- revogue ou desative o acesso imediatamente no desligamento;
- use auditoria e política institucional para detectar consulta indevida;
- não apresente o vínculo de referência como isolamento técnico.

## Proteção criptográfica

`CofreClinico` usa:

- AES-256-GCM;
- IV aleatório de 12 bytes por cifragem;
- tag de autenticação de 128 bits;
- chave mestra externa ao banco;
- HMAC-SHA-256 derivado para busca exata de CPF.

Dados cifrados:

- CPF;
- telefone;
- e-mail do paciente;
- textos de prontuário;
- observações de constelação;
- HTML clínico;
- bytes de anexos.

O HMAC permite localizar CPF sem armazenar texto claro. CPF exibido é mascarado
conforme o papel.

### Gestão da chave

`HARMONIA_MASTER_KEY` é crítica:

- não deve ficar no Git;
- não deve ser enviada por chat ou e-mail;
- deve ter cópia offline protegida;
- deve entrar no backup de segredos, separado do backup de dados;
- deve ter acesso restrito;
- não pode ser trocada sem rotina de recifragem.

Se a chave for perdida, os dados cifrados permanecem no banco/disco, mas ficam
indecifráveis. Se for exposta, considere todos os dados cifrados comprometidos.

## CSRF e sessão

- CSRF ativo para formulários e APIs autenticadas.
- Webhook do Mercado Pago é a única rota ignorada pelo CSRF.
- Cookie de sessão `HttpOnly`.
- `SameSite=Strict`.
- `Secure` em produção.
- Sessão expira em 20 minutos.
- Logout invalida a sessão e remove cookies.

O webhook sem CSRF é aceitável apenas porque a baixa consulta o pagamento na
API da operadora e só marca a cobrança quando a referência externa devolvida
pela operadora é exatamente o token daquela cobrança. Referência ausente ou de
outra cobrança não dá baixa. O link de checkout só é aceito se for HTTPS de
`mercadopago.com` ou `mercadopago.com.br`.

O cookie CSRF é `HttpOnly` e `SameSite=Strict`.

Uma evolução recomendada é também validar assinatura do webhook quando
suportada pela integração escolhida.

## Cabeçalhos HTTP

A aplicação configura:

- `X-Content-Type-Options`;
- bloqueio de frame;
- HSTS em produção por um ano, incluindo subdomínios e preload;
- `Referrer-Policy: no-referrer`;
- Permissions Policy bloqueando câmera, microfone, geolocalização, payment e
  USB;
- Content Security Policy restritiva;
- upgrade de requisições inseguras em produção.

A CSP permite formulários e frames do Mercado Pago, scripts locais, estilos
locais/inline, fontes locais e imagens locais/data.

## Blindagem de requisições

`BlindagemFilter`:

- bloqueia caminhos e consultas associados a `.env`, `.git`, dumps, chaves,
  JAR, SQL, Actuator e console H2;
- rejeita tentativa de traversal;
- desabilita `TRACE`, `TRACK` e `OPTIONS`.

O Tomcat:

- oculta o banner padrão com nome `Harmonia`;
- desabilita TRACE;
- limita POST.

Páginas de erro não incluem mensagem interna, binding, exceção ou stack trace.

## Cache

Páginas autenticadas e anexos clínicos devem usar cache privado desabilitado.
Recursos estáticos podem ser armazenados por 24 horas e usam versão no URL para
invalidação.

Cloudflare não deve fazer cache de:

- `/entrar`;
- `/painel`;
- `/conta/**`;
- `/admin/**`;
- `/pacientes/**`;
- `/agenda/**`;
- `/prontuario/**`;
- `/financeiro/**`;
- `/api/**`;
- `/pagar/**`.

Cache público deve se limitar a `/css/**`, `/js/**`, `/img/**` e `/fonts/**`.

## Auditoria

São registrados ator, login, ação, entidade, identificador, IP, data e detalhe
sanitizado. O painel mostra os 200 eventos mais recentes.

A auditoria não é append-only:

- está no mesmo banco operacional;
- um administrador do banco pode alterá-la;
- não existe exportação imutável ou retenção externa.

Para maior garantia, envie logs para armazenamento externo com retenção e
controle de acesso.

## Upload de arquivos

Controles aplicados:

- limites globais e por tipo;
- limite de quantidade por paciente;
- detecção de formato pelo conteúdo;
- sanitização do nome;
- identificador aleatório;
- bytes cifrados;
- resposta `no-store` e `nosniff`;
- PDF e imagem seguem inline para a ficha; TXT, DOC e DOCX descem como anexo;
- acesso autenticado e restrito a terapeuta.

O diretório `data/fichas` não deve ser servido diretamente pelo proxy. Apenas a
aplicação pode ler e decifrar os arquivos.

## Infraestrutura recomendada

- VPS exclusiva ou bem isolada.
- PostgreSQL ouvindo apenas em `127.0.0.1`.
- Spring Boot em `127.0.0.1`, sem publicação direta. O IP de auditoria e de
  rate limit usa `CF-Connecting-IP` somente nessa conexão local do túnel.
- Cloudflare Tunnel iniciando conexão de saída.
- SSH por chave, sem senha e sem root remoto após a preparação.
- Firewall aceitando apenas SSH administrativo; portas web fechadas quando o
  túnel é usado.
- atualizações automáticas de segurança;
- serviço executado como usuário sem privilégios;
- `.env` com modo 600;
- backups cifrados e restauração testada.

## Checklist antes de produção

- Trocar todas as credenciais locais.
- Manter `harmonia.seed=false`.
- Criar somente o primeiro administrador necessário.
- Confirmar que `.env` e `data/` não estão no Git.
- Validar HTTPS e cabeçalhos encaminhados.
- Testar sessão, CSRF e logout.
- Testar cobrança aprovada, recusada e webhook duplicado.
- Confirmar que o caixa não consulta API bancária e que a marca do Sicredi é só visual.
- Testar backup e restauração com a mesma chave mestra.
- Revisar acesso clínico por terapeuta conforme a política da instituição.
- Definir quem pode acessar VPS, Cloudflare, PostgreSQL e Mercado Pago.
