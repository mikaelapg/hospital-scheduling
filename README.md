# Hospital Scheduling — Tech Challenge Fase 3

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
| Collection do Postman | Pasta `postman/` |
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
