package com.hospital.scheduling.core.gateway;

import java.util.function.Supplier;

/**
 * Porta para rodar várias gravações numa transação só: ou todas valem, ou nenhuma.
 * <p>
 * Os casos de uso não dependem do Spring, então não usam {@code @Transactional}. Quando um
 * caso de uso grava em mais de um lugar (paciente e conta de acesso, por exemplo), ele passa
 * o trabalho por aqui.
 */
public interface TransactionRunner {

    <T> T inTransaction(Supplier<T> work);
}
