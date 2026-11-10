package com.icesi.model;

import jakarta.persistence.*;
import lombok.*;

/** Catalog of currencies. The ISO 4217 code (e.g. COP) is the natural primary key. */
@Entity
@Table(name = "currencies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "code")
public class Currency {

    @Id
    @Column(length = 3)
    private String code;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, length = 5)
    private String symbol;
}
