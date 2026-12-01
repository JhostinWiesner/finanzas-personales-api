package com.icesi.controller.rest;

import com.icesi.service.IAcademicProgramService;
import com.icesi.service.IBalanceService;
import com.icesi.service.IBudgetService;
import com.icesi.service.ICategoryService;
import com.icesi.service.ICurrencyService;
import com.icesi.service.IFinancialAccountService;
import com.icesi.service.IFinancialAccountTypeService;
import com.icesi.service.IRecurringTransactionService;
import com.icesi.service.IReportService;
import com.icesi.service.ITransactionService;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Base de las pruebas de controlador REST con servicios simulados.
 * <p>
 * Spring identifica un contexto por su configuracion (clase de la aplicacion, personalizadores y beans simulados).
 * Si cada clase declarara sus propios {@code @MockitoBean}, la suite arrancaria un contexto por clase. Aqui se
 * declaran una sola vez los servicios que se simulan, de modo que todas las subclases comparten el mismo contexto.
 * <p>
 * Reglas para las subclases:
 * <ul>
 *   <li>Piden el mock con {@code @Autowired} (no declaran {@code @MockitoBean} propios).</li>
 *   <li>No agregan propiedades, perfiles, {@code @Import} ni otros beans simulados: cualquier diferencia de
 *       configuracion crea un contexto nuevo.</li>
 *   <li>Un servicio nuevo que se quiera simular se agrega a {@code types} de esta clase.</li>
 * </ul>
 * Los mocks se reinician despues de cada prueba ({@code MockReset.AFTER}, el valor por defecto de
 * {@code @MockitoBean}), asi que una prueba no ve lo configurado por otra. Por eso los mocks se configuran dentro de
 * cada metodo de prueba o de un {@code @BeforeEach}, nunca en {@code @BeforeAll} ni en campos estaticos.
 */
@SpringBootTest
@AutoConfigureMockMvc
@MockitoBean(types = {
        IAcademicProgramService.class,
        IFinancialAccountTypeService.class,
        IBudgetService.class,
        ICategoryService.class,
        ICurrencyService.class,
        IFinancialAccountService.class,
        IBalanceService.class,
        IRecurringTransactionService.class,
        IReportService.class,
        ITransactionService.class
})
abstract class RestControllerMockTestBase {
}
