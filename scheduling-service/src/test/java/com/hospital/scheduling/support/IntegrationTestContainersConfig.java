package com.hospital.scheduling.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.RabbitMQContainer;

/**
 * Tudo o que a aplicação inteira precisa para subir nos testes: o PostgreSQL e o RabbitMQ, nas
 * mesmas versões do docker-compose.yml. Todos os testes {@code @SpringBootTest} usam esta mesma
 * configuração, para que o Spring reaproveite um único contexto (e um único par de contêineres).
 */
@TestConfiguration(proxyBeanMethods = false)
@Import(PostgresTestContainerConfig.class)
public class IntegrationTestContainersConfig {

    @Bean
    @ServiceConnection
    RabbitMQContainer rabbitmq() {
        return new RabbitMQContainer("rabbitmq:3.13-management-alpine");
    }
}
