package com.hospital.scheduling.core.gateway;

/**
 * Porta para gerar o hash de uma senha. O core não sabe qual algoritmo é usado
 * (a infraestrutura usa BCrypt) e nunca guarda a senha em texto.
 */
public interface PasswordHasher {

    String hash(String rawPassword);
}
