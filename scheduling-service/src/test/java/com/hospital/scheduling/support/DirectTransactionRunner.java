package com.hospital.scheduling.support;

import com.hospital.scheduling.core.gateway.TransactionRunner;

import java.util.function.Supplier;

/** Roda o trabalho direto, sem transação: nos testes unitários só importa o que é chamado. */
public class DirectTransactionRunner implements TransactionRunner {

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return work.get();
    }
}
