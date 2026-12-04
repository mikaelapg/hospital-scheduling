package com.hospital.scheduling.infrastructure.persistence.transaction;

import com.hospital.scheduling.core.gateway.TransactionRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Supplier;

/**
 * Abre uma transação do Spring em volta do trabalho do caso de uso. Os gateways, que têm
 * {@code @Transactional}, entram nesta mesma transação; uma exceção desfaz tudo.
 */
@Component
public class SpringTransactionRunner implements TransactionRunner {

    private final TransactionTemplate transactionTemplate;

    public SpringTransactionRunner(PlatformTransactionManager transactionManager) {
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return transactionTemplate.execute(status -> work.get());
    }
}
