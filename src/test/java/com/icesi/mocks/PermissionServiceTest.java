package com.icesi.mocks;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.repository.IPermissionRepository;
import com.icesi.service.impl.PermissionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class PermissionServiceTest {

    @Mock
    private IPermissionRepository permissionRepository;

    @InjectMocks
    private PermissionServiceImpl permissionServiceImpl;

    private Permission permission;

    @BeforeEach
    void setUp() {
        permission = Permission.builder()
                .id(1L)
                .name("CREATE_USER")
                .description("Permiso para crear usuarios")
                .build();
    }

    @Test
    void shouldCreatePermissionWhereAllDataIsValid() {
        // Arrange
        when(permissionRepository.existsByName("CREATE_USER")).thenReturn(false);
        when(permissionRepository.save(any(Permission.class))).thenAnswer(invocation -> {
            Permission savedPermission = invocation.getArgument(0);
            savedPermission.setId(1L);
            return savedPermission;
        });

        // Act
        Permission createdPermission = permissionServiceImpl.create(
                " CREATE_USER ", "Permiso para crear usuarios");

        // Assert
        assertNotNull(createdPermission);
        assertEquals("CREATE_USER", createdPermission.getName());
        assertEquals("Permiso para crear usuarios", createdPermission.getDescription());
        verify(permissionRepository, times(1)).existsByName("CREATE_USER");
        verify(permissionRepository, times(1)).save(any(Permission.class));
    }

    @Test
    void shouldNotCreatePermissionWithDuplicateName() {
        // Arrange
        when(permissionRepository.existsByName("CREATE_USER")).thenReturn(true);

        // Act and Assert
        assertThrows(ConflictException.class,
                () -> permissionServiceImpl.create("CREATE_USER", "Permiso para crear usuarios"));
        verify(permissionRepository, times(1)).existsByName("CREATE_USER");
        verify(permissionRepository, never()).save(any(Permission.class));
    }

    @Test
    void shouldNotCreatePermissionWithNullName() {
        // Arrange

        // Act and Assert
        assertThrows(ValidationException.class,
                () -> permissionServiceImpl.create(null, "Descripción"));
        verifyNoInteractions(permissionRepository);
    }

    @Test
    void shouldNotCreatePermissionWithBlankName() {
        // Arrange

        // Act and Assert
        assertThrows(ValidationException.class,
                () -> permissionServiceImpl.create("   ", "Descripción"));
        verifyNoInteractions(permissionRepository);
    }

    @Test
    void shouldReturnPermissionById() {
        // Arrange
        when(permissionRepository.findById(1L)).thenReturn(Optional.of(permission));

        // Act
        Permission foundPermission = permissionServiceImpl.getById(1L);

        // Assert
        assertSame(permission, foundPermission);
        verify(permissionRepository, times(1)).findById(1L);
    }

    @Test
    void shouldThrowWhenPermissionIdDoesNotExist() {
        // Arrange
        when(permissionRepository.findById(99L)).thenReturn(Optional.empty());

        // Act and Assert
        assertThrows(EntityNotFoundException.class,
                () -> permissionServiceImpl.getById(99L));
        verify(permissionRepository, times(1)).findById(99L);
    }

    @Test
    void shouldReturnAllPermissions() {
        // Arrange
        when(permissionRepository.findAll()).thenReturn(List.of(permission));

        // Act
        List<Permission> foundPermissions = permissionServiceImpl.getAll();

        // Assert
        assertNotNull(foundPermissions);
        assertEquals(List.of(permission), foundPermissions);
        verify(permissionRepository, times(1)).findAll();
    }

    @Test
    void shouldUpdatePermissionWhereAllDataIsValid() {
        // Arrange
        when(permissionRepository.findById(1L)).thenReturn(Optional.of(permission));
        when(permissionRepository.findByName("UPDATE_USER")).thenReturn(Optional.empty());
        when(permissionRepository.save(permission)).thenReturn(permission);

        // Act
        Permission updatedPermission = permissionServiceImpl.update(
                1L, " UPDATE_USER ", "Permiso para actualizar usuarios");

        // Assert
        assertSame(permission, updatedPermission);
        assertEquals("UPDATE_USER", updatedPermission.getName());
        assertEquals("Permiso para actualizar usuarios", updatedPermission.getDescription());
        verify(permissionRepository, times(1)).findById(1L);
        verify(permissionRepository, times(1)).findByName("UPDATE_USER");
        verify(permissionRepository, times(1)).save(permission);
    }

    @Test
    void shouldAllowUpdatingPermissionWithItsCurrentName() {
        // Arrange
        when(permissionRepository.findById(1L)).thenReturn(Optional.of(permission));
        when(permissionRepository.findByName("CREATE_USER")).thenReturn(Optional.of(permission));
        when(permissionRepository.save(permission)).thenReturn(permission);

        // Act
        Permission updatedPermission = permissionServiceImpl.update(
                1L, "CREATE_USER", "Descripción actualizada");

        // Assert
        assertSame(permission, updatedPermission);
        assertEquals("Descripción actualizada", updatedPermission.getDescription());
        verify(permissionRepository, times(1)).findByName("CREATE_USER");
        verify(permissionRepository, times(1)).save(permission);
    }

    @Test
    void shouldNotUpdatePermissionWithDuplicateName() {
        // Arrange
        Permission anotherPermission = Permission.builder()
                .id(2L)
                .name("UPDATE_USER")
                .build();
        when(permissionRepository.findById(1L)).thenReturn(Optional.of(permission));
        when(permissionRepository.findByName("UPDATE_USER")).thenReturn(Optional.of(anotherPermission));

        // Act and Assert
        assertThrows(ConflictException.class,
                () -> permissionServiceImpl.update(1L, "UPDATE_USER", "Descripción"));
        verify(permissionRepository, never()).save(any(Permission.class));
    }

    @Test
    void shouldNotUpdatePermissionWithNullName() {
        // Arrange
        when(permissionRepository.findById(1L)).thenReturn(Optional.of(permission));

        // Act and Assert
        assertThrows(ValidationException.class,
                () -> permissionServiceImpl.update(1L, null, "Descripción"));
        verify(permissionRepository, never()).save(any(Permission.class));
    }

    @Test
    void shouldDeletePermissionWithoutAssignedRoles() {
        // Arrange
        when(permissionRepository.findById(1L)).thenReturn(Optional.of(permission));

        // Act
        permissionServiceImpl.delete(1L);

        // Assert
        verify(permissionRepository, times(1)).findById(1L);
        verify(permissionRepository, times(1)).delete(permission);
    }

    @Test
    void shouldFindAllPermissionsThroughCrudInterface() {
        List<Permission> permissions = List.of(permission);
        when(permissionRepository.findAll()).thenReturn(permissions);

        assertSame(permissions, permissionServiceImpl.findAll());

        verify(permissionRepository).findAll();
    }

    @Test
    void shouldFindPermissionByIdThroughCrudInterface() {
        when(permissionRepository.findById(1L)).thenReturn(Optional.of(permission));

        assertSame(permission, permissionServiceImpl.findById(1L));

        verify(permissionRepository).findById(1L);
    }

    @Test
    void shouldRejectMissingPermissionThroughCrudInterface() {
        when(permissionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> permissionServiceImpl.findById(99L));

        verify(permissionRepository).findById(99L);
    }

    @Test
    void shouldNotDeletePermissionWithAssignedRoles() {
        // Arrange
        Role role = Role.builder()
                .id(10L)
                .name("ADMIN")
                .permissions(Set.of(permission))
                .build();
        permission.setRoles(Set.of(role));
        when(permissionRepository.findById(1L)).thenReturn(Optional.of(permission));

        // Act and Assert
        assertThrows(ConflictException.class,
                () -> permissionServiceImpl.delete(1L));
        verify(permissionRepository, never()).delete(any(Permission.class));
    }
}
