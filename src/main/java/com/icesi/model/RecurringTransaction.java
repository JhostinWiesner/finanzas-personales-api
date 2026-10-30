package com.icesi.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/** Template/forecast for a recurring movement (rent, subscriptions, etc.). */
@Entity
@Table(name = "recurring_transactions",
        check = @CheckConstraint(name = "ck_recurring_transactions_amount_positive", constraint = "amount > 0"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class RecurringTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "financial_account_id", nullable = false)
    private FinancialAccount financialAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 255)
    private String description;

    @Positive
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    /** 'S' weekly, 'Q' biweekly, 'M' monthly, 'T' quarterly, 'SM' semiannual, 'A' annual. */
    @Column(nullable = false, length = 2)
    private String frequency;

    @Column(name = "cutoff_date", nullable = false)
    private LocalDate cutoffDate;

    @Column(name = "next_date", nullable = false)
    private LocalDate nextDate;

    /** 'A' active, 'S' suspended, 'B' discontinued. */
    @Column(nullable = false, length = 1)
    private Character status;

    @OneToMany(mappedBy = "recurringTransaction")
    @Builder.Default
    private Set<Transaction> transactions = new HashSet<>();
}
