package com.icesi.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A real income or expense record. Exactly one of category / recurringTransaction
 * must be set (enforced by ck_tx_origin at the DB level):
 *  - manual movement: category set, recurringTransaction null.
 *  - confirmed from a recurring transaction: recurringTransaction set, category null
 *    (its effective category is inherited from recurringTransaction.getCategory()).
 */
@Entity
@Table(name = "transactions")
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
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recurring_transaction_id")
    private RecurringTransaction recurringTransaction;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDate date;

    @Column(length = 255)
    private String description;

    @Column(name = "receipt_image", length = 255)
    private String receiptImage;

    /** Convenience accessor: category set directly, or inherited from the recurring template. */
    @Transient
    public Category getEffectiveCategory() {
        if (category != null) {
            return category;
        }
        return recurringTransaction != null ? recurringTransaction.getCategory() : null;
    }
}
