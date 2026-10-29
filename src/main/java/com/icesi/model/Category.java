package com.icesi.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

/**
 * Single table for both predefined (admin-owned, accessAccount == null)
 * and personal categories (accessAccount != null).
 */
@Entity
@Table(name = "categories", uniqueConstraints = @UniqueConstraint(
        name = "uq_categories_account_name",
        columnNames = {"access_account_id", "name"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Null = predefined by an administrator. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "access_account_id")
    private AccessAccount accessAccount;

    @Column(nullable = false, length = 100)
    private String name;

    /** 'I' income, 'G' expense. */
    @Column(nullable = false, length = 1)
    private Character type;

    @OneToMany(mappedBy = "category")
    @Builder.Default
    private Set<Transaction> transactions = new HashSet<>();

    @OneToMany(mappedBy = "category")
    @Builder.Default
    private Set<RecurringTransaction> recurringTransactions = new HashSet<>();

    @OneToMany(mappedBy = "category")
    @Builder.Default
    private Set<Budget> budgets = new HashSet<>();
}
