package com.hospital.scheduling.infrastructure.graphql;

import graphql.ErrorClassification;

/** Classificações de erro deste serviço que não existem no {@code ErrorType} do Spring for GraphQL. */
public enum GraphQlErrorType implements ErrorClassification {
    /** A operação conflita com o estado atual, como um horário de médico já ocupado (equivale ao HTTP 409). */
    CONFLICT
}
