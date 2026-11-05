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
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.net.URI;
import java.time.Duration;
import java.util.concurrent.CompletionException;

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

        // So para endpoint customizado (S3 local, ex.: SeaweedFS): a AWS real ja tem
        // o bucket provisionado, entao criar no startup so faz sentido no dev.
        if (!endpoint.isBlank()) {
            garantirBucket();
        }
    }

    /**
     * Garante que o bucket exista no S3 local (SeaweedFS nao o cria no 1o PutObject).
     * Best-effort: se o S3 local estiver fora do ar, loga e segue — nao derruba o boot
     * (upload de foto so falha ao ser usado), coerente com a integracao ser opcional.
     */
    private void garantirBucket() {
        try {
            client.headBucket(b -> b.bucket(bucket)).join();
        } catch (CompletionException e) {
            if (bucketInexistente(e.getCause())) {
                criarBucket();
            } else {
                log.warn("Nao foi possivel verificar o bucket '{}' no S3 local: {}", bucket, e.getMessage());
            }
        }
    }

    private void criarBucket() {
        try {
            client.createBucket(b -> b.bucket(bucket)).join();
            log.info("Bucket '{}' criado no S3 local.", bucket);
        } catch (CompletionException e) {
            log.warn("Nao foi possivel criar o bucket '{}' no S3 local: {}", bucket, e.getMessage());
        }
    }

    private boolean bucketInexistente(Throwable causa) {
        return causa instanceof NoSuchBucketException
                || (causa instanceof S3Exception s3 && s3.statusCode() == 404);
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
