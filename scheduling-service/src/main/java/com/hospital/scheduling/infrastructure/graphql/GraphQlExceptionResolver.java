package com.hospital.scheduling.infrastructure.graphql;

import com.hospital.scheduling.core.application.exception.DuplicateResourceException;
import com.hospital.scheduling.core.application.exception.ForbiddenOperationException;
import com.hospital.scheduling.core.application.exception.ResourceNotFoundException;
import com.hospital.scheduling.core.application.exception.ScheduleConflictException;
import com.hospital.scheduling.core.domain.exception.DomainValidationException;
import graphql.ErrorClassification;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.stereotype.Component;

/**
 * Traduz as exceções dos casos de uso em erros GraphQL com classificação padronizada, que o
 * cliente lê em {@code errors[].extensions.classification}:
 * <ul>
 *   <li>{@code BAD_REQUEST}: dado inválido ou regra de negócio violada.</li>
 *   <li>{@code NOT_FOUND}: registro inexistente.</li>
 *   <li>{@code FORBIDDEN}: o perfil não pode fazer a operação, ou o registro não é do usuário.</li>
 *   <li>{@code CONFLICT}: o médico já tem consulta agendada no horário, ou já existe um registro
 *       com o mesmo e-mail, CRM ou login.</li>
 * </ul>
 * O {@code AccessDeniedException} do {@code @PreAuthorize} já vira {@code FORBIDDEN} pelo
 * resolver de segurança do Spring for GraphQL. Qualquer outra exceção vira
 * {@code INTERNAL_ERROR}, sem expor detalhes.
 */
@Component
public class GraphQlExceptionResolver extends DataFetcherExceptionResolverAdapter {

    @Override
    protected GraphQLError resolveToSingleError(Throwable ex, DataFetchingEnvironment env) {
        ErrorClassification type;
        if (ex instanceof DomainValidationException) {
            type = ErrorType.BAD_REQUEST;
        } else if (ex instanceof ResourceNotFoundException) {
            type = ErrorType.NOT_FOUND;
        } else if (ex instanceof ForbiddenOperationException) {
            type = ErrorType.FORBIDDEN;
        } else if (ex instanceof ScheduleConflictException || ex instanceof DuplicateResourceException) {
            type = GraphQlErrorType.CONFLICT;
        } else if (ex instanceof DataIntegrityViolationException) {
            // Duas requisições simultâneas passaram pela conferência e o banco barrou a segunda.
            // A mensagem do banco não vai para o cliente: ela expõe nomes de tabelas e colunas.
            return GraphqlErrorBuilder.newError(env)
                    .errorType(GraphQlErrorType.CONFLICT)
                    .message("Já existe um registro com esses dados.")
                    .build();
        } else {
            return null;
        }
        return GraphqlErrorBuilder.newError(env)
                .errorType(type)
                .message(ex.getMessage())
                .build();
    }
}
