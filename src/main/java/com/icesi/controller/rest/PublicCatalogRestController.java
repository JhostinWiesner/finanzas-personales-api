package com.icesi.controller.rest;

import com.icesi.dto.response.CurrencyResponse;
import com.icesi.util.CurrencyCatalog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Listas de solo lectura que el formulario de registro necesita antes de iniciar sesión. */
@Tag(name = "Catálogos públicos", description = "Monedas; lectura sin token")
@RestController
@RequestMapping("/rest/public")
public class PublicCatalogRestController {

    @Operation(summary = "Listar las monedas")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Monedas vigentes ordenadas por nombre")
    })
    @GetMapping("/currencies")
    public ResponseEntity<List<CurrencyResponse>> findCurrencies() {
        return ResponseEntity.ok(CurrencyCatalog.all().stream()
                .map(option -> new CurrencyResponse(option.code(), option.name(), option.symbol()))
                .toList());
    }
}
