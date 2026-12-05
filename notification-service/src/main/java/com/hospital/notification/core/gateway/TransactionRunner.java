package com.hospital.notification.core.gateway;

import java.util.function.Supplier;

/** Porta para rodar várias gravações numa transação só: ou todas valem, ou nenhuma. */
public interface TransactionRunner {

    <T> T inTransaction(Supplier<T> work);
}
