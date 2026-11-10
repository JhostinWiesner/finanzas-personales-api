package com.icesi.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "savings_plans",
        check = @CheckConstraint(name = "ck_savings_plans_target_amount_positive", constraint = "target_amount > 0"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SavingsPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Owner. Must also get its own PlanParticipant row (status = accepted) when the plan is created. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private AccessAccount owner;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 255)
    private String description;

    @Positive
    @Column(name = "target_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal targetAmount;

    @Column(name = "target_date", nullable = false)
    private LocalDate targetDate;

    /** 'S'/'N' — informational flag only; every plan (shared or not) uses the same participant/contribution flow. */
    @Column(name = "is_shared", nullable = false, length = 1)
    private Character shared;

    /** 'A' active, 'C' closed, 'R' archived. */
    @Column(nullable = false, length = 1)
    private Character status;

    @OneToMany(mappedBy = "plan")
    @Builder.Default
    private Set<PlanParticipant> participants = new HashSet<>();
}
