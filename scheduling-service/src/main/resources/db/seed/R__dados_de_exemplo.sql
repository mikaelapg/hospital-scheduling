-- Dados de exemplo para rodar e testar o sistema (Postman, avaliação).
-- Todas as contas usam a senha "senha123". Não use estes dados em produção: para desligar,
-- tire "classpath:db/seed" de spring.flyway.locations.
--
-- É uma migration repetível (R__): o Flyway a roda depois das versionadas e de novo sempre
-- que o arquivo mudar. O ON CONFLICT DO NOTHING faz com que rodar de novo não duplique nada.
-- O hash BCrypt é gerado pelo próprio PostgreSQL (pgcrypto), no formato que o Spring aceita.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO doctors (name, crm, specialty, created_at, updated_at) VALUES
    ('Dra. Helena Becker', '123456/RS', 'Cardiologia', now(), now()),
    ('Dr. Rafael Schmitt', '234567/RS', 'Clínica geral', now(), now())
ON CONFLICT (crm) DO NOTHING;

INSERT INTO patients (name, email, phone, created_at, updated_at) VALUES
    ('Mariana Klein', 'mariana.klein@email.com', '(51) 99876-1234', now(), now()),
    ('Lucas Hoffmann', 'lucas.hoffmann@email.com', '(51) 99654-3210', now(), now())
ON CONFLICT (email) DO NOTHING;

INSERT INTO users (username, password_hash, role, doctor_id, created_at, updated_at)
SELECT 'helena.becker', crypt('senha123', gen_salt('bf', 10)), 'DOCTOR', id, now(), now()
FROM doctors WHERE crm = '123456/RS'
ON CONFLICT (username) DO NOTHING;

INSERT INTO users (username, password_hash, role, doctor_id, created_at, updated_at)
SELECT 'rafael.schmitt', crypt('senha123', gen_salt('bf', 10)), 'DOCTOR', id, now(), now()
FROM doctors WHERE crm = '234567/RS'
ON CONFLICT (username) DO NOTHING;

INSERT INTO users (username, password_hash, role, created_at, updated_at)
VALUES ('carla.muller', crypt('senha123', gen_salt('bf', 10)), 'NURSE', now(), now())
ON CONFLICT (username) DO NOTHING;

INSERT INTO users (username, password_hash, role, patient_id, created_at, updated_at)
SELECT 'mariana.klein', crypt('senha123', gen_salt('bf', 10)), 'PATIENT', id, now(), now()
FROM patients WHERE email = 'mariana.klein@email.com'
ON CONFLICT (username) DO NOTHING;

INSERT INTO users (username, password_hash, role, patient_id, created_at, updated_at)
SELECT 'lucas.hoffmann', crypt('senha123', gen_salt('bf', 10)), 'PATIENT', id, now(), now()
FROM patients WHERE email = 'lucas.hoffmann@email.com'
ON CONFLICT (username) DO NOTHING;

-- Consultas de exemplo, com datas relativas ao momento em que o seed roda.
-- Mariana: uma realizada, uma cancelada, duas agendadas. Lucas: uma agendada.
-- Cada INSERT só roda se aquela consulta (paciente + motivo) ainda não existir.

INSERT INTO appointments (patient_id, doctor_id, scheduled_at, reason, status, clinical_notes, created_at, updated_at)
SELECT p.id, d.id, date_trunc('hour', now()) - interval '30 days', 'Dor no peito ao subir escadas', 'COMPLETED',
       'Eletrocardiograma sem alterações. Pressão 13 por 8. Solicitado teste ergométrico.', now(), now()
FROM patients p, doctors d
WHERE p.email = 'mariana.klein@email.com' AND d.crm = '123456/RS'
  AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = p.id AND a.reason = 'Dor no peito ao subir escadas');

INSERT INTO appointments (patient_id, doctor_id, scheduled_at, reason, status, clinical_notes, created_at, updated_at)
SELECT p.id, d.id, date_trunc('hour', now()) - interval '7 days', 'Check-up anual', 'CANCELLED', NULL, now(), now()
FROM patients p, doctors d
WHERE p.email = 'mariana.klein@email.com' AND d.crm = '234567/RS'
  AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = p.id AND a.reason = 'Check-up anual');

INSERT INTO appointments (patient_id, doctor_id, scheduled_at, reason, status, clinical_notes, created_at, updated_at)
SELECT p.id, d.id, date_trunc('hour', now()) + interval '5 days', 'Resultado do teste ergométrico', 'SCHEDULED', NULL, now(), now()
FROM patients p, doctors d
WHERE p.email = 'mariana.klein@email.com' AND d.crm = '123456/RS'
  AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = p.id AND a.reason = 'Resultado do teste ergométrico');

INSERT INTO appointments (patient_id, doctor_id, scheduled_at, reason, status, clinical_notes, created_at, updated_at)
SELECT p.id, d.id, date_trunc('hour', now()) + interval '20 days', 'Check-up anual remarcado', 'SCHEDULED', NULL, now(), now()
FROM patients p, doctors d
WHERE p.email = 'mariana.klein@email.com' AND d.crm = '234567/RS'
  AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = p.id AND a.reason = 'Check-up anual remarcado');

INSERT INTO appointments (patient_id, doctor_id, scheduled_at, reason, status, clinical_notes, created_at, updated_at)
SELECT p.id, d.id, date_trunc('hour', now()) + interval '3 days', 'Dor lombar', 'SCHEDULED', NULL, now(), now()
FROM patients p, doctors d
WHERE p.email = 'lucas.hoffmann@email.com' AND d.crm = '234567/RS'
  AND NOT EXISTS (SELECT 1 FROM appointments a WHERE a.patient_id = p.id AND a.reason = 'Dor lombar');
