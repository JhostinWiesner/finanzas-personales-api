package com.icesi.model;

import jakarta.persistence.*;
import lombok.*;

/** Catalog of academic programs a student can belong to (e.g. Ingeniería de Sistemas). */
@Entity
@Table(name = "academic_programs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class AcademicProgram {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;
}
