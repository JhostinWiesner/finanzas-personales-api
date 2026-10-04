package com.icesi.model;

import jakarta.persistence.*;
import lombok.*;

/**
 * Subclass of AccessAccount: only exists for the "Usuario" (student/staff)
 * role. Its PK is also its FK to AccessAccount (1:1 identifying relationship).
 */
@Entity
@Table(name = "user_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "accessAccountId")
public class UserProfile {

    @Id
    @Column(name = "access_account_id")
    private Long accessAccountId;

    @OneToOne
    @MapsId
    @JoinColumn(name = "access_account_id")
    private AccessAccount accessAccount;

    @Column(name = "academic_program", length = 100)
    private String academicProgram;

    @Column(nullable = false, length = 10)
    private String currency;
}
