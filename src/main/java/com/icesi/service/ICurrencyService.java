package com.icesi.service;

import com.icesi.model.Currency;

import java.util.List;

public interface ICurrencyService {

    List<Currency> findAll();

    Currency findByCode(String code);
}
