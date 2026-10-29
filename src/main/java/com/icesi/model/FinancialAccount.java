package com.icesi.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.*;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/** Where the user keeps money: cash, bank account, digital wallet. */
@Entity
@Table(name = "financial_accounts",
        check = @CheckConstraint(name = "ck_financial_accounts_initial_balance_positive", constraint = "initial_balance >= 0"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class FinancialAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "access_account_id", nullable = false)
    private AccessAccount accessAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "financial_account_type_id", nullable = false)
    private FinancialAccountType financialAccountType;

    @Column(nullable = false, length = 100)
    private String name;

    @PositiveOrZero
    @Column(name = "initial_balance", nullable = false, precision = 14, scale = 2)
    private BigDecimal initialBalance;

    /** 'A' active, 'R' archived. */
    @Column(nullable = false, length = 1)
    private Character status;

    @OneToMany(mappedBy = "financialAccount")
    @Builder.Default
    private Set<Transaction> transactions = new HashSet<>();

    @OneToMany(mappedBy = "financialAccount")
    @Builder.Default
    private Set<RecurringTransaction> recurringTransactions = new HashSet<>();

    @OneToMany(mappedBy = "financialAccount")
    @Builder.Default
    private Set<PlanContribution> planContributions = new HashSet<>();

    /**
     * NOTE: current balance is intentionally NOT a persisted field.
     * It is derived: initialBalance + SUM(transactions, signed) - SUM(active plan contributions).
     * Compute it in a service/repository query, never store it here.
     */
}
