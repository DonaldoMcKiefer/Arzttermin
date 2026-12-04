package com.kiefer.arzttermin.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;
import java.util.Set;

@Component
public class PracticeOnboardingMailer {

    private final JavaMailSender mail;
    private final String baseUrl;
    private final String from;

    public PracticeOnboardingMailer(JavaMailSender mail,
                                    @Value("${terminradar.practice-onboarding.link-base-url}") String baseUrl,
                                    @Value("${terminradar.practice-onboarding.mail-from}") String from) {
        this.mail = mail;
        this.baseUrl = validatedBaseUrl(baseUrl);
        this.from = from;
    }

    public void confirmEmail(String email, String practiceName, String token) {
        send(email, "E-Mail-Adresse für die Praxisanmeldung bestätigen", """
                Für die Praxis „%s“ wurde eine Anmeldung bei arzttermin.help eingereicht.

                Bitte öffnen Sie diesen Link und bestätigen Sie dort Ihre E-Mail-Adresse. Der Link ist 48 Stunden gültig:
                %s/praxis/email-bestaetigen?token=%s

                Falls Sie die Anmeldung nicht eingereicht haben, können Sie diese E-Mail ignorieren.
                """.formatted(practiceName, baseUrl, token));
    }

    public void activateAccount(String email, String practiceName, String token) {
        send(email, "Einladung zum Praxiskonto", """
                Sie haben eine Einladung zum Praxiskonto von „%s“ auf arzttermin.help erhalten.

                Öffnen Sie diesen Link und vergeben Sie Ihr persönliches Passwort. Der Link ist 72 Stunden gültig:
                %s/praxis/einladung?token=%s

                Falls Sie keine Einladung erwarten, können Sie diese E-Mail ignorieren.
                """.formatted(practiceName, baseUrl, token));
    }

    public void rejectApplication(String email, String practiceName) {
        send(email, "Rückmeldung zur Praxisanmeldung", """
                Ihre Anmeldung für die Praxis „%s“ auf arzttermin.help wurde geprüft.
                Die Praxis wurde nicht freigeschaltet. Bei Fragen wenden Sie sich bitte an den Portalbetreiber.
                """.formatted(practiceName));
    }

    private void send(String email, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject(subject);
        message.setText(body);
        try {
            mail.send(message);
        } catch (MailException failure) {
            // Mail exceptions may embed the full message, including its one-time link.
            throw new PracticeOnboardingException("delivery_failed");
        }
    }

    private static String validatedBaseUrl(String configured) {
        URI uri = URI.create(configured.strip());
        String host = uri.getHost();
        boolean localHost = host != null && Set.of("localhost", "127.0.0.1", "[::1]", "::1")
                .contains(host.toLowerCase(Locale.ROOT));
        if (host == null || uri.getUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null
                || !Set.of("", "/").contains(uri.getRawPath())
                || !("https".equalsIgnoreCase(uri.getScheme()) || localHost && "http".equalsIgnoreCase(uri.getScheme()))) {
            throw new IllegalArgumentException("PRACTICE_LINK_BASE_URL must be the portal's HTTPS origin or local HTTP origin");
        }
        String result = uri.toASCIIString();
        return result.endsWith("/") ? result.substring(0, result.length() - 1) : result;
    }
}
