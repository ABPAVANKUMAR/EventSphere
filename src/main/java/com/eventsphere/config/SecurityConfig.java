package com.eventsphere.config;
import com.eventsphere.security.CustomUserDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.core.Ordered;
import org.springframework.web.multipart.support.MultipartFilter;

@Configuration @EnableMethodSecurity
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    @Bean
    FilterRegistrationBean<MultipartFilter> organizerEventMultipartFilter() {
        MultipartFilter multipartFilter = new MultipartFilter();
        multipartFilter.setMultipartResolverBeanName("multipartResolver");
        FilterRegistrationBean<MultipartFilter> registration =
                new FilterRegistrationBean<>(multipartFilter);
        registration.setName("organizerEventMultipartFilter");
        registration.addUrlPatterns("/organizer/events", "/organizer/events/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    @Bean DaoAuthenticationProvider authenticationProvider(CustomUserDetailsService service, PasswordEncoder encoder) {
        var provider = new DaoAuthenticationProvider(); provider.setUserDetailsService(service); provider.setPasswordEncoder(encoder); return provider;
    }
    @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/", "/about", "/login", "/register/**", "/events", "/events/**",
                        "/institutions", "/universities", "/universities/**", "/leaderboard", "/passport/**", "/certificates/verify/**", "/files/**", "/actuator/health",
                        "/css/**", "/js/**", "/images/**", "/h2-console/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/register/student", "/register/organizer").permitAll()
                .requestMatchers(HttpMethod.POST, "/events/*/register").hasRole("STUDENT")
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/institution/**").hasRole("INSTITUTION_ADMIN")
                .requestMatchers("/organizer/**").hasRole("ORGANIZER")
                .requestMatchers("/student/**").hasRole("STUDENT")
                .anyRequest().authenticated())
            .formLogin(form -> form.loginPage("/login")
                    .successHandler((request, response, authentication) -> {
                        String target = "/";
                        var session = request.getSession(false);
                        if (session != null) {
                            Object returnTo = session.getAttribute("returnTo");
                            session.removeAttribute("returnTo");
                            if (returnTo instanceof String url && url.startsWith("/")
                                    && !url.startsWith("//") && !url.contains("://") && url.length() <= 200) {
                                target = url;
                            }
                        }
                        response.sendRedirect(request.getContextPath() + target);
                    })
                    .permitAll())
            .logout(logout -> logout.logoutSuccessUrl("/").permitAll())
            .csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));
        return http.build();
    }
}
