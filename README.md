# Hospital Scheduling — Tech Challenge Fase 3

[![CI](https://github.com/mikaelapg/hospital-scheduling/actions/workflows/ci.yml/badge.svg)](https://github.com/mikaelapg/hospital-scheduling/actions/workflows/ci.yml)

Sistema de agendamento de consultas de um hospital, com histórico do paciente e lembretes automáticos por e-mail.
Projeto da Fase 3 do Tech Challenge da Pós Tech em Arquitetura e Desenvolvimento Java (FIAP).

São dois serviços Spring Boot que conversam pelo RabbitMQ:

- **`scheduling-service`**: cadastro de pacientes e médicos, agendamento de consultas e histórico, numa API **GraphQL** protegida por **Spring Security** (autenticação básica) com três perfis: médico, enfermeiro e paciente.
- **`notification-service`**: recebe os eventos de consulta, avisa o paciente por e-mail quando a consulta é agendada, remarcada ou cancelada, e manda um **lembrete 24 horas antes**.

Java 21 · Spring Boot 3.3 · Spring for GraphQL · Spring Security · Spring AMQP (RabbitMQ) · PostgreSQL 16 · Flyway · Docker Compose · JUnit 5, Mockito e Testcontainers.

---

## Sumário

1. [O que o enunciado pede e onde está](#o-que-o-enunciado-pede-e-onde-está)
2. [Como rodar](#como-rodar)
3. [Contas de exemplo](#contas-de-exemplo)
4. [Quem pode fazer o quê](#quem-pode-fazer-o-quê)
5. [Arquitetura](#arquitetura)
6. [API GraphQL](#api-graphql)
7. [Coleção do Postman](#coleção-do-postman)
8. [Mensageria](#mensageria)
9. [Notificações ao paciente](#notificações-ao-paciente)
10. [Decisões e por quê](#decisões-e-por-quê)
11. [Testes e CI](#testes-e-ci)
12. [Estrutura do repositório](#estrutura-do-repositório)

---

## O que o enunciado pede e onde está

| Requisito | Onde está atendido |
|---|---|
| Spring Security com autenticação básica | `SecurityConfig` (HTTP Basic, sem sessão); contas no banco com senha em BCrypt (`users`, migration V2) |
| Médicos visualizam e editam o histórico de consultas | Queries `patientAppointments` e `appointment`; mutations `completeAppointment` e `updateClinicalNotes`, só para médicos |
| Enfermeiros registram consultas e acessam o histórico | Mutations `scheduleAppointment`, `rescheduleAppointment` e `cancelAppointment`; queries de histórico |
| Pacientes visualizam apenas as próprias consultas | `ListPatientAppointmentsUseCase` e `GetAppointmentUseCase`: o paciente é identificado pela conta autenticada, e pedir o de outro dá `FORBIDDEN` |
| GraphQL com histórico flexível (todas as consultas, só as futuras) | `patientAppointments(patientId, filter: ALL \| UPCOMING \| PAST)` em `schema.graphqls` |
| Médicos e enfermeiros registram e modificam consultas | Mutations de agenda, com `@PreAuthorize` e a mesma regra repetida nos casos de uso |
| Serviço de agendamento e serviço de notificações separados | Módulos `scheduling-service` e `notification-service`, cada um com o próprio banco |
| Serviço de histórico (opcional) | O histórico fica no serviço de agendamento, pela API GraphQL |
| Comunicação assíncrona com RabbitMQ ou Kafka | RabbitMQ: o agendamento publica no exchange `hospital.appointments` (padrão outbox) e as notificações consomem pela fila `notification.appointments` |
| Notificações enviam lembretes ao paciente | E-mail de confirmação, remarcação e cancelamento na hora, e lembrete 24 h antes da consulta (Mailpit no Docker Compose) |
| Documentação | Este README |
| Collection do Postman | [`postman/`](postman/): 36 requests por perfil, com testes, rodando no CI com o Newman ([como usar](#coleção-do-postman)) |
| Repositório aberto | https://github.com/mikaelapg/hospital-scheduling |

---

## Como rodar

### Com Docker (o jeito mais simples)

Precisa só do Docker com o Compose v2.

```bash
git clone https://github.com/mikaelapg/hospital-scheduling.git
cd hospital-scheduling
docker compose up --build
```

O primeiro build baixa as dependências do Maven e leva alguns minutos. Os serviços só sobem depois que os bancos e o RabbitMQ estão prontos. Quando tudo estiver de pé:

| O quê | Endereço | Acesso |
|---|---|---|
| GraphiQL (testar a API no navegador) | http://localhost:8080/graphiql | uma das [contas de exemplo](#contas-de-exemplo) |
| Endpoint GraphQL | http://localhost:8080/graphql | autenticação básica |
| Quem está logado | http://localhost:8080/api/me | autenticação básica |
| E-mails enviados aos pacientes (Mailpit) | http://localhost:8025 | sem login |
| Painel do RabbitMQ | http://localhost:15672 | `hospital` / `hospital` |
| Saúde dos serviços | http://localhost:8080/actuator/health e http://localhost:8081/actuator/health | sem login |

Para parar: `docker compose down`. Para apagar também os bancos e começar do zero: `docker compose down -v`.

Os valores padrão (senhas dos bancos e do RabbitMQ) estão no `docker-compose.yml`. Para trocar, copie o `.env.example` para `.env` e edite.

### Localmente, para desenvolver

Suba só a infraestrutura pelo Docker e rode os serviços pelo Maven wrapper (precisa de JDK 21):

```bash
docker compose up -d scheduling-db notification-db rabbitmq mailpit

./mvnw -pl scheduling-service spring-boot:run      # porta 8080
./mvnw -pl notification-service spring-boot:run    # porta 8081, em outro terminal
```

Os `application.yml` já apontam para `localhost` nas portas do Compose (PostgreSQL do agendamento na 5432, das notificações na 5433, RabbitMQ na 5672, SMTP do Mailpit na 1025).

### Testes

```bash
./mvnw verify
```

Os testes de integração sobem PostgreSQL, RabbitMQ e Mailpit de verdade com **Testcontainers**, então é preciso ter o Docker rodando. Mais detalhes em [Testes e CI](#testes-e-ci).

---

## Contas de exemplo

O banco do agendamento já sobe com dados de exemplo (migration repetível `db/seed/R__dados_de_exemplo.sql`). **Todas as contas usam a senha `senha123`.**

| Login | Perfil | Quem é | Header `Authorization` |
|---|---|---|---|
| `helena.becker` | Médico | Dra. Helena Becker, Cardiologia, CRM 123456/RS | `Basic aGVsZW5hLmJlY2tlcjpzZW5oYTEyMw==` |
| `rafael.schmitt` | Médico | Dr. Rafael Schmitt, Clínica geral, CRM 234567/RS | `Basic cmFmYWVsLnNjaG1pdHQ6c2VuaGExMjM=` |
| `carla.muller` | Enfermeiro | Enfermeira da equipe (a conta de enfermeiro não se liga a um cadastro) | `Basic Y2FybGEubXVsbGVyOnNlbmhhMTIz` |
| `mariana.klein` | Paciente | Mariana Klein, (51) 99876-1234 | `Basic bWFyaWFuYS5rbGVpbjpzZW5oYTEyMw==` |
| `lucas.hoffmann` | Paciente | Lucas Hoffmann, (51) 99654-3210 | `Basic bHVjYXMuaG9mZm1hbm46c2VuaGExMjM=` |

Também há 5 consultas de exemplo, com datas relativas ao momento em que o banco foi criado:

- **Mariana:** uma realizada há 30 dias (com anotações da Dra. Helena), uma cancelada, e duas agendadas para daqui a 5 e 20 dias.
- **Lucas:** uma agendada para daqui a 3 dias.

> Para trocar de usuário no GraphiQL, abra numa janela anônima ou mande o header `Authorization` da tabela pelo painel *Headers* do GraphiQL. O navegador guarda o primeiro login que você digitar.

Em produção, os dados de exemplo se desligam tirando `classpath:db/seed` de `spring.flyway.locations`.

---

## Quem pode fazer o quê

| Operação | Médico | Enfermeiro | Paciente |
|---|:---:|:---:|:---:|
| Ver o histórico de **qualquer** paciente (`patientAppointments(patientId: …)`) | ✅ | ✅ | ❌ |
| Ver o **próprio** histórico (`patientAppointments` sem `patientId`) | — | — | ✅ |
| Ver uma consulta pelo id (`appointment`) | ✅ | ✅ | só as dele |
| Agendar, remarcar e cancelar consultas | ✅ | ✅ | ❌ |
| Concluir a consulta, com as anotações do atendimento | ✅ | ❌ | ❌ |
| Editar as anotações de uma consulta realizada (editar o histórico) | ✅ | ❌ | ❌ |
| Cadastrar pacientes e médicos (já com login e senha) | ✅ | ✅ | ❌ |
| Listar pacientes (`patients`) | ✅ | ✅ | ❌ |
| Listar médicos (`doctors`) | ✅ | ✅ | ✅ |

Sem login, ou com login ou senha errados, a resposta é **HTTP 401**. Logado mas sem permissão, o GraphQL devolve um erro com a classificação **`FORBIDDEN`**.

**Como interpretamos o enunciado.** O item 1 diz que só médicos *editam o histórico*, e o item 2 diz que médicos e enfermeiros *modificam consultas*. Separamos as duas coisas:

- **Dados de agenda** (paciente, médico, data, motivo): médicos e enfermeiros criam, remarcam e cancelam.
- **Dados clínicos** (as anotações do atendimento, que formam o histórico): só médicos registram e editam.

Qualquer médico pode concluir uma consulta ou editar as anotações, não só o médico dela, porque num hospital outro médico pode assumir um atendimento (plantão, substituição).

---

## Arquitetura

```mermaid
flowchart LR
    client["Cliente<br/>(GraphiQL, Postman)"]

    subgraph scheduling["scheduling-service :8080"]
        gql["API GraphQL<br/>+ Spring Security"]
        uc["Casos de uso"]
        relay["Publicador<br/>do outbox"]
    end

    sdb[("scheduling_db<br/>consultas, usuários,<br/>outbox_events")]

    subgraph rabbit["RabbitMQ"]
        ex{{"exchange topic<br/>hospital.appointments"}}
        q[["fila<br/>notification.appointments"]]
        dlq[["DLQ<br/>notification.appointments.dlq"]]
    end

    subgraph notification["notification-service :8081"]
        listener["Consumidor<br/>(idempotente)"]
        sched["Agendador<br/>de avisos"]
    end

    ndb[("notification_db<br/>lembretes, avisos,<br/>eventos processados")]
    mail["Mailpit<br/>SMTP :1025 · painel :8025"]

    client -- "HTTP Basic" --> gql --> uc
    uc -- "consulta + evento<br/>na mesma transação" --> sdb
    relay -- "lê pendentes" --> sdb
    relay -- "appointment.*" --> ex
    ex -- "appointment.#" --> q --> listener
    q -. "falhou em todas<br/>as tentativas" .-> dlq
    listener --> ndb
    sched --> ndb
    sched -- "e-mail" --> mail
```

**Cada serviço tem o próprio banco** e nenhum lê as tabelas do outro: a única ligação entre eles é a mensagem no RabbitMQ. O serviço de notificações guarda uma cópia dos dados que precisa (nome e e-mail do paciente, médico, data), então os lembretes continuam saindo mesmo que o agendamento esteja fora do ar.

### Camadas (Clean Architecture)

Os dois serviços seguem a mesma organização, a mesma da Fase 2:

```
com.hospital.<serviço>
├── core                      ← regras do negócio, sem Spring nem JPA
│   ├── domain                ← entidades imutáveis que se validam (Appointment, Patient, Doctor, UserAccount, AppointmentReminder…)
│   ├── application           ← casos de uso (ScheduleAppointmentUseCase, HandleAppointmentEventUseCase…) e as regras de acesso
│   └── gateway               ← portas: interfaces que o core usa (AppointmentGateway, TransactionRunner, NotificationSender…)
└── infrastructure            ← Spring: implementa as portas e expõe o core
    ├── graphql / web         ← controllers GraphQL e REST, tradução de erros
    ├── security              ← Spring Security, usuário autenticado, BCrypt
    ├── persistence           ← entidades JPA, repositórios, gateways
    ├── messaging             ← outbox e RabbitMQ
    ├── mail / scheduling     ← envio de e-mail e agendadores
    └── config                ← monta os casos de uso como beans
```

As dependências só apontam para dentro: o `core` não conhece Spring, JPA, RabbitMQ nem GraphQL. Os casos de uso são classes Java comuns, montadas como beans em `infrastructure/config/UseCaseConfig`, e são testados com Mockito sem subir o Spring. Quando um caso de uso precisa gravar mais de uma coisa junto, usa a porta `TransactionRunner`, implementada com o `TransactionTemplate` do Spring.

---

## API GraphQL

Um único endpoint, `POST http://localhost:8080/graphql`, com autenticação básica. O schema completo, com a descrição de cada campo, está em [`scheduling-service/src/main/resources/graphql/schema.graphqls`](scheduling-service/src/main/resources/graphql/schema.graphqls) e aparece também no painel *Docs* do GraphiQL.

Datas e horas usam o formato ISO-8601 sem fuso, no horário de Brasília: `2026-12-15T14:30`.

### Resumo do schema

| Operação | Tipo | Quem pode |
|---|---|---|
| `patientAppointments(patientId: ID, filter: AppointmentFilter = ALL)` | query | todos (paciente só o próprio) |
| `appointment(id: ID!)` | query | todos (paciente só as dele) |
| `patients` | query | médico, enfermeiro |
| `doctors` | query | todos |
| `scheduleAppointment(input: ScheduleAppointmentInput!)` | mutation | médico, enfermeiro |
| `rescheduleAppointment(id: ID!, input: RescheduleAppointmentInput!)` | mutation | médico, enfermeiro |
| `cancelAppointment(id: ID!)` | mutation | médico, enfermeiro |
| `completeAppointment(id: ID!, clinicalNotes: String!)` | mutation | médico |
| `updateClinicalNotes(id: ID!, clinicalNotes: String!)` | mutation | médico |
| `createPatient(input: CreatePatientInput!)` | mutation | médico, enfermeiro |
| `createDoctor(input: CreateDoctorInput!)` | mutation | médico, enfermeiro |

O filtro do histórico aceita `ALL` (todas), `UPCOMING` (só as agendadas que ainda vão acontecer) e `PAST` (as que já passaram do horário, em qualquer situação).

### Exemplos para colar no GraphiQL

**Paciente vendo as próprias consultas futuras** (logado como `mariana.klein`):

```graphql
query {
  patientAppointments(filter: UPCOMING) {
    id
    scheduledAt
    reason
    status
    doctor { name specialty crm }
  }
}
```

**Médico ou enfermeiro vendo o histórico completo de um paciente**, com as anotações (logado como `helena.becker`):

```graphql
query {
  patients { id name }
}

query Historico($patientId: ID!) {
  patientAppointments(patientId: $patientId, filter: ALL) {
    id
    scheduledAt
    status
    reason
    clinicalNotes
    doctor { name }
  }
}
```

**Enfermeiro agendando uma consulta** (logado como `carla.muller`; os ids vêm das queries `patients` e `doctors`):

```graphql
mutation {
  scheduleAppointment(input: {
    patientId: 1
    doctorId: 1
    scheduledAt: "2026-12-22T10:00"
    reason: "Retorno com exames"
  }) {
    id
    status
    scheduledAt
    patient { name }
    doctor { name }
  }
}
```

**Remarcando** (só os campos informados mudam):

```graphql
mutation {
  rescheduleAppointment(id: 6, input: { scheduledAt: "2026-12-23T15:30" }) {
    id scheduledAt status
  }
}
```

**Médico concluindo a consulta e depois corrigindo as anotações** (logado como `helena.becker`; o horário da consulta já precisa ter chegado):

```graphql
mutation {
  completeAppointment(id: 6, clinicalNotes: "Exames normais. Manter a medicação.") {
    id status clinicalNotes
  }
}

mutation {
  updateClinicalNotes(id: 6, clinicalNotes: "Exames normais. Manter a medicação e retornar em 6 meses.") {
    id clinicalNotes
  }
}
```

**Cadastrando um paciente, já com login e senha** (médico ou enfermeiro):

```graphql
mutation {
  createPatient(input: {
    name: "Bruna Lenz"
    email: "bruna.lenz@email.com"
    phone: "(51) 99333-4455"
    username: "bruna.lenz"
    password: "senhaForte1"
  }) {
    id name email
  }
}
```

Com `curl`:

```bash
curl -u mariana.klein:senha123 -H 'Content-Type: application/json' \
  -d '{"query":"{ patientAppointments(filter: UPCOMING) { scheduledAt doctor { name } } }"}' \
  http://localhost:8080/graphql
```

### Erros

Os erros vêm no padrão do GraphQL, com a classificação em `extensions.classification`:

| Classificação | Quando |
|---|---|
| `BAD_REQUEST` | Dado inválido: data no passado ou fora do formato, e-mail ou CRM inválido, senha curta, remarcar ou cancelar uma consulta que não está agendada, concluir antes do horário |
| `NOT_FOUND` | Paciente, médico ou consulta que não existe |
| `FORBIDDEN` | O perfil não pode fazer a operação, ou o registro não é do usuário |
| `CONFLICT` | O médico já tem consulta agendada no horário; e-mail, CRM ou login já cadastrado |

```json
{
  "errors": [{
    "message": "O médico já tem uma consulta agendada nesse horário.",
    "path": ["scheduleAppointment"],
    "extensions": { "classification": "CONFLICT" }
  }],
  "data": null
}
```

Qualquer outra falha vira `INTERNAL_ERROR`, sem detalhes internos (nomes de tabela, stack trace) na resposta.

---

## Coleção do Postman

A pasta [`postman/`](postman/) tem a coleção e um environment para o Docker Compose:

- `hospital-scheduling.postman_collection.json`: 36 requests, organizadas por perfil.
- `local.postman_environment.json`: `baseUrl` = `http://localhost:8080` e `password` = `senha123`.

| Pasta | O que mostra |
|---|---|
| 0. Saúde e login | Health sem login, 401 sem credenciais e com senha errada, e o `/api/me` de cada perfil (guarda os ids para as pastas seguintes) |
| 1. Paciente | Histórico próprio com os três filtros; `FORBIDDEN` ao pedir o histórico de outro paciente, ao agendar e ao listar pacientes |
| 2. Enfermeira | Listas de pacientes e médicos, histórico de um paciente, agendamento, `CONFLICT` no mesmo horário, `BAD_REQUEST` para data passada ou fora do formato, `NOT_FOUND`, remarcação e `FORBIDDEN` ao concluir |
| 3. Médica | Histórico com anotações, edição das anotações, `BAD_REQUEST` ao concluir uma consulta futura, cadastro de paciente (que já entra com a senha nova) e de médico, `CONFLICT` de e-mail e de CRM repetidos |
| 4. Cancelamento | `FORBIDDEN` para o paciente, cancelamento pela enfermeira, `BAD_REQUEST` ao cancelar de novo, e a consulta cancelada no histórico do paciente |

Cada request tem testes que conferem o resultado, inclusive a classificação dos erros esperados. Os horários e os dados de cadastro são gerados a cada execução, então a coleção pode rodar quantas vezes quiser sobre o mesmo banco.

**No Postman:** *Import* → os dois arquivos da pasta → escolha o environment *Hospital Scheduling — local (Docker Compose)* → abra a coleção e rode no *Runner*, na ordem, porque as primeiras pastas guardam ids que as seguintes usam. Também dá para abrir request por request: o login de cada perfil já está na aba *Authorization*.

**Pela linha de comando**, com o sistema no ar (`docker compose up`):

```bash
npx newman run postman/hospital-scheduling.postman_collection.json -e postman/local.postman_environment.json
```

Depois de rodar a coleção, os e-mails de confirmação, remarcação e cancelamento da consulta do Lucas aparecem no Mailpit, em http://localhost:8025.

---

## Mensageria

```mermaid
sequenceDiagram
    participant API as scheduling-service
    participant DB as scheduling_db
    participant R as RabbitMQ
    participant N as notification-service
    participant NDB as notification_db

    API->>DB: grava a consulta + o evento em outbox_events (mesma transação)
    loop a cada 1 s
        API->>DB: busca eventos pendentes (FOR UPDATE SKIP LOCKED)
        API->>R: publica em hospital.appointments
        R-->>API: confirma o recebimento
        API->>DB: marca published_at
    end
    R->>N: entrega pela fila notification.appointments
    N->>NDB: registra o eventId, atualiza o lembrete e põe o aviso na fila (mesma transação)
    Note over R,N: falhou 3 vezes → vai para notification.appointments.dlq
```

### Exchange, routing keys e filas

| O quê | Nome |
|---|---|
| Exchange (topic, durável) | `hospital.appointments` |
| Routing keys | `appointment.scheduled`, `appointment.rescheduled`, `appointment.cancelled`, `appointment.completed` |
| Fila do serviço de notificações | `notification.appointments`, ligada com `appointment.#` |
| Exchange de mensagens mortas | `hospital.appointments.dlx` |
| Fila de mensagens mortas (DLQ) | `notification.appointments.dlq` |

O agendamento não conhece as filas: só publica no exchange. Um serviço novo (o de histórico, por exemplo) cria a própria fila e escolhe os eventos pela routing key, sem mudar nada no agendamento.

### O evento

```json
{
  "eventId": "3f1c9a52-6b7e-4d0a-9f3e-2a8c4b1d7e90",
  "type": "SCHEDULED",
  "appointmentId": 6,
  "patientId": 1,
  "patientName": "Mariana Klein",
  "patientEmail": "mariana.klein@email.com",
  "doctorId": 1,
  "doctorName": "Dra. Helena Becker",
  "doctorSpecialty": "Cardiologia",
  "scheduledAt": "2026-12-22T10:00:00",
  "reason": "Retorno com exames",
  "occurredAt": "2026-12-08T18:12:45.123-03:00"
}
```

O evento leva o que a notificação precisa, mas **nunca as anotações clínicas**: elas não saem do serviço de agendamento. A mensagem vai com `content-type: application/json`, o `eventId` como `message-id` e entrega persistente.

### Garantias

- **Nada se perde se o RabbitMQ cair** (padrão *outbox*): a consulta e o evento são gravados na mesma transação. Se o broker estiver fora do ar, a consulta é salva mesmo assim e o evento sai quando ele voltar.
- **O publicador só marca o evento como enviado depois que o broker confirma** (*publisher confirms*). Duas instâncias do serviço não publicam o mesmo evento, porque cada uma trava um lote diferente (`FOR UPDATE SKIP LOCKED`).
- **Mensagem repetida não é processada duas vezes.** A entrega é "pelo menos uma vez", e o consumidor registra o `eventId` com um `INSERT … ON CONFLICT DO NOTHING`. Uma cópia repetida não muda nada.
- **Mensagem fora de ordem não desfaz estado mais novo.** O lembrete guarda a hora do último evento aplicado (`occurredAt`). Um "agendou" que chega atrasado não reabre um lembrete já cancelado.
- **Mensagem que não dá para processar não trava a fila.** Ela é tentada 3 vezes, com espera crescente (1 s, 2 s), e depois vai para a DLQ, onde dá para inspecionar pelo painel do RabbitMQ.

---

## Notificações ao paciente

| Evento | Aviso | Quando sai |
|---|---|---|
| Consulta agendada | "Consulta agendada para 22/12/2026 às 10:00" | na próxima rodada do agendador |
| Consulta remarcada | "Consulta remarcada para …", com a nova data | na próxima rodada |
| Consulta cancelada | "Consulta de … cancelada" | na próxima rodada |
| (24 h antes da consulta) | "Lembrete: consulta em 22/12/2026 às 10:00" | quando faltam 24 h |
| Consulta realizada | nenhum (o lembrete pendente é descartado) | — |

- O lembrete acompanha a consulta: remarcar move o lembrete para a nova data (mesmo que o antigo já tenha saído), e cancelar ou concluir a consulta cancela o lembrete. Uma consulta agendada para daqui a menos de 24 h recebe o lembrete logo.
- **O e-mail não é enviado enquanto a mensagem do RabbitMQ está sendo processada.** O consumidor só põe o aviso numa fila no banco (tabela `notifications`), e um agendador separado envia a cada 30 s. Assim, uma falha no servidor de e-mail não faz a mensagem ir para a DLQ: o aviso fica pendente e é tentado de novo, até 5 vezes. Depois disso fica `FAILED`, com o último erro guardado.
- A tabela `notifications` também é o histórico do que cada paciente recebeu.
- **Para ver os e-mails:** no Docker Compose o servidor SMTP é o [Mailpit](https://mailpit.axllent.org/), que guarda os e-mails sem entregá-los de verdade. Agende uma consulta pelo GraphiQL e abra http://localhost:8025.

A antecedência do lembrete e os intervalos são configuráveis no `application.yml` do `notification-service` (`app.reminder.advance-hours`, `app.notifications.interval-ms`, `app.notifications.max-attempts`).

---

## Decisões e por quê

**RabbitMQ, e não Kafka.** O volume de eventos de um hospital é pequeno. Precisamos de roteamento por tipo de evento, de novas tentativas e de fila de mensagens mortas, e o RabbitMQ entrega isso pronto (exchange topic, DLX). O Kafka faria mais sentido com volume muito alto ou com necessidade de reprocessar o histórico inteiro de eventos, que ele guarda.

**Outbox, e não publicar direto no RabbitMQ.** Publicar dentro do caso de uso deixa duas falhas possíveis: a consulta é gravada e o evento se perde (o broker caiu), ou o evento sai e a consulta não é gravada (o banco deu erro depois). Com o outbox, as duas coisas são uma transação só no banco, e o envio ao broker fica para um processo que tenta até conseguir.

**Idempotência no consumidor.** Com o outbox, a entrega é "pelo menos uma vez": se o serviço cair entre a confirmação do broker e a gravação do `published_at`, o evento sai de novo. Por isso o consumidor descarta os `eventId` repetidos.

**Horário do médico garantido pelo banco.** O caso de uso confere se o médico já tem consulta no horário, para dar uma mensagem clara. Mas duas requisições simultâneas passariam juntas por essa conferência, então um índice único parcial (`doctor_id, scheduled_at WHERE status = 'SCHEDULED'`) barra a segunda no banco. Consultas canceladas liberam o horário.

**Regras de acesso nos casos de uso, e `@PreAuthorize` antes.** As regras ("paciente só vê as dele", "só médico edita anotações") ficam no `core`, que não depende do Spring, para que valham qualquer que seja a porta de entrada. O `@PreAuthorize` nos controllers é uma primeira barreira, que recusa o perfil errado antes de consultar o banco. O paciente é sempre identificado pela conta autenticada, nunca por um id que ele mande.

**HTTP Basic sem sessão.** O enunciado pede autenticação básica. Cada requisição se autentica de novo, sem cookie, então o CSRF fica desligado (ele protege sessões em cookie). As senhas ficam em BCrypt, e um login inexistente demora o mesmo que uma senha errada, para não revelar quais logins existem.

**CRM com UF.** Cada conselho regional numera os próprios médicos, então o mesmo número pode existir em estados diferentes. O CRM é guardado como `123456/RS`, padronizado (sem espaços e hífens, UF em maiúsculas) para o mesmo médico não ser cadastrado duas vezes.

**Cada serviço com a própria cópia do contrato do evento.** Não há uma biblioteca compartilhada entre os serviços: o que os liga é o formato JSON da mensagem. Assim cada um evolui e é implantado sozinho, e campos novos no evento não quebram o consumidor.

**Entidades imutáveis.** Toda alteração (remarcar, cancelar, concluir) devolve uma nova instância, que passa outra vez pelas validações. Uma consulta nunca fica num estado inválido, por exemplo com anotações sem ter sido realizada (regra repetida numa CHECK do banco).

---

## Testes e CI

**177 testes**, rodando com `./mvnw verify`:

- **Unitários** (JUnit 5, AssertJ, Mockito): regras das entidades de domínio e cada caso de uso, sem subir o Spring.
- **Integração com Testcontainers**, que sobe PostgreSQL, RabbitMQ e Mailpit de verdade:
  - gateways JPA contra as migrations do Flyway, inclusive o índice de horário do médico;
  - autenticação básica e perfis (401, `FORBIDDEN`);
  - toda a API GraphQL pelo endpoint `/graphql`, com cada perfil e cada classificação de erro;
  - o evento saindo do GraphQL e chegando ao RabbitMQ pelo outbox;
  - o consumo das mensagens, o descarte de repetidas e a ida de mensagens inválidas para a DLQ;
  - o e-mail chegando ao Mailpit, conferido pela API dele.

O **GitHub Actions** (`.github/workflows/ci.yml`) roda a cada push, em dois jobs:

1. **Build e testes:** `./mvnw verify` nos dois serviços.
2. **Docker Compose:** sobe o sistema inteiro com `docker compose up --build --wait`, como na avaliação, confere o health dos dois serviços, faz uma consulta GraphQL com a conta da Mariana, roda a **coleção do Postman com o Newman** e confere que os e-mails de confirmação e de cancelamento chegaram ao Mailpit.

---

## Estrutura do repositório

```
hospital-scheduling/
├── pom.xml                         ← pom pai (módulos, versões)
├── docker-compose.yml              ← bancos, RabbitMQ, Mailpit e os dois serviços
├── .env.example                    ← variáveis para trocar senhas e nomes dos bancos
├── .github/workflows/ci.yml        ← build, testes, Docker Compose e Newman no CI
├── postman/                        ← coleção do Postman e environment local
├── scheduling-service/
│   ├── Dockerfile
│   └── src/main/
│       ├── java/com/hospital/scheduling/{core,infrastructure}
│       └── resources/
│           ├── application.yml
│           ├── graphql/schema.graphqls
│           └── db/
│               ├── migration/      ← V1 pacientes, médicos e consultas · V2 usuários · V3 outbox
│               └── seed/           ← dados de exemplo (contas e consultas)
└── notification-service/
    ├── Dockerfile
    └── src/main/
        ├── java/com/hospital/notification/{core,infrastructure}
        └── resources/
            ├── application.yml
            └── db/migration/       ← V1 lembretes e eventos processados · V2 fila de avisos
```
