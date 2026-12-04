package br.com.allypay.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "lembrete")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Lembrete {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "grupo_id", nullable = false)
    private Grupo grupo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "credor_id", nullable = false)
    private Usuario credor;

    @ManyToOne(optional = false)
    @JoinColumn(name = "devedor_id", nullable = false)
    private Usuario devedor;

    @Column(name = "enviado_em", nullable = false)
    private Instant enviadoEm;
}
