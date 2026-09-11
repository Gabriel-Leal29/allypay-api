package br.com.allypay.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

// Um usuário pode ter vários aparelhos (várias linhas), mas cada token é único globalmente:
@Entity
@Table(name = "dispositivo_token")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DispositivoToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    // Token do FCM: string longa; unico para não duplicar o mesmo aparelho.
    @Column(nullable = false, unique = true, length = 512)
    private String token;

    @Column(length = 20)
    private String plataforma;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;
}
