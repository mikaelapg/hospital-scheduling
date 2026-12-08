package com.hospital.scheduling.infrastructure.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Autenticação básica (HTTP Basic), como pede o enunciado.
 * <ul>
 *   <li>Toda requisição precisa de login e senha; sem eles, ou com eles errados, a resposta é 401.
 *       A exceção é o {@code /actuator/health}, que o Docker usa para saber se o serviço está de pé
 *       e que não expõe dado nenhum além de UP ou DOWN.</li>
 *   <li>Sem sessão: cada requisição se autentica de novo, como uma API costuma fazer.</li>
 *   <li>CSRF desligado: ele protege sessões guardadas em cookie, que esta API não usa.</li>
 *   <li>{@code @EnableMethodSecurity} liga o {@code @PreAuthorize}, onde ficam as regras por
 *       perfil de cada operação (403 quando o perfil não pode).</li>
 * </ul>
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .anyRequest().authenticated())
                .httpBasic(basic -> basic.realmName("hospital-scheduling"))
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
