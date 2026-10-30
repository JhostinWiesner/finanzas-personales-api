package com.icesi.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A contribution made by a participant from one of their own financial accounts.
 * Withdrawing a contribution (RF24) is a soft-delete: set status = 'R', never
 * physically delete the row, so the plan keeps a full audit trail.
 */
@Entity
@Table(name = "plan_contributions", indexes = @Index(
        name = "idx_plan_contributions_account",
        columnList = "financial_account_id"),
        check = @CheckConstraint(name = "ck_plan_contributions_amount_positive", constraint = "amount > 0"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class PlanContribution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_participant_id", nullable = false)
    private PlanParticipant planParticipant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "financial_account_id", nullable = false)
    private FinancialAccount financialAccount;

    @Positive
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDate date;

    /** 'A' active, 'R' withdrawn. */
    @Column(nullable = false, length = 1)
    private Character status;
}
