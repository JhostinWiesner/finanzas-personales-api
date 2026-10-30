package com.icesi.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "budgets", uniqueConstraints = @UniqueConstraint(
        name = "uq_budgets_account_category_period",
        columnNames = {"access_account_id", "category_id", "budget_month", "budget_year"}),
        check = @CheckConstraint(name = "ck_budgets_cap_amount_positive", constraint = "cap_amount > 0"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Budget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "access_account_id", nullable = false)
    private AccessAccount accessAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "budget_month", nullable = false)
    private Integer month;

    @Column(name = "budget_year", nullable = false)
    private Integer year;

    @Positive
    @Column(name = "cap_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal capAmount;

    /**
     * NOTE: consumed / available / % progress are NOT persisted here.
     * They are derived by summing transactions of this category, for this
     * accessAccount, within (month, year).
     */
}
