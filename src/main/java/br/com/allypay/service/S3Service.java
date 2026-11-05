package br.com.allypay.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.async.AsyncRequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3AsyncClient;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.net.URI;
import java.time.Duration;

@Slf4j
@Service
public class S3Service {

    @Value("${app.aws.access-key:}")
    private String accessKey;

    @Value("${app.aws.secret-key:}")
    private String secretKey;

    @Value("${app.aws.region:sa-east-1}")
    private String region;

    @Value("${app.aws.bucket:}")
    private String bucket;

    // Endpoint de um S3 "compativel" (ex.: SeaweedFS em dev). Em branco = AWS real.
    @Value("${app.aws.endpoint:}")
    private String endpoint;

    private S3AsyncClient client;
    private S3Presigner presigner;
    private boolean configurado;

    @PostConstruct
    void init() {
        configurado = !accessKey.isBlank() && !secretKey.isBlank() && !bucket.isBlank();
        if (!configurado) {
            log.warn("AWS S3 nao configurado (app.aws.*). Upload/leitura de foto de perfil ficara indisponivel.");
            return;
        }

        var credenciais = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(accessKey, secretKey));

        var clientBuilder = S3AsyncClient.builder()
                .region(Region.of(region))
                .credentialsProvider(credenciais);

        var presignerBuilder = S3Presigner.builder()
                .region(Region.of(region))
                .credentialsProvider(credenciais);

        if (!endpoint.isBlank()) {
            // S3-compativeis exigem o endpoint explicito e path-style (bucket no caminho,
            // nao como subdominio do host) — o esquema de virtual-host da AWS nao se aplica.
            URI uri = URI.create(endpoint);
            clientBuilder.endpointOverride(uri).forcePathStyle(true);
            presignerBuilder.endpointOverride(uri)
                    .serviceConfiguration(S3Configuration.builder()
                            .pathStyleAccessEnabled(true)
                            .build());
        }

        client = clientBuilder.build();
        presigner = presignerBuilder.build();

        log.info("AWS S3 configurado (regiao={}, bucket={}, endpoint={}).",
                region, bucket, endpoint.isBlank() ? "padrao AWS" : endpoint);
    }

    @PreDestroy
    void destroy() {
        if (presigner != null) {
            presigner.close();
        }
        if (client != null) {
            client.close();
        }
    }

    public boolean estaConfigurado() {
        return configurado;
    }

    /** Sobe (ou substitui) um objeto no bucket. */
    public void enviar(String chave, byte[] conteudo, String contentType) {
        exigirConfigurado();

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(chave)
                .contentType(contentType)
                .build();

        client.putObject(request, AsyncRequestBody.fromBytes(conteudo)).join();
    }

    /**
     * Gera uma URL temporária e assinada de leitura do objeto. Como a assinatura vai na
     * própria URL (query string), o cliente (ex.: Image.network do Flutter) carrega direto,
     * sem precisar do header Authorization.
     */
    public String gerarUrlLeitura(String chave, Duration validade) {
        exigirConfigurado();

        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(chave)
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(validade)
                .getObjectRequest(getRequest)
                .build();

        return presigner.presignGetObject(presignRequest).url().toString();
    }

    /** Remove um objeto do bucket (best-effort: ignora chave nula/vazia ou S3 não configurado). */
    public void remover(String chave) {
        if (!configurado || chave == null || chave.isBlank()) {
            return;
        }

        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(chave)
                .build();

        client.deleteObject(request).join();
    }

    private void exigirConfigurado() {
        if (!configurado) {
            throw new IllegalStateException("AWS S3 nao configurado.");
        }
    }
}
