package com.example.labequipmentborrowingsystem.config;

import com.example.labequipmentborrowingsystem.common.auth.TokenService;
import com.example.labequipmentborrowingsystem.user.entity.Permission;
import com.example.labequipmentborrowingsystem.user.entity.Role;
import com.example.labequipmentborrowingsystem.user.entity.User;
import com.example.labequipmentborrowingsystem.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/**
 * JWT/Bearer 认证过滤器。
 * 解析 Authorization: Bearer <token>，将 userId 作为 principal 注入 SecurityContext，
 * 权限从库实时组装：ROLE_<roleCode> + permCode（支持 hasRole/hasAuthority 两种写法）。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final TokenService tokenService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(TokenService tokenService, UserRepository userRepository) {
        this.tokenService = tokenService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            Long userId = tokenService.resolve(token);
            if (userId != null) {
                userRepository.findById(userId).ifPresent(user -> {
                    if (user.getStatus() == null || user.getStatus() == 0 || user.getDeleted() == 1) {
                        return;
                    }
                    Set<GrantedAuthority> authorities = new HashSet<>();
                    if (user.getRoles() != null) {
                        for (Role role : user.getRoles()) {
                            authorities.add(new SimpleGrantedAuthority("ROLE_" + role.getRoleCode()));
                            if (role.getPermissions() != null) {
                                for (Permission permission : role.getPermissions()) {
                                    authorities.add(new SimpleGrantedAuthority(permission.getPermCode()));
                                }
                            }
                        }
                    }
                    var authentication = new UsernamePasswordAuthenticationToken(userId, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                });
            }
        }
        chain.doFilter(request, response);
    }
}