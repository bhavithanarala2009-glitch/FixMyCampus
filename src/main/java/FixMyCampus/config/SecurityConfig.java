package FixMyCampus.config;

import FixMyCampus.security.RoleBasedAuthSuccessHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

/**
 * Configures Spring Security rules, role-based access control, login/logout flows, and H2 console access.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final RoleBasedAuthSuccessHandler successHandler;

    public SecurityConfig(RoleBasedAuthSuccessHandler successHandler) {
        this.successHandler = successHandler;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/",
                                "/login",
                                "/admin/login",
                                "/register",
                                "/track",
                                "/track/**",
                                "/submit",
                                "/style.css",
                                "/css/**",
                                "/js/**",
                                "/images/**",
                                "/uploads/**",
                                "/error",
                                "/access-denied",
                                "/h2-console/**"
                        ).permitAll()
                        .requestMatchers("/admin/**", "/update/**", "/delete/**").hasRole("ADMIN")
                        .requestMatchers("/student/**").hasAnyRole("STUDENT", "ADMIN")
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .successHandler(successHandler)
                        .failureHandler(authenticationFailureHandler())
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout=true")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                )
                .exceptionHandling(ex -> ex
                        .accessDeniedPage("/access-denied")
                )
                .csrf(csrf -> csrf
                        .ignoringRequestMatchers("/h2-console/**")
                )
                .headers(headers -> headers
                        .frameOptions(frame -> frame.sameOrigin())
                );

        return http.build();
    }

    @Bean
    public AuthenticationFailureHandler authenticationFailureHandler() {
        return (request, response, exception) -> {
            String loginType = request.getParameter("loginType");
            if ("admin".equalsIgnoreCase(loginType)) {
                response.sendRedirect(request.getContextPath() + "/admin/login?error=true");
            } else {
                response.sendRedirect(request.getContextPath() + "/login?error=true");
            }
        };
    }
}
