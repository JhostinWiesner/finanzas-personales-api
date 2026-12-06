package com.icesi.security;

import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.model.Role;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IRoleRepository;
import com.icesi.service.IAccessAccountService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Permisos reales de las cuentas semilla contra la API (backend-admin-permissions): el ADMIN sin rol USER no usa
 * finanzas, ahorro ni reportes y solo administra las categorías globales y lee los tipos de cuenta.
 * <p>
 * Las pruebas de 403 de escritura mandan un cuerpo <b>válido</b>: Spring valida el {@code @RequestBody} antes de
 * evaluar {@code @PreAuthorize}, así que un cuerpo inválido respondería 400 y no probaría el permiso.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Permisos del ADMIN: sin finanzas, con categorías globales y tipos de cuenta (CATALOG_ADMIN)")
class AdminPermissionsIntegrationTest {

    private static final String ADMIN_EMAIL = "admin.sistema@icesi.edu.co";
    private static final String USER_EMAIL = "laura.perez@icesi.edu.co";
    private static final Set<String> FINANCE_AND_SAVINGS = Set.of("FINANCE_READ", "FINANCE_WRITE", "SAVINGS_MANAGE");
    private static final Pattern QUOTED = Pattern.compile("'([A-Z_]+)'");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private IAccessAccountRepository accountRepository;
    @Autowired
    private IAccessAccountService accountService;
    @Autowired
    private IRoleRepository roleRepository;
    @Autowired
    private ICategoryRepository categoryRepository;
    @Autowired
    private IJwtService jwtService;
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    // ---------- Fixtures ----------

    private AccessAccount seeded(String email) {
        return accountRepository.findByEmail(email).orElseThrow();
    }

    private String token(AccessAccount account) {
        return jwtService.generateToken(new SecurityUser(account));
    }

    private Set<String> authoritiesOf(AccessAccount account) {
        Set<String> names = new TreeSet<>();
        for (GrantedAuthority authority : new SecurityUser(account).getAuthorities()) {
            names.add(authority.getAuthority());
        }
        return names;
    }

    private MockHttpServletRequestBuilder request(HttpMethod method, String path, String token, String body) {
        MockHttpServletRequestBuilder builder = MockMvcRequestBuilders.request(method, path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return builder;
    }

    private Long categoryIdByName(Long visibleTo, String name) {
        return categoryRepository.findVisible(visibleTo).stream()
                .filter(c -> name.equals(c.getName())).map(Category::getId).findFirst().orElseThrow();
    }

    // ---------- HU-01: el ADMIN no accede a finanzas personales ----------

    @Test
    @DisplayName("CA-01 / RN-01: el ADMIN semilla tiene CATALOG_ADMIN y no tiene FINANCE_* ni SAVINGS_MANAGE")
    void seedAdminAuthorities() {
        Set<String> authorities = authoritiesOf(seeded(ADMIN_EMAIL));

        assertEquals(Set.of("ROLE_ADMIN", "USER_READ", "USER_WRITE", "ROLES_READ", "ROLES_WRITE",
                "PERMISSIONS_WRITE", "CATALOG_ADMIN"), authorities);
        FINANCE_AND_SAVINGS.forEach(p -> assertFalse(authorities.contains(p), "el ADMIN no debe tener " + p));
    }

    @Test
    @DisplayName("RN-01: el USER semilla conserva FINANCE_READ, FINANCE_WRITE y SAVINGS_MANAGE y no tiene CATALOG_ADMIN")
    void seedUserAuthorities() {
        Set<String> authorities = authoritiesOf(seeded(USER_EMAIL));

        assertTrue(authorities.containsAll(FINANCE_AND_SAVINGS));
        assertFalse(authorities.contains("CATALOG_ADMIN"));
    }

    @Test
    @DisplayName("CA-12: el login del ADMIN responde 200 y su token trae CATALOG_ADMIN y no trae FINANCE_*")
    void adminLoginTokenCarriesTheNewPermissions() throws Exception {
        MvcResult result = mockMvc.perform(MockMvcRequestBuilders.post("/rest/public/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + ADMIN_EMAIL + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String jwt = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
        String payload = new String(Base64.getUrlDecoder().decode(jwt.split("\\.")[1]), StandardCharsets.UTF_8);
        List<String> authorities = JsonPath.read(payload, "$.authorities");

        assertTrue(authorities.contains("CATALOG_ADMIN"));
        assertTrue(authorities.contains("ROLE_ADMIN"));
        FINANCE_AND_SAVINGS.forEach(p -> assertFalse(authorities.contains(p), "el token no debe traer " + p));
    }

    @ParameterizedTest(name = "CA-02: GET {0} como ADMIN sin rol USER responde 403")
    @ValueSource(strings = {
            "/rest/accounts", "/rest/accounts/balance", "/rest/accounts/1", "/rest/accounts/1/balance",
            "/rest/transactions", "/rest/recurring-transactions",
            "/rest/budgets", "/rest/budgets/execution", "/rest/budgets/suggestions",
            "/rest/debts", "/rest/debts/summary", "/rest/debts/1/payments",
            "/rest/savings-plans", "/rest/savings-plans/invitations", "/rest/savings-plans/1/participants",
            "/rest/savings-plans/1/contributions",
            "/rest/reports/monthly-summary", "/rest/reports/expenses-by-category",
            "/rest/reports/income-vs-expenses", "/rest/reports/savings-evolution"})
    void adminCannotReadFinance(String path) throws Exception {
        mockMvc.perform(request(HttpMethod.GET, path, token(seeded(ADMIN_EMAIL)), null))
                .andExpect(status().isForbidden());
    }

    static Stream<Arguments> financeWrites() {
        return Stream.of(
                Arguments.of(HttpMethod.POST, "/rest/accounts",
                        "{\"accountTypeId\":1,\"name\":\"Cuenta\",\"initialBalance\":0}"),
                Arguments.of(HttpMethod.POST, "/rest/transactions",
                        "{\"financialAccountId\":1,\"categoryId\":1,\"amount\":10.00,\"date\":\"2026-10-01\"}"),
                Arguments.of(HttpMethod.POST, "/rest/recurring-transactions",
                        "{\"financialAccountId\":1,\"categoryId\":4,\"name\":\"Gym\",\"amount\":10.00,"
                                + "\"frequency\":\"M\",\"cutoffDate\":\"2026-12-01\",\"nextDate\":\"2026-12-01\"}"),
                Arguments.of(HttpMethod.POST, "/rest/recurring-transactions/1/confirm",
                        "{\"amount\":10.00,\"date\":\"2026-10-01\",\"occurrence\":\"2026-10-01\"}"),
                Arguments.of(HttpMethod.POST, "/rest/budgets",
                        "{\"categoryId\":1,\"month\":12,\"year\":2026,\"capAmount\":100.00}"),
                Arguments.of(HttpMethod.POST, "/rest/debts",
                        "{\"counterparty\":\"Ana\",\"type\":\"D\",\"totalAmount\":10.00,"
                                + "\"originDate\":\"2026-10-01\",\"dueDate\":\"2026-11-01\"}"),
                Arguments.of(HttpMethod.POST, "/rest/debts/1/payments",
                        "{\"amount\":10.00,\"date\":\"2026-10-01\"}"),
                Arguments.of(HttpMethod.POST, "/rest/savings-plans",
                        "{\"name\":\"Plan\",\"targetAmount\":100.00,\"targetDate\":\"2027-01-01\",\"shared\":\"N\"}"),
                Arguments.of(HttpMethod.DELETE, "/rest/accounts/1", null),
                Arguments.of(HttpMethod.PATCH, "/rest/savings-plans/1/close", null));
    }

    @ParameterizedTest(name = "CA-03: {0} {1} como ADMIN sin rol USER responde 403")
    @MethodSource("financeWrites")
    void adminCannotWriteFinance(HttpMethod method, String path, String body) throws Exception {
        mockMvc.perform(request(method, path, token(seeded(ADMIN_EMAIL)), body))
                .andExpect(status().isForbidden());
    }

    private static Set<String> permissionNames(HandlerMethod handler) {
        PreAuthorize preAuthorize = AnnotatedElementUtils.findMergedAnnotation(handler.getMethod(), PreAuthorize.class);
        Set<String> names = new TreeSet<>();
        if (preAuthorize != null) {
            Matcher matcher = QUOTED.matcher(preAuthorize.value());
            while (matcher.find()) {
                names.add(matcher.group(1));
            }
        }
        return names;
    }

    private static boolean namesFinance(Set<String> names) {
        return names.stream().anyMatch(n -> n.startsWith("FINANCE_") || n.equals("SAVINGS_MANAGE"));
    }

    private Stream<HandlerMethod> restHandlers() {
        return handlerMapping.getHandlerMethods().values().stream()
                .filter(h -> h.getBeanType().getPackageName().equals("com.icesi.controller.rest"));
    }

    @Test
    @DisplayName("CA-02 / CA-03 / RN-02: ningún endpoint que exige solo FINANCE_* o SAVINGS_MANAGE es alcanzable con los permisos del ADMIN semilla")
    void noFinanceEndpointIsReachableByTheAdmin() {
        Set<String> adminAuthorities = authoritiesOf(seeded(ADMIN_EMAIL));

        List<HandlerMethod> financeOnly = restHandlers()
                .filter(h -> namesFinance(permissionNames(h)) && !permissionNames(h).contains("CATALOG_ADMIN"))
                .toList();

        assertTrue(financeOnly.size() > 60, "se esperaban más de 60 métodos de finanzas y ahorro, hay " + financeOnly.size());
        for (HandlerMethod handler : financeOnly) {
            Set<String> required = permissionNames(handler);
            assertTrue(required.stream().noneMatch(adminAuthorities::contains),
                    handler.getBeanType().getSimpleName() + "." + handler.getMethod().getName()
                            + " exige " + required + " y el ADMIN semilla lo tiene");
        }
    }

    @Test
    @DisplayName("RN-02: CATALOG_ADMIN aparece exactamente en los siete métodos de categorías y tipos de cuenta")
    void catalogAdminOpensExactlySevenMethods() {
        Set<String> methods = new TreeSet<>();
        restHandlers().filter(h -> permissionNames(h).contains("CATALOG_ADMIN"))
                .forEach(h -> methods.add(h.getBeanType().getSimpleName() + "." + h.getMethod().getName()));

        assertEquals(Set.of(
                "AccountTypeRestController.findAll", "AccountTypeRestController.findById",
                "CategoryRestController.findAll", "CategoryRestController.findById",
                "CategoryRestController.create", "CategoryRestController.update", "CategoryRestController.delete"),
                methods);
    }

    @Test
    @DisplayName("CA-04 / CA-31: un ADMIN que además tiene el rol USER usa las cuentas tras elegir su moneda")
    void adminWithUserRoleKeepsFinance() throws Exception {
        AccessAccount admin = seeded(ADMIN_EMAIL);
        accountService.assignRole(admin.getId(), "USER");

        mockMvc.perform(request(HttpMethod.GET, "/rest/accounts", token(admin), null))
                .andExpect(status().isConflict());
        mockMvc.perform(request(HttpMethod.PUT, "/rest/me/settings", token(admin), "{\"currencyCode\":\"COP\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(request(HttpMethod.GET, "/rest/accounts", token(admin), null))
                .andExpect(status().isOk());
    }

    // ---------- HU-02: categorías globales ----------

    @Test
    @DisplayName("CA-05: el ADMIN lista las categorías y solo ve las globales")
    void adminListsOnlyGlobalCategories() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/rest/categories", token(seeded(ADMIN_EMAIL)), null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].global", everyItem(is(true))));
    }

    @Test
    @DisplayName("CA-06 / CA-07: el ADMIN crea (201), edita (200) y elimina (204) una categoría global")
    void adminManagesAGlobalCategory() throws Exception {
        String admin = token(seeded(ADMIN_EMAIL));

        MvcResult created = mockMvc.perform(request(HttpMethod.POST, "/rest/categories", admin,
                        "{\"name\":\"Mascotas prueba\",\"type\":\"G\",\"global\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.global").value(true))
                .andReturn();
        Integer id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        mockMvc.perform(request(HttpMethod.PUT, "/rest/categories/" + id, admin,
                        "{\"name\":\"Mascotas editada\",\"type\":\"G\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mascotas editada"));
        mockMvc.perform(request(HttpMethod.DELETE, "/rest/categories/" + id, admin, null))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("CA-06 / C-03: el ADMIN sin rol USER recibe 403 al crear una propia, con global=false y sin el campo")
    void adminCannotCreateOwnCategories() throws Exception {
        String admin = token(seeded(ADMIN_EMAIL));

        mockMvc.perform(request(HttpMethod.POST, "/rest/categories", admin,
                        "{\"name\":\"Mascotas propias\",\"type\":\"G\",\"global\":false}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(request(HttpMethod.POST, "/rest/categories", admin,
                        "{\"name\":\"Mascotas propias\",\"type\":\"G\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CA-07: PUT y DELETE de una categoría propia de otro usuario responden 404 también al ADMIN")
    void adminSeesOthersOwnCategoriesAsMissing() throws Exception {
        String admin = token(seeded(ADMIN_EMAIL));
        Long lauraCategory = categoryIdByName(seeded(USER_EMAIL).getId(), "Gimnasio y Deporte");

        mockMvc.perform(request(HttpMethod.PUT, "/rest/categories/" + lauraCategory, admin,
                        "{\"name\":\"Otra\",\"type\":\"G\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(request(HttpMethod.DELETE, "/rest/categories/" + lauraCategory, admin, null))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-07: eliminar una global con movimientos responde 409")
    void adminCannotDeleteAGlobalInUse() throws Exception {
        Long inUse = categoryIdByName(seeded(ADMIN_EMAIL).getId(), "Alimentación");

        mockMvc.perform(request(HttpMethod.DELETE, "/rest/categories/" + inUse, token(seeded(ADMIN_EMAIL)), null))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-08: un USER sin CATALOG_ADMIN recibe 403 al crear una categoría global")
    void userCannotCreateGlobalCategories() throws Exception {
        mockMvc.perform(request(HttpMethod.POST, "/rest/categories", token(seeded(USER_EMAIL)),
                        "{\"name\":\"Global de Laura\",\"type\":\"G\",\"global\":true}"))
                .andExpect(status().isForbidden());
    }

    // ---------- HU-03: tipos de cuenta ----------

    @Test
    @DisplayName("CA-09: el ADMIN lista y consulta los tipos de cuenta (200)")
    void adminReadsAccountTypes() throws Exception {
        String admin = token(seeded(ADMIN_EMAIL));

        mockMvc.perform(request(HttpMethod.GET, "/rest/account-types", admin, null)).andExpect(status().isOk());
        mockMvc.perform(request(HttpMethod.GET, "/rest/account-types/1", admin, null)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-10: un USER con FINANCE_READ sigue listando los tipos de cuenta (200)")
    void userStillReadsAccountTypes() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/rest/account-types", token(seeded(USER_EMAIL)), null))
                .andExpect(status().isOk());
    }

    // ---------- HU-04: el MVC puede cambiar los permisos del rol (RN-06) ----------

    @Test
    @DisplayName("CA-16 / RN-06: al quitar CATALOG_ADMIN al rol ADMIN, el mismo token recibe 403 en el siguiente request")
    void removingTheRolePermissionTakesEffectImmediately() throws Exception {
        String admin = token(seeded(ADMIN_EMAIL));
        mockMvc.perform(request(HttpMethod.GET, "/rest/categories", admin, null)).andExpect(status().isOk());

        Role role = roleRepository.findByName("ADMIN").orElseThrow();
        role.getPermissions().removeIf(p -> "CATALOG_ADMIN".equals(p.getName()));
        roleRepository.saveAndFlush(role);

        mockMvc.perform(request(HttpMethod.GET, "/rest/categories", admin, null))
                .andExpect(status().isForbidden());
    }
}
