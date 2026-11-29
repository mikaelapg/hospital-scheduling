package com.hospital.scheduling.infrastructure.persistence.user;

import com.hospital.scheduling.core.domain.user.UserAccount;
import com.hospital.scheduling.core.gateway.UserGateway;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
public class UserJpaGateway implements UserGateway {

    private final UserJpaRepository repository;

    public UserJpaGateway(UserJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public UserAccount save(UserAccount account) {
        UserEntity entity = account.getId() == null
                ? new UserEntity()
                : repository.findById(account.getId()).orElseThrow(() ->
                        new IllegalStateException("Conta " + account.getId() + " não existe para ser atualizada."));
        entity.setUsername(account.getUsername());
        entity.setPasswordHash(account.getPasswordHash());
        entity.setRole(account.getRole());
        entity.setPatientId(account.getPatientId());
        entity.setDoctorId(account.getDoctorId());
        return toDomain(repository.saveAndFlush(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserAccount> findByUsername(String username) {
        return repository.findByUsername(username).map(UserJpaGateway::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByUsername(String username) {
        return repository.existsByUsername(username);
    }

    private static UserAccount toDomain(UserEntity entity) {
        return UserAccount.restore(entity.getId(), entity.getUsername(), entity.getPasswordHash(),
                entity.getRole(), entity.getPatientId(), entity.getDoctorId());
    }
}
