package com.icesi.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/**
 * Membership of an AccessAccount in a SavingsPlan. Also carries the invitation
 * lifecycle (RF26-27) and the optional individual goal (RF31).
 */
@Entity
@Table(name = "plan_participants", uniqueConstraints = @UniqueConstraint(
        name = "uq_plan_participants_plan_account",
        columnNames = {"plan_id", "access_account_id"}),
        check = @CheckConstraint(name = "ck_plan_participants_individual_goal_positive", constraint = "individual_goal > 0"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class PlanParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id", nullable = false)
    private SavingsPlan plan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "access_account_id", nullable = false)
    private AccessAccount accessAccount;

    @Positive
    @Column(name = "individual_goal", precision = 14, scale = 2)
    private BigDecimal individualGoal;

    /** 'invited', 'accepted', 'rejected', 'withdrawn'. */
    @Column(nullable = false, length = 20)
    private String status;

    @OneToMany(mappedBy = "planParticipant")
    @Builder.Default
    private Set<PlanContribution> contributions = new HashSet<>();
}
