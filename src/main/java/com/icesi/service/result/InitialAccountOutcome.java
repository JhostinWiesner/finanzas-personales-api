package com.icesi.service.result;

/** Qué pasó al resolver la cuenta inicial. */
public enum InitialAccountOutcome {
    ADMIN_EXISTS,
    NO_ACTIVE_ADMIN,
    INVALID_VARIABLES,
    EMAIL_IN_USE,
    CREATED,
    CREATED_WITHOUT_CURRENCY
}
