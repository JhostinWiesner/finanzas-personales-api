package com.icesi.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** La propiedad {@code app.cors.allowed-origins} de punta a punta, con espacios y una entrada vacía. */
@SpringBootTest(properties = "app.cors.allowed-origins=http://a.test, http://b.test,")
@AutoConfigureMockMvc
@DisplayName("CORS en /rest/** con orígenes configurados por propiedad")
class RestCorsConfiguredOriginsTest {

    private static final String ACAO = HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN;

    @Autowired
    private MockMvc mockMvc;

    private MockHttpServletRequestBuilder preflight(String origin) {
        return options("/rest/accounts")
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization");
    }

    @Test
    @DisplayName("CA-14 / CA-19: cada origen de la lista (con espacios y una entrada vacía) se permite")
    void everyConfiguredOriginIsAllowed() throws Exception {
        for (String origin : new String[]{"http://a.test", "http://b.test"}) {
            mockMvc.perform(preflight(origin))
                    .andExpect(status().isOk())
                    .andExpect(header().string(ACAO, origin));
        }
    }

    @Test
    @DisplayName("CA-14: al definir la propiedad ya no aplica el origen por defecto")
    void defaultOriginNoLongerApplies() throws Exception {
        mockMvc.perform(preflight("http://localhost:5173"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(ACAO));
    }
}
