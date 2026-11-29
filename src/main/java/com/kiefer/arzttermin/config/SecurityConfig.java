package com.kiefer.arzttermin.config;

import com.kiefer.arzttermin.ui.LoginView;
import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Local pilot security. The accounts intentionally contain synthetic demo data only.
 */
@Configuration
@EnableMethodSecurity(jsr250Enabled = true)
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.with(VaadinSecurityConfigurer.vaadin(), configurer -> configurer
                .loginView(LoginView.class));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(
            PasswordEncoder passwordEncoder,
            @Value("${DEMO_PASSWORD:demo}") String configuredPassword) {
        String password = passwordEncoder.encode(configuredPassword);
        return new InMemoryUserDetailsManager(
                User.withUsername("patient.anna").password(password).roles("PATIENT").build(),
                User.withUsername("patient.ben").password(password).roles("PATIENT").build(),
                User.withUsername("patient.clara").password(password).roles("PATIENT").build(),
                User.withUsername("praxis.haut").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.derma.friedrich").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.derma.invaliden").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.derma.goerlitzer").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.ortho.spreebogen").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.gyn.kreuzberg").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.augen.mitte").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.hno.prenzlauer").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.hausarzt.friedrich").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.hausarzt.kreuzberg").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.ortho.prenzlauer").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.gyn.mitte").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.augen.kreuzberg").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.hno.friedrich").password(password).roles("PRACTICE").build(),
                User.withUsername("praxis.derma.prenzlauer").password(password).roles("PRACTICE").build(),
                User.withUsername("portal.mia").password(password).roles("STAFF").build()
        );
    }
}
