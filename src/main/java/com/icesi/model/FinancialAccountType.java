package com.icesi.model;
import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

/** Catalog: efectivo, cuenta bancaria, billetera digital, etc. */
@Entity
@Table(name = "financial_account_types")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class FinancialAccountType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @OneToMany(mappedBy = "financialAccountType")
    @Builder.Default
    private Set<FinancialAccount> financialAccounts = new HashSet<>();
}
