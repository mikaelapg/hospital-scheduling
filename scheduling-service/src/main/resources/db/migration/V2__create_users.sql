-- Contas de acesso. O login é único e já chega em minúsculas do domínio; a senha é um hash BCrypt.
-- A conta de paciente aponta para o paciente e a de médico para o médico (uma conta por
-- cadastro); a de enfermeiro não aponta para nenhum. A CHECK garante isso também no banco.
CREATE TABLE users (
    id            BIGSERIAL    PRIMARY KEY,
    username      VARCHAR(60)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    patient_id    BIGINT       REFERENCES patients (id) ON DELETE RESTRICT,
    doctor_id     BIGINT       REFERENCES doctors (id) ON DELETE RESTRICT,
    created_at    TIMESTAMP    NOT NULL,
    updated_at    TIMESTAMP    NOT NULL,
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_patient UNIQUE (patient_id),
    CONSTRAINT uk_users_doctor UNIQUE (doctor_id),
    CONSTRAINT ck_users_role CHECK (role IN ('DOCTOR', 'NURSE', 'PATIENT')),
    CONSTRAINT ck_users_profile_link CHECK (
        (role = 'PATIENT' AND patient_id IS NOT NULL AND doctor_id IS NULL)
        OR (role = 'DOCTOR' AND doctor_id IS NOT NULL AND patient_id IS NULL)
        OR (role = 'NURSE' AND patient_id IS NULL AND doctor_id IS NULL)
    )
);
