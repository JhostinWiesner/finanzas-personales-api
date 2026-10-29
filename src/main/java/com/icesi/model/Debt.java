package com.icesi.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "debts",
        check = @CheckConstraint(name = "ck_debts_total_amount_positive", constraint = "total_amount > 0"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Debt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "access_account_id", nullable = false)
    private AccessAccount accessAccount;

    /** Free text — the counterparty is not required to be a platform user. */
    @Column(nullable = false, length = 150)
    private String counterparty;

    /** 'D' I owe, 'A' owed to me. */
    @Column(nullable = false, length = 1)
    private Character type;

    @Positive
    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "origin_date", nullable = false)
    private LocalDate originDate;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(length = 255)
    private String description;

    /** 'P' pending, 'C' closed. Closed automatically by the service layer when balance reaches 0. */
    @Column(nullable = false, length = 1)
    private Character status;

    @OneToMany(mappedBy = "debt")
    @Builder.Default
    private Set<DebtPayment> payments = new HashSet<>();
}
