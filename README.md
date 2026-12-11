# Karma CRM — Backend

> Projeto de estudo em Java/Spring Boot. API REST para um CRM simples, pensado para praticar autenticação, persistência de dados, autorização por perfil e organização de código.

Painel web que consome esta API: [panel-karma](https://github.com/BrunoOliveirac/panel-karma).

[Português (pt-BR)](#português-pt-br) · [English](#english)

---

## Português (pt-BR)

### Sumário

- [O que é este projeto?](#o-que-é-este-projeto)
- [Tipos de usuário e acessos](#tipos-de-usuário-e-acessos)
- [O que já funciona hoje](#o-que-já-funciona-hoje)
- [Segurança](#segurança)
- [Tecnologias](#tecnologias)
- [Pré-requisitos](#pré-requisitos)
- [Configuração do ambiente](#configuração-do-ambiente)
- [Como rodar](#como-rodar)
- [Documentação da API (Swagger)](#documentação-da-api-swagger)
- [Estrutura resumida](#estrutura-resumida)
- [Observações](#observações)

### O que é este projeto?

O **Karma CRM** é um **projeto de aprendizado** — não é um produto comercial nem um sistema completo. A ideia é experimentar, na prática, como funciona o **backend** (a parte “invisível” que roda no servidor) de um CRM: receber pedidos de um aplicativo ou site, validar quem está logado, aplicar permissões por tipo de usuário e salvar informações no banco de dados.

### Tipos de usuário e acessos

A API reconhece quatro tipos. O cadastro público (`POST /auth/register`) sempre cria uma conta **USER**. Os demais tipos são criados por fluxos internos (admin cria suporte; usuário cria ou vincula membro).

| Tipo | Quem é | O que pode usar |
| ---- | ------ | --------------- |
| **ADMIN** | Administrador da plataforma | Login, logout, **perfil**, gestão de **suportes**, leitura/exportação de **chamados** e emissão de ticket **WebSocket** |
| **USER** | Dono da conta / tenant | Login, logout, cadastro, **perfil**, **notificações**, **chamados**, **chat**, **membros**, **clientes**, **projetos** e **setores** |
| **MEMBER** | Colaborador vinculado a um USER | Login, logout, **perfil**, **notificações**, **chamados**, **chat**, **clientes**, **projetos** e **setores** |
| **SUPPORT** | Equipe de atendimento | Login, logout, **perfil**, **notificações**, **chamados** e **chat** |

#### Matriz de acesso

| Recurso | Admin | Usuário | Membro | Suporte |
| ------- | :---: | :-----: | :----: | :-----: |
| **Login / logout** | Sim | Sim | Sim | Sim |
| **Cadastro** | Público (cria USER) | Público (cria USER) | Público (cria USER) | Público (cria USER) |
| **Perfil** | Sim | Sim | Sim | Sim |
| **Notificações** | — | Sim | Sim | Sim |
| **Chamados (Tickets)** | Leitura | Sim | Sim | Sim |
| **Chat** | — | Sim | Sim | Sim |
| **Suportes** | Sim | — | — | — |
| **Membros** | — | Sim | — | — |
| **Clientes** | — | Sim | Sim | — |
| **Projetos** | — | Sim | Sim | — |
| **Setores** | — | Sim | Sim | — |

Rotas protegidas exigem `Authorization: Bearer <JWT>`. Swagger (`/swagger-ui/**`, `/v3/api-docs/**`), `/auth/**` e `/ws` (autenticado no handshake por ticket de uso único emitido em `POST /ws/ticket`) são públicos no filtro HTTP.

### O que já funciona hoje

#### Autenticação (público)

| Fluxo | O que faz |
| ----- | --------- |
| **Login** (`POST /auth/login`) | Valida e-mail e senha. Devolve um JWT. Conta inativa não entra. Após **5 tentativas** falhas, a conta trava por **5 minutos** (`429`). |
| **Cadastro** (`POST /auth/register`) | Cria usuário do tipo USER e devolve um JWT. |
| **Logout** (`POST /auth/logout`) | Revoga o JWT atual (idempotente). |

O token vale até o **início do dia seguinte** (fuso local). Tokens revogados entram em lista negra; um job diário (00:05) limpa os expirados.

#### Perfil — todos os tipos

| Fluxo | O que faz |
| ----- | --------- |
| **Consultar** (`GET /profile`) | Nome, e-mail, avatar e tipo do usuário logado. |
| **Atualizar** (`PUT /profile`) | Nome, e-mail, avatar (JPEG em base64/data-URL validado) e senha opcional. Se e-mail ou senha mudam, o JWT antigo é revogado e a API devolve um token novo. |

#### Notificações — USER, MEMBER e SUPPORT

| Fluxo | O que faz |
| ----- | --------- |
| **Últimas** (`GET /notifications/latest/{userId}`) | 3 mais recentes + flag de não lidas (sino do painel). |
| **Lista** (`GET /notifications/list/{userId}`) | Paginação (10 por página), busca, filtro todas/não lidas/lidas e contadores. |
| **Tempo real** (`GET /notifications/stream`) | SSE: avisa quando chega notificação nova; keepalive a cada 15s. |
| **Marcar lida** | Uma (`PATCH .../mark-as-read/{id}`) ou todas (`PATCH .../mark-all-as-read/{userId}`). |
| **Excluir** (`DELETE /notifications/{id}`) | Exclusão lógica. |

Eventos gerados hoje (gestão de membros e ciclo de chamados):

| Código | Quando |
| ------ | ------ |
| `linked_by_user` | Um USER vincula um membro à conta |
| `unlinked_by_user` | Um USER desvincula um membro |
| `linked_to_project` | Um membro é associado a um ou mais projetos |
| `ticket_accepted` | Um suporte aceita o chamado do usuário/membro |
| `ticket_resolved` | Um suporte marca o chamado como resolvido |
| `ticket_cancelled` | Um suporte cancela o chamado |
| `ticket_resolved_by_user` | Usuário/membro resolve um chamado em andamento (notifica o suporte) |
| `ticket_cancelled_by_user` | Usuário/membro cancela um chamado em andamento (notifica o suporte) |

#### Chamados (Tickets) — USER, MEMBER e SUPPORT (leitura também para ADMIN)

| Fluxo | O que faz |
| ----- | --------- |
| **Listar** (`GET /tickets/list`) | Paginação (3, 4 ou 5 por página), busca por texto ou código sequencial (`#`), filtro por status (`OPEN`, `IN_PROGRESS`, `RESOLVED`, `CANCELLED`) e intervalo de datas com fuso horário. Usuários/membros veem seus próprios chamados; suporte vê a fila aberta compartilhada e os seus atendimentos. |
| **Contadores** (`GET /tickets/counts`) | Totais por status (abertos, em andamento, resolvidos, cancelados e total) para os cards da home. |
| **Exportação** (`GET /tickets/list-all`, `POST /tickets/list-by-ids`) | Lista todos os chamados visíveis ou os selecionados por ID para exportação em planilha. |
| **Tempo real** (`GET /tickets/stream`) | SSE: publica criação e mudanças de status dos chamados. |
| **Criar** (`POST /tickets/create`) | `USER` e `MEMBER` abrem um novo chamado (`OPEN`). |
| **Aceitar** (`POST /tickets/accept`) | `SUPPORT` assume um chamado aberto (`IN_PROGRESS`), cria automaticamente o chat vinculado ao chamado e notifica o solicitante. |
| **Resolver / Cancelar** (`POST /tickets/resolve/{id}`, `POST /tickets/cancel/{id}`) | `USER`, `MEMBER` ou `SUPPORT` finaliza o chamado, encerra o chat vinculado e notifica a outra parte. |

Um job agendado (`ChatInactivityScheduler`) encerra automaticamente chamados em andamento sem atividade no chat (padrão: **5 dias**).

#### Chat em tempo real — USER, MEMBER e SUPPORT

| Fluxo | O que faz |
| ----- | --------- |
| **Conversas** (`GET /chats`, `GET /chats/unread-count`, `GET /chats/by-ticket/{ticketId}`) | Lista conversas por status (`OPEN`/`CLOSED`), tipo (`DIRECT`/`TICKET`) e busca; conta conversas não lidas; consulta o chat vinculado a um chamado. |
| **Chat direto** (`GET /chats/contacts`, `POST /chats/direct`) | Lista contatos vinculados (`USER` ↔ `MEMBER`) e abre ou cria a conversa direta permanente. |
| **Mensagens** (`GET /chats/{chatId}/messages`, `POST /chats/{chatId}/messages`, `PATCH /chats/{chatId}/read`) | Histórico paginado, envio de texto, imagem (png/jpeg/webp/gif), áudio (mp3/ogg/wav/webm/mp4/aac) ou imagem com legenda, resposta a mensagens (`replyToMessageId`) e marcação como lida. |
| **WebSocket** (`POST /ws/ticket` + `/ws`) | Autenticação por ticket temporário de uso único (TTL 30s) para eventos em tempo real: envio (`chat.message.send`, `chat.message.created`), leitura (`chat.read`, `chat.read.updated`), criação (`chat.created`) e encerramento (`chat.closed`). |

#### Admin — suportes

| Fluxo | O que faz |
| ----- | --------- |
| **Suportes** | Listar, criar/editar, checar e-mail, ativar/desativar, trocar senha e excluir (exclusão lógica + anonimização do e-mail). |

#### Usuário — membros

| Fluxo | O que faz |
| ----- | --------- |
| **Membros** | Listar membros vinculados (paginado com busca, todos ou por IDs para exportação), criar membro, vincular um existente por e-mail, sincronizar projetos do membro, desvincular, trocar senha e excluir. |

O e-mail do membro pode estar **disponível**, **pronto para vincular**, **já vinculado** ou **em uso** por outro tipo de conta.

#### Usuário e membro — CRM

| Fluxo | O que faz |
| ----- | --------- |
| **Clientes** | Listar (todos ou por IDs para exportação), consultar, checar e-mail, criar/editar (nome, e-mail, telefone, observações, orçamento, setor, favorito, avatar e capa em JPEG base64), favoritar e excluir. |
| **Projetos** | Listar (todos, só ativos ou por IDs para exportação), consultar, criar/editar (exige cliente), ativar/desativar e excluir. |
| **Setores** | Listar (todos, só ativos ou por IDs para exportação), consultar, criar/editar (incluindo o flag `active`) e excluir. |

Essas rotas exigem token. A exclusão é lógica (`deleted_at`).

### Segurança

- API **stateless** (sem sessão no servidor); CSRF desligado; JWT no header.
- **Rate limiting** (`RateLimitFilter`): limites configuráveis para login (10/min), cadastro (5/h), requisições autenticadas (120/min) e anônimas (300/min), com suporte a proxies confiáveis (`X-Forwarded-For`), retornando `429`.
- **WebSocket** (`/ws`) autenticado no handshake com ticket temporário de uso único (`POST /ws/ticket`, TTL 30s).
- CORS configurável via `app.websocket.allowed-origins` (padrão `http://localhost:3000`).
- Strings de query/formulário passam por sanitização HTML (Jsoup).
- E-mails validados com anotação própria (`@ValidEmail`); imagens de avatar/capa validadas em JPEG base64 (`Base64JpegValidator`) e mídia do chat normalizada (`NormalizerChatMedia`).
- `/error` é público para erros MVC não virarem `403`.

### Tecnologias

- **Java 21** — linguagem principal
- **Spring Boot** — framework que facilita criar APIs web
- **PostgreSQL** — banco de dados relacional
- **Flyway** — aplica scripts de criação/atualização das tabelas automaticamente
- **JWT** — tokens para manter o usuário autenticado sem sessão no servidor
- **WebSocket e SSE** — comunicação em tempo real para chat, chamados e notificações
- **Swagger (OpenAPI)** — documentação interativa dos endpoints
- **Docker** — `Dockerfile` disponível para execução em container

### Pré-requisitos

Para rodar localmente, você precisa ter instalado:

1. **JDK 21** — [Adoptium](https://adoptium.net/) ou outra distribuição compatível
2. **PostgreSQL** — [postgresql.org/download](https://www.postgresql.org/download/)
3. **Git** — para clonar o repositório

Não é obrigatório instalar Gradle manualmente: o projeto inclui o **Gradle Wrapper** (`gradlew` / `gradlew.bat`).

### Configuração do ambiente

O arquivo `src/main/resources/application.properties` define o perfil padrão como **development**:

```properties
spring.profiles.default=development
```

As configurações sensíveis (senha do banco, segredo do JWT etc.) ficam em arquivos separados por ambiente, por exemplo:

`src/main/resources/application-development.properties`

Esses arquivos **não vão para o Git** (estão no `.gitignore`), para não expor credenciais em um repositório público.

**Como configurar:**

1. Copie o arquivo de exemplo:

   ```bash
   cp src/main/resources/application-development.properties.example src/main/resources/application-development.properties
   ```

   No Windows (PowerShell):

   ```powershell
   Copy-Item src/main/resources/application-development.properties.example src/main/resources/application-development.properties
   ```

2. Edite `application-development.properties` com **seus** dados:

   | Propriedade | Significado |
   | ----------- | ----------- |
   | `jwt.secret` | Chave secreta usada para assinar os tokens. Em produção, use um valor longo e aleatório. |
   | `spring.datasource.url` | Endereço do PostgreSQL. O padrão do exemplo aponta para `localhost:5432` e banco `karma_homol`. |
   | `spring.datasource.username` | Usuário do PostgreSQL (ex.: `postgres`). |
   | `spring.datasource.password` | Senha do PostgreSQL. |
   | `karma.rate-limit.*` | Limites de taxa (login, cadastro, autenticado, anônimo) e lista de `trusted-proxies`. |

3. Crie o banco de dados no PostgreSQL (se ainda não existir):

   ```sql
   CREATE DATABASE karma_homol;
   ```

Ao subir a aplicação, o **Flyway** executa as migrações em `src/main/resources/db/migration/` e cria/atualiza as tabelas.

### Como rodar

Na raiz do projeto:

**Linux / macOS:**

```bash
./gradlew bootRun
```

**Windows:**

```powershell
.\gradlew.bat bootRun
```

Se tudo estiver certo, a API sobe em **http://localhost:8080**.

Para usar outro perfil (ex.: `staging`), defina a variável de ambiente `SPRING_PROFILES_ACTIVE` antes de rodar.

### Documentação da API (Swagger)

Com a aplicação rodando, abra no navegador:

**http://localhost:8080/swagger-ui/index.html**

Lá você vê todos os endpoints, pode testar o login e usar o botão **Authorize** para colar o token JWT nas rotas protegidas.

### Estrutura resumida

```
src/main/java/com/crm/karma/
├── controllers/   → rotas HTTP (Auth, Profile, Notifications, Tickets, Chat, WsTicket, …)
├── services/      → regras de negócio, SSE hubs, rate limit e agendadores
├── repositories/  → acesso ao banco
├── models/        → entidades (User, Client, Ticket, Chat, ChatMessage, Notification, …)
├── enums/         → tipos e status (UserType, TicketStatus, ChatType, ChatStatus, …)
├── requests/      → DTOs de entrada
├── responses/     → DTOs de saída
├── filters/       → filtro JWT e rate limit
├── handlers/      → handler e interceptor de handshake WebSocket
├── ws/            → dispatcher, registro de sessões e handlers de eventos WS
├── validations/   → validação de e-mail e imagens JPEG base64
├── utils/         → sanitização HTML e normalização de mídia
└── configs/       → segurança, CORS, WebSocket, rate limit, OpenAPI e sanitização
```

### Observações

- Projeto **em evolução** — escopo pequeno de propósito, para estudo.
- CORS está liberado para `http://localhost:3000`, o endereço padrão do painel local.
- Dúvidas ou sugestões: abra uma **Issue** no GitHub.

---

## English

### Contents

- [What is this project?](#what-is-this-project)
- [User types and access](#user-types-and-access)
- [What works today](#what-works-today)
- [Security](#security)
- [Tech stack](#tech-stack)
- [Prerequisites](#prerequisites)
- [Environment configuration](#environment-configuration)
- [How to run](#how-to-run)
- [API documentation (Swagger)](#api-documentation-swagger)
- [Project layout (brief)](#project-layout-brief)
- [Notes](#notes)

### What is this project?

**Karma CRM** is a **learning project** — not a commercial product or a full-featured system. It explores how the **backend** of a simple CRM works: receiving requests from an app or website, verifying who is logged in, applying role-based authorization, and storing data in a database.

### User types and access

The API recognizes four types. Public registration (`POST /auth/register`) always creates a **USER** account. Other types come from internal flows (admin creates support; a user creates or links a member).

| Type | Who they are | What they can use |
| ---- | ------------ | ----------------- |
| **ADMIN** | Platform administrator | Login, logout, **profile**, **support staff** management, **tickets** (read/export), and **WebSocket** ticket issuance |
| **USER** | Account / tenant owner | Login, logout, register, **profile**, **notifications**, **tickets**, **chat**, **members**, **clients**, **projects**, and **sectors** |
| **MEMBER** | Collaborator linked to a USER | Login, logout, **profile**, **notifications**, **tickets**, **chat**, **clients**, **projects**, and **sectors** |
| **SUPPORT** | Support staff | Login, logout, **profile**, **notifications**, **tickets**, and **chat** |

#### Access matrix

| Feature | Admin | User | Member | Support |
| ------- | :---: | :--: | :----: | :-----: |
| **Login / logout** | Yes | Yes | Yes | Yes |
| **Register** | Public (creates USER) | Public (creates USER) | Public (creates USER) | Public (creates USER) |
| **Profile** | Yes | Yes | Yes | Yes |
| **Notifications** | — | Yes | Yes | Yes |
| **Tickets** | Read | Yes | Yes | Yes |
| **Chat** | — | Yes | Yes | Yes |
| **Support staff** | Yes | — | — | — |
| **Members** | — | Yes | — | — |
| **Clients** | — | Yes | Yes | — |
| **Projects** | — | Yes | Yes | — |
| **Sectors** | — | Yes | Yes | — |

Protected routes require `Authorization: Bearer <JWT>`. Swagger (`/swagger-ui/**`, `/v3/api-docs/**`), `/auth/**`, and `/ws` (authenticated at handshake via a single-use ticket issued by `POST /ws/ticket`) are public at the HTTP filter level.

### What works today

#### Authentication (public)

| Flow | Description |
| ---- | ----------- |
| **Login** (`POST /auth/login`) | Validates email and password. Returns a JWT. Inactive accounts cannot sign in. After **5 failed attempts**, the account locks for **5 minutes** (`429`). |
| **Register** (`POST /auth/register`) | Creates a USER account and returns a JWT. |
| **Logout** (`POST /auth/logout`) | Revokes the current JWT (idempotent). |

The token lasts until the **start of the next calendar day** (local timezone). Revoked tokens are blacklisted; a daily job (00:05) purges expired ones.

#### Profile — all types

| Flow | Description |
| ---- | ----------- |
| **Get** (`GET /profile`) | Name, email, avatar, and type of the logged-in user. |
| **Update** (`PUT /profile`) | Name, email, avatar (validated base64/data-URL JPEG), and optional password. If email or password changes, the old JWT is revoked and the API returns a new token. |

#### Notifications — USER, MEMBER, and SUPPORT

| Flow | Description |
| ---- | ----------- |
| **Latest** (`GET /notifications/latest/{userId}`) | Last 3 items plus an unread flag (panel bell). |
| **List** (`GET /notifications/list/{userId}`) | Pagination (10 per page), search, all/unread/read filter, and tab counts. |
| **Realtime** (`GET /notifications/stream`) | SSE: signals a new notification; keepalive every 15s. |
| **Mark as read** | One (`PATCH .../mark-as-read/{id}`) or all (`PATCH .../mark-all-as-read/{userId}`). |
| **Delete** (`DELETE /notifications/{id}`) | Soft delete. |

Events generated today (member management and ticket lifecycle):

| Code | When |
| ---- | ---- |
| `linked_by_user` | A USER links a member to the account |
| `unlinked_by_user` | A USER unlinks a member |
| `linked_to_project` | A member is assigned to one or more projects |
| `ticket_accepted` | Support accepts a user/member ticket |
| `ticket_resolved` | Support marks a ticket as resolved |
| `ticket_cancelled` | Support cancels a ticket |
| `ticket_resolved_by_user` | User/member resolves an in-progress ticket (notifies assigned support) |
| `ticket_cancelled_by_user` | User/member cancels an in-progress ticket (notifies assigned support) |

#### Tickets — USER, MEMBER, and SUPPORT (read also allowed for ADMIN)

| Flow | Description |
| ---- | ----------- |
| **List** (`GET /tickets/list`) | Pagination (3, 4, or 5 per page), text or sequential code (`#`) search, status filter (`OPEN`, `IN_PROGRESS`, `RESOLVED`, `CANCELLED`), and date range with time zone. Users/members see their own tickets; support sees the shared open queue and their own assigned tickets. |
| **Counts** (`GET /tickets/counts`) | Totals by status (open, in progress, resolved, cancelled, and all) for the home cards. |
| **Export** (`GET /tickets/list-all`, `POST /tickets/list-by-ids`) | Returns all visible tickets or those selected by ID for spreadsheet export. |
| **Realtime** (`GET /tickets/stream`) | SSE: pushes ticket creation and status transition events. |
| **Create** (`POST /tickets/create`) | `USER` and `MEMBER` open a new ticket (`OPEN`). |
| **Accept** (`POST /tickets/accept`) | `SUPPORT` takes an open ticket (`IN_PROGRESS`), automatically creates the linked support chat, and notifies the requester. |
| **Resolve / Cancel** (`POST /tickets/resolve/{id}`, `POST /tickets/cancel/{id}`) | `USER`, `MEMBER`, or `SUPPORT` finalizes the ticket, closes the linked chat, and notifies the counterparty. |

A scheduled job (`ChatInactivityScheduler`) also auto-closes in-progress ticket chats after a period of inactivity (default: **5 days**).

#### Realtime chat — USER, MEMBER, and SUPPORT

| Flow | Description |
| ---- | ----------- |
| **Conversations** (`GET /chats`, `GET /chats/unread-count`, `GET /chats/by-ticket/{ticketId}`) | Lists conversations by status (`OPEN`/`CLOSED`), type (`DIRECT`/`TICKET`), and search query; counts unread conversations; fetches the chat linked to a ticket. |
| **Direct chat** (`GET /chats/contacts`, `POST /chats/direct`) | Lists linked contacts (`USER` ↔ `MEMBER`) and opens or creates the permanent direct conversation. |
| **Messages** (`GET /chats/{chatId}/messages`, `POST /chats/{chatId}/messages`, `PATCH /chats/{chatId}/read`) | Paginated history, sending text, image (png/jpeg/webp/gif), audio (mp3/ogg/wav/webm/mp4/aac), or image + caption, replying to messages (`replyToMessageId`), and marking as read. |
| **WebSocket** (`POST /ws/ticket` + `/ws`) | Single-use short-lived ticket authentication (30s TTL) for real-time events: send (`chat.message.send`, `chat.message.created`), read (`chat.read`, `chat.read.updated`), creation (`chat.created`), and close (`chat.closed`). |

#### Admin — support staff

| Flow | Description |
| ---- | ----------- |
| **Support staff** | List, create/update, check email, activate/deactivate, change password, and delete (soft delete + email anonymization). |

#### User — members

| Flow | Description |
| ---- | ----------- |
| **Members** | List linked members (paginated with search, all, or by IDs for export), create a member, link an existing one by email, sync the member's projects, unlink, change password, and delete. |

A member email can be **available**, **ready to link**, **already linked**, or **in use** by another account type.

#### User and member — CRM

| Flow | Description |
| ---- | ----------- |
| **Clients** | List (all or by IDs for export), get, check email, create/update (name, email, phone, notes, budget, sector, favorite, base64 JPEG avatar and cover), favorite, and delete. |
| **Projects** | List (all, active only, or by IDs for export), get, create/update (requires a client), toggle active, and delete. |
| **Sectors** | List (all, active only, or by IDs for export), get, create/update (including the `active` flag), and delete. |

These routes require a token. Deletes are soft (`deleted_at`).

### Security

- **Stateless** API (no server session); CSRF off; JWT in the header.
- **Rate limiting** (`RateLimitFilter`): configurable limits for login (10/min), registration (5/hour), authenticated requests (120/min), and anonymous requests (300/min), with `trusted-proxies` support via `X-Forwarded-For` (returns `429`).
- **WebSocket** (`/ws`) authenticated at handshake using a single-use short-lived ticket (`POST /ws/ticket`, 30s TTL).
- CORS configurable via `app.websocket.allowed-origins` (defaults to `http://localhost:3000`).
- Query/form strings are HTML-sanitized (Jsoup).
- Emails are validated with a custom annotation (`@ValidEmail`); avatar/cover images are validated as base64 JPEG (`Base64JpegValidator`) and chat media is normalized (`NormalizerChatMedia`).
- `/error` is public so MVC errors do not become `403`.

### Tech stack

- **Java 21**
- **Spring Boot**
- **PostgreSQL**
- **Flyway** — database migrations
- **JWT** — stateless authentication
- **WebSocket & SSE** — real-time communication for chat, tickets, and notifications
- **Swagger (OpenAPI)** — interactive API docs
- **Docker** — `Dockerfile` included for containerized runs

### Prerequisites

1. **JDK 21**
2. **PostgreSQL**
3. **Git**

Gradle is bundled via the **Gradle Wrapper** — no separate Gradle install required.

### Environment configuration

`src/main/resources/application.properties` sets the default profile to **development**:

```properties
spring.profiles.default=development
```

Sensitive settings (database password, JWT secret, etc.) live in environment-specific files such as:

`src/main/resources/application-development.properties`

Those files are **not committed** (listed in `.gitignore`) so credentials stay out of a public repo.

**Setup steps:**

1. Copy the example file:

   ```bash
   cp src/main/resources/application-development.properties.example src/main/resources/application-development.properties
   ```

   On Windows (PowerShell):

   ```powershell
   Copy-Item src/main/resources/application-development.properties.example src/main/resources/application-development.properties
   ```

2. Edit `application-development.properties` with **your** values:

   | Property | Meaning |
   | -------- | ------- |
   | `jwt.secret` | Secret key for signing tokens. Use a long random value in production. |
   | `spring.datasource.url` | PostgreSQL JDBC URL (example uses `localhost:5432`, database `karma_homol`). |
   | `spring.datasource.username` | PostgreSQL user (e.g. `postgres`). |
   | `spring.datasource.password` | PostgreSQL password. |
   | `karma.rate-limit.*` | Rate-limit thresholds (login, register, authenticated, anonymous) and `trusted-proxies` list. |

3. Create the database if needed:

   ```sql
   CREATE DATABASE karma_homol;
   ```

On startup, **Flyway** runs migrations from `src/main/resources/db/migration/`.

### How to run

From the project root:

**Linux / macOS:**

```bash
./gradlew bootRun
```

**Windows:**

```powershell
.\gradlew.bat bootRun
```

The API listens on **http://localhost:8080**.

To use another profile (e.g. `staging`), set the `SPRING_PROFILES_ACTIVE` environment variable before running.

### API documentation (Swagger)

With the app running, open:

**http://localhost:8080/swagger-ui/index.html**

You can try endpoints there and use **Authorize** to paste the JWT for protected routes.

### Project layout (brief)

```
src/main/java/com/crm/karma/
├── controllers/   → HTTP routes (Auth, Profile, Notifications, Tickets, Chat, WsTicket, …)
├── services/      → business logic, SSE hubs, rate limit, and schedulers
├── repositories/  → database access
├── models/        → entities (User, Client, Ticket, Chat, ChatMessage, Notification, …)
├── enums/         → types and statuses (UserType, TicketStatus, ChatType, ChatStatus, …)
├── requests/      → inbound DTOs
├── responses/     → outbound DTOs
├── filters/       → JWT and rate-limit filters
├── handlers/      → WebSocket handler and handshake interceptor
├── ws/            → WS dispatcher, session registry, and event handlers
├── validations/   → email and base64 JPEG validation
├── utils/         → HTML sanitization and media normalization
└── configs/       → security, CORS, WebSocket, rate limit, OpenAPI, and sanitization
```

### Notes

- **Work in progress** — intentionally small scope for learning.
- CORS allows `http://localhost:3000`, the default local panel URL.
- Questions or feedback: open a **GitHub Issue**.
