package com.icesi.model;

import jakarta.persistence.*;
import lombok.*;

/**
 * Subclass of AccessAccount: the preferences of the accounts that use the
 * finances. Its PK is also its FK to AccessAccount (1:1 identifying relationship).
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

    /** Moneda base: código ISO 4217 en mayúsculas ({@code CurrencyCatalog}). Se elige una vez y no cambia. */
    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;
}
