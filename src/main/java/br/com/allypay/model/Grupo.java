package br.com.allypay.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "grupo",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_grupo_idempotencia",
                columnNames = {"criado_por_id", "chave_idempotencia"}
        )
)
@Setter
@Getter
@AllArgsConstructor
@Builder
@NoArgsConstructor
public class Grupo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nomeGrupo;

    @ManyToOne
    @JoinColumn(name = "criado_por_id")
    private Usuario criadoPor;

    @Column(name = "chave_idempotencia", length = 36)
    private String chaveIdempotencia;

    @Builder.Default
    @ManyToMany
    @JoinTable(
            name = "grupo_usuario",
            joinColumns = @JoinColumn(name = "grupo_id"),
            inverseJoinColumns = @JoinColumn(name = "usuario_id")
    )
    private List<Usuario> participantes = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "grupo")
    @JsonIgnore
    private List<Despesa> despesas = new ArrayList<>();

}
