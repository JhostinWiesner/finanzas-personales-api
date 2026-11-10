package com.icesi.repository.projection;

import java.math.BigDecimal;

public interface MonthTypeAmountTotal {

    Integer getMonth();

    Character getType();

    BigDecimal getTotal();
}
