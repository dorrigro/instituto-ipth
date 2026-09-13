# Desenvolvimento

## Requisitos

- Windows, Linux ou macOS.
- JDK 21 ou superior.
- Maven 3.9 ou superior.
- Python 3.10+ e Pillow somente para regenerar logos.
- Git.

O projeto inclui uma instalação local do Maven em `.tools` em alguns ambientes,
mas essa pasta não é versionada.

## Clonar

```bash
git clone https://github.com/dorrigro/instituto-ipth.git
cd instituto-ipth
```

O repositório é privado; a conta precisa de acesso.

## Executar

Windows:

```bat
.tools\apache-maven-3.9.11\bin\mvn.cmd -f pom.xml -DskipTests spring-boot:run "-Dspring-boot.run.profiles=local"
```

Maven no `PATH`:

```bash
mvn -f pom.xml -DskipTests spring-boot:run \
  -Dspring-boot.run.profiles=local
```

Endereço:

```text
http://127.0.0.1:8080/entrar
```

Pare com `Ctrl+C`. Antes de iniciar novamente, confirme que não existe outra
instância. Duas aplicações concorrentes tentam abrir o mesmo H2 e produzem erro
de banco em uso.

## Build

```bash
mvn -f pom.xml clean package
```

O artefato é:

```text
target/IPTH.jar
```

No Windows deste workspace:

```bat
.tools\apache-maven-3.9.11\bin\mvn.cmd -f pom.xml -DskipTests package
```

## Testes

O repositório ainda não possui suíte automatizada em `src/test`. O comando
`package` valida compilação e empacotamento, mas não cobre comportamento.

Prioridades sugeridas:

- autorização por papel e por terapeuta;
- criptografia/decifragem e HMAC de CPF;
- regras de conflito da agenda;
- sincronização entre sessão paga e lançamento;
- idempotência de webhook;
- validação de anexos;
- migrações em PostgreSQL real;
- smoke test de login e fluxos principais.

Até existir cobertura, faça teste manual proporcional a cada alteração.

## Pacotes

### `config`

- `DotEnv`: leitura local de variáveis;
- `SementeLocal`: usuários e dados demonstrativos.

### `domain`

Entidades JPA e enums persistidos. Alterar nome de enum pode exigir migração do
banco, como ocorreu com `ADMINISTRADOR`.

### `repo`

Repositórios Spring Data. Consultas que carregam relações devem evitar
`LazyInitializationException`, pois `open-in-view` está desativado.

### `service`

Regras de negócio e fronteiras transacionais. Autorização sensível deve ser
validada aqui, mesmo quando a rota já está protegida.

### `web`

Controllers MVC e filtros. Use POST para mutações, CSRF e padrão
Post/Redirect/Get.

### `security`

Configuração Spring Security, sessão, rate limit, filtros, usuário atual e
cofre clínico.

### `pagamento`

Configuração e cliente Mercado Pago. Nunca registre access token.

### `openfinance`

Código preservado de integração. O recurso está desligado; mudanças não devem
reativá-lo implicitamente.

## Recursos

- Templates: `src/main/resources/templates`.
- CSS: `src/main/resources/static/css/app.css`.
- JavaScript: `src/main/resources/static/js/app.js`.
- Imagens: `src/main/resources/static/img`.
- Fontes: `src/main/resources/static/fonts`.
- Banco: `src/main/resources/db/migration`.

Ao alterar CSS/JS com cache longo, incremente a versão usada nos templates,
como `app.css(v=32)`.

## Migrações

Para mudar o schema:

1. não edite migração já aplicada;
2. crie o próximo arquivo `VNN__descricao.sql`;
3. escreva SQL compatível com PostgreSQL e H2 quando o perfil local precisar;
4. suba uma cópia de banco antigo;
5. confirme o histórico Flyway;
6. rode `package`;
7. teste a operação que usa a nova coluna/tabela.

Mudanças de enum persistido precisam atualizar constraints.

## Convenções de segurança

- Não adicionar CDN de script sem revisar a CSP.
- Não usar handler inline como `onclick` ou `onchange`; `script-src 'self'`
  bloqueia JavaScript inline.
- Não devolver exceção ou corpo de API externa ao usuário.
- Não registrar conteúdo clínico.
- Não descriptografar dados fora do service autorizado.
- Não servir `data/fichas` como diretório estático.
- Não ignorar CSRF em nova rota sem justificar.
- Não confiar em papel somente na interface.
- Não montar redirect com URL externa fornecida pelo usuário.

## Utilitário de logos

`tools/processar-logos.py`:

- lê `src/main/resources/static/img/logo-ipth.png`;
- normaliza o canal alfa;
- atualiza o logo azul;
- gera `logo-ipth-white.png`;
- gera `logo-ipth-beige.png`;
- localiza o projeto de forma relativa, sem depender de `D:\Sistema`.

Instalação:

```bash
python -m pip install Pillow
```

Execução na raiz:

```bash
python tools/processar-logos.py
```

O script sobrescreve os três PNGs. Antes de executar:

1. mantenha uma cópia do logo fonte;
2. confirme o diff binário;
3. abra as telas nos três temas;
4. não execute repetidamente sobre um arquivo já degradado por ferramenta
   externa.

O Pillow é dependência do utilitário, não da aplicação Java.

## Fluxo Git

```bash
git status --short
git diff
git add caminhos-relacionados
git diff --cached
git commit -m "Mensagem objetiva"
git push
```

Evite `git add .` quando houver dados locais ou arquivos não relacionados.
Embora `.env` e `data/` estejam ignorados, confirme o staged antes do commit.

## Diagnóstico local

### Porta 8080 ocupada

PowerShell:

```powershell
Get-NetTCPConnection -LocalPort 8080 -State Listen
```

Pare a instância anterior pelo terminal em que foi iniciada. Não mate processos
aleatórios que também possam usar Java.

### H2 em uso

Sintoma: mensagem informando que `data/harmonia.mv.db` está em uso.

Correção: encerre todas as instâncias do IPTH e inicie apenas uma.

### Maven informa “Nothing to compile” com classes inválidas

Remova somente classes geradas e compile novamente:

```powershell
Remove-Item -Recurse -Force target\classes\br
```

Depois:

```bat
.tools\apache-maven-3.9.11\bin\mvn.cmd -f pom.xml -DskipTests package
```

Não use `git reset --hard` para resolver artefatos de build.

### Recurso estático antigo

- incremente a versão no template;
- confirme que o recurso foi copiado para `target/classes`;
- recarregue com `Ctrl+F5`;
- reinicie a aplicação se necessário.

## Revisão antes de entregar

- build concluído;
- nenhum segredo em diff;
- migração nova quando necessária;
- regras de acesso testadas;
- CSS responsivo;
- fluxo principal testado no navegador;
- logs sem conteúdo clínico;
- README e documentação atualizados;
- arquivos não relacionados fora do commit.
