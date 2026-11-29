package com.hospital.scheduling.infrastructure.security;

import com.hospital.scheduling.core.domain.user.UserAccount;
import com.hospital.scheduling.core.gateway.UserGateway;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Carrega a conta do banco para o Spring Security conferir a senha.
 * <p>
 * Login inexistente e senha errada terminam no mesmo 401. O {@code DaoAuthenticationProvider}
 * do Spring também confere um hash falso quando o login não existe, para que o tempo de
 * resposta não revele quais logins estão cadastrados.
 */
@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserGateway userGateway;

    public DatabaseUserDetailsService(UserGateway userGateway) {
        this.userGateway = userGateway;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        return userGateway.findByUsername(UserAccount.normalizeUsername(username))
                .map(AuthenticatedUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("Login não encontrado."));
    }
}
