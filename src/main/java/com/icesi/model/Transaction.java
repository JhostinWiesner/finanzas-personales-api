package com.icesi.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A real income or expense record. Every transaction is an immutable record of
 * what happened and always stores its own category (never null):
 *  - manual movement: category chosen by the user, recurringTransaction null.
 *  - confirmed from a recurring transaction: category copied from the recurring
 *    template at confirmation time; recurringTransaction is kept only as an
 *    optional reference to its origin. Later changes to the template's category
 *    do not affect past transactions.
 * The sign of the movement comes from category.type ('I' adds, 'G' subtracts);
 * the amount itself is always positive.
 */
@Entity
@Table(name = "transactions", indexes = @Index(
        name = "idx_transactions_account_date",
        columnList = "financial_account_id, date"),
        check = @CheckConstraint(name = "ck_transactions_amount_positive", constraint = "amount > 0"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "financial_account_id", nullable = false)
    private FinancialAccount financialAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recurring_transaction_id")
    private RecurringTransaction recurringTransaction;

    @Positive
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDate date;

    @Column(length = 255)
    private String description;

    @Column(name = "receipt_image", length = 1024)
    private String receiptImage;
}
