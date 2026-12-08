package com.icesi.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Como en prod: con la consola H2 deshabilitada no queda ninguna regla que la abra. */
@SpringBootTest(properties = "spring.h2.console.enabled=false")
@AutoConfigureMockMvc
@DisplayName("Consola H2 deshabilitada")
class H2ConsoleDisabledIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("CA-15: la ruta de la consola se rechaza como cualquier ruta desconocida")
    void rejectsTheConsolePath() throws Exception {
        for (String path : new String[]{"/h2-console", "/h2-console/", "/h2-console/login.do", "/no-existe"}) {
            mockMvc.perform(get(path)).andExpect(status().isForbidden())
                    .andExpect(header().string("X-Frame-Options", "DENY"));
            mockMvc.perform(post(path)).andExpect(status().isForbidden());
        }
    }
}
