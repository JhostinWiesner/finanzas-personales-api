package com.icesi.controller.rest;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Currency;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.security.SecurityUser;
import com.icesi.service.ICurrencyService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.HashSet;
import java.util.Set;

import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Tests para CurrencyRestController (escritura del catálogo, solo ADMIN)")
class CurrencyRestControllerTest {

    private static final String BASE = "/rest/currencies";
    private static final String CREATE_BODY = "{\"code\": \"gbp\", \"name\": \"Libra esterlina\", \"symbol\": \"£\"}";
    private static final String UPDATE_BODY = "{\"name\": \"Libra\", \"symbol\": \"£\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ICurrencyService service;

    private Currency currency(String code, String name, String symbol) {
        return Currency.builder().code(code).name(name).symbol(symbol).build();
    }

    @Test
    @DisplayName("CA-13 / CA-14: POST por ADMIN responde 201 con Location y el código en mayúsculas")
    void createByAdminReturns201() throws Exception {
        when(service.create(any(Currency.class))).thenReturn(currency("GBP", "Libra esterlina", "£"));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY).with(admin()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/rest/currencies/GBP")))
                .andExpect(jsonPath("$.code").value("GBP"))
                .andExpect(jsonPath("$.name").value("Libra esterlina"))
                .andExpect(jsonPath("$.symbol").value("£"));
    }

    @Test
    @DisplayName("CA-16: POST con code de 2 letras, con dígito, name en blanco o symbol largo responde 400 con errors por campo")
    void createWithInvalidBodyReturns400() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"GB\", \"name\": \"Libra\", \"symbol\": \"£\"}").with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.code").value("El código debe tener exactamente 3 letras (A-Z)."));
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"G1P\", \"name\": \"Libra\", \"symbol\": \"£\"}").with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.code").exists());
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"GBP\", \"name\": \"  \", \"symbol\": \"123456\"}").with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("El nombre de la moneda es obligatorio."))
                .andExpect(jsonPath("$.errors.symbol").value("El símbolo no puede superar los 5 caracteres."));
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{}").with(admin()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-15: POST con un código existente responde 409")
    void createDuplicateReturns409() throws Exception {
        when(service.create(any(Currency.class)))
                .thenThrow(new ConflictException("Ya existe una moneda con el código GBP."));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY).with(admin()))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-17: PUT por ADMIN responde 200 con los datos nuevos y el código de la ruta")
    void updateByAdminReturns200() throws Exception {
        when(service.update(eq("GBP"), any(Currency.class))).thenReturn(currency("GBP", "Libra", "£"));

        mockMvc.perform(put(BASE + "/GBP").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("GBP"))
                .andExpect(jsonPath("$.name").value("Libra"));
    }

    @Test
    @DisplayName("CA-38 / RN-07: un code extra en el cuerpo del PUT se ignora y no llega a la entidad")
    void updateIgnoresCodeInBody() throws Exception {
        when(service.update(eq("GBP"), any(Currency.class))).thenReturn(currency("GBP", "Libra", "£"));

        mockMvc.perform(put(BASE + "/GBP").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"EUR\", \"name\": \"Libra\", \"symbol\": \"£\"}").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("GBP"));

        ArgumentCaptor<Currency> captor = ArgumentCaptor.forClass(Currency.class);
        verify(service).update(eq("GBP"), captor.capture());
        assertNull(captor.getValue().getCode());
        assertEquals("Libra", captor.getValue().getName());
    }

    @Test
    @DisplayName("CA-16: PUT con name en blanco o symbol largo responde 400 con errors por campo")
    void updateWithInvalidBodyReturns400() throws Exception {
        mockMvc.perform(put(BASE + "/GBP").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \" \", \"symbol\": \"123456\"}").with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.symbol").exists());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-18: PUT y DELETE de un código inexistente responden 404")
    void unknownCodeReturns404() throws Exception {
        when(service.update(eq("ZZZ"), any(Currency.class)))
                .thenThrow(new EntityNotFoundException("Moneda con código ZZZ no encontrada."));
        doThrow(new EntityNotFoundException("Moneda con código ZZZ no encontrada.")).when(service).delete("ZZZ");

        mockMvc.perform(put(BASE + "/ZZZ").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY).with(admin()))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete(BASE + "/ZZZ").with(admin())).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-19: DELETE por ADMIN responde 204 sin cuerpo")
    void deleteByAdminReturns204() throws Exception {
        mockMvc.perform(delete(BASE + "/GBP").with(admin()))
                .andExpect(status().isNoContent());

        verify(service).delete("GBP");
    }

    @Test
    @DisplayName("CA-20 / CA-21: DELETE de una moneda en uso o de COP responde 409")
    void deleteConflictReturns409() throws Exception {
        doThrow(new ConflictException("La moneda USD está en uso.")).when(service).delete("USD");
        doThrow(new ConflictException("COP es la moneda por defecto.")).when(service).delete("COP");

        mockMvc.perform(delete(BASE + "/USD").with(admin())).andExpect(status().isConflict());
        mockMvc.perform(delete(BASE + "/COP").with(admin())).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-22: POST, PUT y DELETE por un USER (aunque tenga FINANCE_WRITE) responden 403 sin llamar al servicio")
    void writesByUserReturn403() throws Exception {
        RequestPostProcessor normalUser = usuario("USER", "FINANCE_READ", "FINANCE_WRITE");

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY).with(normalUser))
                .andExpect(status().isForbidden());
        mockMvc.perform(put(BASE + "/GBP").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)
                        .with(normalUser))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(BASE + "/GBP").with(normalUser)).andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-23: POST, PUT y DELETE sin token responden 401")
    void writesWithoutTokenReturn401() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put(BASE + "/GBP").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete(BASE + "/GBP")).andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    private RequestPostProcessor admin() {
        return usuario("ADMIN", "FINANCE_READ", "FINANCE_WRITE");
    }

    private RequestPostProcessor usuario(String roleName, String... permisos) {
        // Permission compara por id: cada permiso lleva uno distinto para que el Set no los colapse.
        Set<Permission> permissions = new HashSet<>();
        for (int i = 0; i < permisos.length; i++) {
            permissions.add(Permission.builder().id((long) i + 1).name(permisos[i]).build());
        }
        Role role = Role.builder().name(roleName).permissions(permissions).build();
        AccessAccount account = AccessAccount.builder()
                .id(1L).email("admin@icesi.edu.co").passwordHash("hash").fullName("Admin Prueba")
                .status('A').roles(Set.of(role)).build();
        return user(new SecurityUser(account));
    }
}
