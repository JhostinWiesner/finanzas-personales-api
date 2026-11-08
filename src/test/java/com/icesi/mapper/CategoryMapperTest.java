package com.icesi.mapper;

import com.icesi.dto.request.CategoryRequest;
import com.icesi.dto.request.CategoryUpdateRequest;
import com.icesi.dto.response.CategoryResponse;
import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests para CategoryMapper")
class CategoryMapperTest {

    private static CategoryMapper mapper;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        mapper = Mappers.getMapper(CategoryMapper.class);
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("CA-41 / RN-11: global es verdadero cuando la categoría no tiene propietario")
    void globalWhenNoOwner() {
        CategoryResponse response = mapper.entityToDto(
                Category.builder().id(1L).name("Transporte").type('G').build());

        assertEquals(1L, response.id());
        assertEquals("Transporte", response.name());
        assertEquals('G', response.type());
        assertTrue(response.global());
    }

    @Test
    @DisplayName("CA-41: global es falso cuando la categoría tiene propietario")
    void notGlobalWhenOwned() {
        CategoryResponse response = mapper.entityToDto(Category.builder().id(4L).name("Becas").type('I')
                .accessAccount(AccessAccount.builder().id(2L).build()).build());

        assertFalse(response.global());
        assertEquals('I', response.type());
    }

    @Test
    @DisplayName("CA-46: dtoToEntity convierte type String → Character e ignora id y propietario")
    void createRequestConvertsType() {
        Category entity = mapper.dtoToEntity(new CategoryRequest("Mascotas", "G", false));

        assertEquals("Mascotas", entity.getName());
        assertEquals('G', entity.getType());
        assertNull(entity.getId());
        assertNull(entity.getAccessAccount());
    }

    @Test
    @DisplayName("RN-19 / CA-65: el campo global del request no llega a la entidad (lo lee el controlador)")
    void globalFlagDoesNotReachEntity() {
        Category entity = mapper.dtoToEntity(new CategoryRequest("Salud", "G", true));

        assertNull(entity.getAccessAccount());
    }

    @Test
    @DisplayName("CA-49 / RN-24: el update copia nombre y tipo")
    void updateRequestMapsNameAndType() {
        Category entity = mapper.dtoToEntity(new CategoryUpdateRequest("Nueva", "I"));

        assertEquals("Nueva", entity.getName());
        assertEquals('I', entity.getType());
        assertNull(entity.getAccessAccount());
    }

    @Test
    @DisplayName("CA-47: nombre en blanco, de más de 100 caracteres o tipo fuera de I|G no es válido")
    void validation() {
        assertTrue(validator.validate(new CategoryRequest("Ok", "I", null)).isEmpty());
        assertFalse(validator.validate(new CategoryRequest(" ", "I", null)).isEmpty());
        assertFalse(validator.validate(new CategoryRequest("x".repeat(101), "I", null)).isEmpty());
        assertFalse(validator.validate(new CategoryRequest("Ok", "X", null)).isEmpty());
        assertFalse(validator.validate(new CategoryRequest("Ok", "", null)).isEmpty());
        assertFalse(validator.validate(new CategoryUpdateRequest("Ok", "X")).isEmpty());
        assertTrue(validator.validate(new CategoryUpdateRequest("Ok", "G")).isEmpty());
    }
}
