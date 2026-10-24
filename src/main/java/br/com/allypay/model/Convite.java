package br.com.allypay.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "convite")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Convite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "grupo_id", nullable = false)
    private Grupo grupo;

    // Quem foi convidado (recebe o convite e decide aceitar/recusar).
    @ManyToOne(optional = false)
    @JoinColumn(name = "convidado_id", nullable = false)
    private Usuario convidado;

    // Quem convidou (o dono do grupo) — usado no texto da notificação.
    @ManyToOne(optional = false)
    @JoinColumn(name = "convidado_por_id", nullable = false)
    private Usuario convidadoPor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusConvite status;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "respondido_em")
    private Instant respondidoEm;
}
