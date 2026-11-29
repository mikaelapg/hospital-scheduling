package com.hospital.scheduling.core.gateway;

import com.hospital.scheduling.core.domain.user.UserAccount;

import java.util.Optional;

/** Porta de persistência das contas de acesso. */
public interface UserGateway {

    UserAccount save(UserAccount account);

    /** Busca pelo login já normalizado (em minúsculas). */
    Optional<UserAccount> findByUsername(String username);

    boolean existsByUsername(String username);
}
