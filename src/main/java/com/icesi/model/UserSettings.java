package com.icesi.model;

import jakarta.persistence.*;
import lombok.*;

/**
 * Subclass of AccessAccount: only exists for the "Usuario" (student/staff)
 * role. Its PK is also its FK to AccessAccount (1:1 identifying relationship).
 */
@Entity
@Table(name = "user_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "accessAccountId")
public class UserSettings {

    @Id
    @Column(name = "access_account_id")
    private Long accessAccountId;

    @OneToOne
    @MapsId
    @JoinColumn(name = "access_account_id")
    private AccessAccount accessAccount;

    /** Nullable: not every user is a student. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "academic_program_id")
    private AcademicProgram academicProgram;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "currency_code", nullable = false)
    private Currency currency;
}
