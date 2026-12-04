package br.com.allypay.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

@Slf4j
@Configuration
public class FirebaseConfig {

    @Value("${app.firebase.credentials-json:}")
    private String credentialsJson;

    @Value("${app.firebase.credentials-path:}")
    private String credentialsPath;

    private boolean configurado;

    @PostConstruct
    void init() {
        InputStream credenciais = abrirCredenciais();
        if (credenciais == null) {
            log.warn("Firebase nao configurado (sem FIREBASE_CREDENTIALS_JSON nem FIREBASE_CREDENTIALS_PATH). "
                    + "Notificacoes push ficarao desativadas.");
            return;
        }

        try (credenciais) {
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
            log.error("Falha ao inicializar o Firebase. Notificacoes push desativadas.", e);
        }
    }

    /** Prioriza o conteúdo via env var (produção) e cai no arquivo por caminho (dev local). */
    private InputStream abrirCredenciais() {
        if (!credentialsJson.isBlank()) {
            return new ByteArrayInputStream(credentialsJson.getBytes(StandardCharsets.UTF_8));
        }
        if (!credentialsPath.isBlank()) {
            try {
                return new FileInputStream(credentialsPath);
            } catch (FileNotFoundException e) {
                log.error("Arquivo de credenciais do Firebase nao encontrado (path={}).", credentialsPath, e);
            }
        }
        return null;
    }

    public boolean estaConfigurado() {
        return configurado;
    }
}
