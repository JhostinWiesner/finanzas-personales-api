package com.icesi.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/**
 * Login-level account. Both administrators and students/staff are
 * an AccessAccount; only students/staff also have a UserProfile.
 */
@Entity
@Table(name = "access_accounts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class AccessAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(length = 255)
    private String photo;

    /** 'A' active, 'I' inactive. */
    @Column(nullable = false, length = 1)
    private Character status;

    @Column(name = "registration_date", nullable = false)
    private LocalDate registrationDate;

    @OneToOne(mappedBy = "accessAccount", cascade = CascadeType.ALL, orphanRemoval = true)
    private UserProfile userProfile;

    @ManyToMany
    @JoinTable(
            name = "access_account_roles",
            joinColumns = @JoinColumn(name = "access_account_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    @Builder.Default
    private Set<Role> roles = new HashSet<>();

    @OneToMany(mappedBy = "accessAccount")
    @Builder.Default
    private Set<FinancialAccount> financialAccounts = new HashSet<>();

    /** Only the user's own categories (predefined ones have accessAccount = null). */
    @OneToMany(mappedBy = "accessAccount")
    @Builder.Default
    private Set<Category> categories = new HashSet<>();

    @OneToMany(mappedBy = "accessAccount")
    @Builder.Default
    private Set<Budget> budgets = new HashSet<>();

    @OneToMany(mappedBy = "accessAccount")
    @Builder.Default
    private Set<Debt> debts = new HashSet<>();

    /** Savings plans this account owns. */
    @OneToMany(mappedBy = "accessAccount")
    @Builder.Default
    private Set<SavingsPlan> ownedSavingsPlans = new HashSet<>();

    /** Every plan this account participates in, as owner or invited member. */
    @OneToMany(mappedBy = "accessAccount")
    @Builder.Default
    private Set<PlanParticipant> planParticipations = new HashSet<>();
}
