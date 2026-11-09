package com.icesi.service;

import com.icesi.model.Currency;

import java.util.List;

public interface ICurrencyService {

    List<Currency> findAll();

    Currency findByCode(String code);

    /** Como {@link #findByCode}, pero un código nulo o vacío resuelve la moneda por defecto (COP). */
    Currency findByCodeOrDefault(String code);

    /** Crea una moneda; el código se normaliza a mayúsculas y debe ser único. */
    Currency create(Currency currency);

    /** Actualiza solo {@code name} y {@code symbol}; el código no cambia. */
    Currency update(String code, Currency changes);

    /** Elimina una moneda que no sea COP ni esté en uso en las preferencias de algún usuario. */
    void delete(String code);
}
