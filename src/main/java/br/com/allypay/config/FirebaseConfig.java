package br.com.allypay.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Inicializa o Firebase Admin SDK a partir do JSON da service account, cujo caminho vem por
 * variável de ambiente (FIREBASE_CREDENTIALS_PATH).
 */
@Slf4j
@Configuration
public class FirebaseConfig {

    @Value("${app.firebase.credentials-path:}")
    private String credentialsPath;

    private boolean configurado;

    @PostConstruct
    void init() {
        if (credentialsPath.isBlank()) {
            log.warn("Firebase nao configurado (app.firebase.credentials-path vazio). "
                    + "Notificacoes push ficarao desativadas.");
            return;
        }

        try (InputStream credenciais = new FileInputStream(credentialsPath)) {
            FirebaseOptions opcoes = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(credenciais))
                    .build();

            // initializeApp lança se chamado duas vezes (ex.: restart do devtools); só inicializa se ainda não houver app.
            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseApp.initializeApp(opcoes);
            }

            configurado = true;
            log.info("Firebase Admin SDK inicializado (notificacoes push habilitadas).");
        } catch (IOException e) {
            log.error("Falha ao inicializar o Firebase (path={}). Notificacoes push desativadas.",
                    credentialsPath, e);
        }
    }

    public boolean estaConfigurado() {
        return configurado;
    }
}
