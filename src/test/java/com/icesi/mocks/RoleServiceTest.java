package com.icesi.mocks;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.repository.IPermissionRepository;
import com.icesi.repository.IRoleRepository;
import com.icesi.service.impl.RoleServiceImpl;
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
public class RoleServiceTest {

    @Mock
    private IRoleRepository roleRepository;

    @Mock
    private IPermissionRepository permissionRepository;

    @InjectMocks
    private RoleServiceImpl roleServiceImpl;

    private Permission readPermission;
    private Permission writePermission;
    private Role adminRole;

    @BeforeEach
    void setUp() {
        readPermission = permission(1L, "READ");
        writePermission = permission(2L, "WRITE");
        adminRole = Role.builder()
                .id(1L)
                .name("Admin")
                .permissions(Set.of(readPermission, writePermission))
                .build();
    }

    @Test
    void shouldReturnAllRoles() {
        // Arrange
        List<Role> roles = List.of(
            adminRole,
                Role.builder().id(2L).name("User").build()
        );
        when(roleRepository.findAll()).thenReturn(roles);

        // Act
        List<Role> foundRoles = roleServiceImpl.getAll();

        // Assert
        assertNotNull(foundRoles);
        assertEquals(roles, foundRoles);
        verify(roleRepository, times(1)).findAll();
    }

    @Test
    void shouldCreateRoleWhereAllDataIsValid() {
        // Arrange
        when(roleRepository.findByName("Admin")).thenReturn(Optional.empty());
        when(permissionRepository.findAllById(Set.of(1L))).thenReturn(List.of(readPermission));
        when(roleRepository.save(any(Role.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        Role savedRole = roleServiceImpl.create(" Admin ", Set.of(1L));

        // Assert
        assertNotNull(savedRole);
        assertEquals("Admin", savedRole.getName());
        assertEquals(Set.of(readPermission), savedRole.getPermissions());
        verify(roleRepository, times(1)).findByName("Admin");
        verify(permissionRepository, times(1)).findAllById(Set.of(1L));
        verify(roleRepository, times(1)).save(savedRole);
    }

    @Test
    void shouldNotCreateRoleWithoutPermissions() {
        // Arrange
        when(roleRepository.findByName("Admin")).thenReturn(Optional.empty());

        // Act and Assert
        assertThrows(ValidationException.class,
                () -> roleServiceImpl.create("Admin", Set.of()));
        verify(roleRepository, times(1)).findByName("Admin");
        verifyNoInteractions(permissionRepository);
    }

    @Test
    void shouldNotCreateRoleWithDuplicateName() {
        // Arrange
        when(roleRepository.findByName("Admin")).thenReturn(Optional.of(adminRole));

        // Act and Assert
        assertThrows(ConflictException.class,
                () -> roleServiceImpl.create("Admin", Set.of(1L)));
        verify(roleRepository, times(1)).findByName("Admin");
        verifyNoInteractions(permissionRepository);
    }

    @Test
    void shouldReturnRoleById() {
        // Arrange
        when(roleRepository.findById(1L)).thenReturn(Optional.of(adminRole));

        // Act
        Role foundRole = roleServiceImpl.getById(adminRole.getId());

        // Assert
        assertSame(adminRole, foundRole);
        verify(roleRepository, times(1)).findById(1L);
    }

    @Test
    void shouldThrowWhenRoleIdDoesNotExist() {
        // Arrange
        when(roleRepository.findById(99L)).thenReturn(Optional.empty());

        // Act and Assert
        assertThrows(EntityNotFoundException.class,
                () -> roleServiceImpl.getById(99L));
        verify(roleRepository, times(1)).findById(99L);
    }

    @Test
    void shouldReturnRoleByName() {
        // Arrange
        when(roleRepository.findByName("Admin")).thenReturn(Optional.of(adminRole));

        // Act
        Role foundRole = roleServiceImpl.getByName(" Admin ");

        // Assert
        assertSame(adminRole, foundRole);
        verify(roleRepository, times(1)).findByName("Admin");
    }

    @Test
    void shouldThrowWhenRoleNameDoesNotExist() {
        // Arrange
        when(roleRepository.findByName("Unknown")).thenReturn(Optional.empty());

        // Act and Assert
        assertThrows(EntityNotFoundException.class,
                () -> roleServiceImpl.getByName("Unknown"));
        verify(roleRepository, times(1)).findByName("Unknown");
    }

    @Test
    void shouldRejectNullRoleName() {
        // Arrange

        // Act and Assert
        assertThrows(ValidationException.class,
                () -> roleServiceImpl.create(null, Set.of(1L)));
        verifyNoInteractions(roleRepository, permissionRepository);
    }

    @Test
    void shouldRejectBlankRoleName() {
        // Arrange

        // Act and Assert
        assertThrows(ValidationException.class,
                () -> roleServiceImpl.create("   ", Set.of(1L)));
        verifyNoInteractions(roleRepository, permissionRepository);
    }

    @Test
    void shouldUpdateRoleWhereAllDataIsValid() {
        // Arrange
        Role role = Role.builder()
                .id(1L)
                .name("Old name")
                .build();
        when(roleRepository.findById(1L)).thenReturn(Optional.of(role));
        when(roleRepository.findByName("Admin")).thenReturn(Optional.empty());
        when(permissionRepository.findAllById(Set.of(2L))).thenReturn(List.of(writePermission));
        when(roleRepository.save(role)).thenReturn(role);

        // Act
        Role updatedRole = roleServiceImpl.update(1L, "Admin", Set.of(2L));

        // Assert
        assertNotNull(updatedRole);
        assertSame(role, updatedRole);
        assertEquals("Admin", updatedRole.getName());
        assertEquals(Set.of(writePermission), updatedRole.getPermissions());
        verify(roleRepository, times(1)).findById(1L);
        verify(roleRepository, times(1)).findByName("Admin");
        verify(permissionRepository, times(1)).findAllById(Set.of(2L));
        verify(roleRepository, times(1)).save(role);
    }

    @Test
    void shouldAllowUpdatingRoleWithItsCurrentName() {
        // Arrange
        when(roleRepository.findById(1L)).thenReturn(Optional.of(adminRole));
        when(roleRepository.findByName("Admin")).thenReturn(Optional.of(adminRole));
        when(permissionRepository.findAllById(Set.of(1L, 2L)))
                .thenReturn(List.of(readPermission, writePermission));
        when(roleRepository.save(adminRole)).thenReturn(adminRole);

        // Act
        Role updatedRole = roleServiceImpl.update(1L, "Admin", Set.of(1L, 2L));

        // Assert
        assertSame(adminRole, updatedRole);
        assertEquals("Admin", updatedRole.getName());
        verify(roleRepository, times(1)).findById(1L);
        verify(roleRepository, times(1)).findByName("Admin");
        verify(permissionRepository, times(1)).findAllById(Set.of(1L, 2L));
        verify(roleRepository, times(1)).save(adminRole);
    }

    @Test
    void shouldDeleteRole() {
        // Arrange
        when(roleRepository.findById(1L)).thenReturn(Optional.of(adminRole));

        // Act
        roleServiceImpl.delete(1L);

        // Assert
        verify(roleRepository, times(1)).findById(1L);
        verify(roleRepository, times(1)).delete(adminRole);
    }

    @Test
    void shouldNotDeleteRoleWithAssignedAccessAccounts() {
        // Arrange
        AccessAccount account = AccessAccount.builder().id(1L).build();
        Role role = Role.builder()
                .id(1L)
                .name("Admin")
                .accessAccounts(Set.of(account))
                .build();
        when(roleRepository.findById(1L)).thenReturn(Optional.of(role));

        // Act and Assert
        assertThrows(ConflictException.class, () -> roleServiceImpl.delete(1L));
        verify(roleRepository, times(1)).findById(1L);
        verify(roleRepository, never()).delete(any());
    }

    @Test
    void shouldNotCreateRoleWithInexistentPermission() {
        // Arrange
        when(roleRepository.findByName("Admin")).thenReturn(Optional.empty());
        when(permissionRepository.findAllById(Set.of(99L))).thenReturn(List.of());

        // Act and Assert
        assertThrows(EntityNotFoundException.class,
                () -> roleServiceImpl.create("Admin", Set.of(99L)));
        verify(roleRepository, times(1)).findByName("Admin");
        verify(permissionRepository, times(1)).findAllById(Set.of(99L));
    }

    @Test
    void shouldNotCreateRoleWithNullPermissions() {
        // Arrange
        when(roleRepository.findByName("Admin")).thenReturn(Optional.empty());

        // Act and Assert
        assertThrows(ValidationException.class,
                () -> roleServiceImpl.create("Admin", null));
        verify(roleRepository, times(1)).findByName("Admin");
        verifyNoInteractions(permissionRepository);
    }

    @Test
    void shouldAssignPermissionToRole() {
        // Arrange
        Permission auditPermission = permission(3L, "AUDIT");
        when(roleRepository.findById(1L)).thenReturn(Optional.of(adminRole));
        when(permissionRepository.findById(3L)).thenReturn(Optional.of(auditPermission));
        when(roleRepository.save(adminRole)).thenReturn(adminRole);

        // Act
        Role updatedRole = roleServiceImpl.assignPermission(1L, 3L);

        // Assert
        assertEquals(Set.of(readPermission, writePermission, auditPermission), updatedRole.getPermissions());
        verify(roleRepository, times(1)).save(adminRole);
    }

    @Test
    void shouldNotAssignInexistentPermission() {
        // Arrange
        when(roleRepository.findById(1L)).thenReturn(Optional.of(adminRole));
        when(permissionRepository.findById(99L)).thenReturn(Optional.empty());

        // Act and Assert
        assertThrows(EntityNotFoundException.class, () -> roleServiceImpl.assignPermission(1L, 99L));
        verify(roleRepository, never()).save(any());
    }

    @Test
    void shouldNotAssignPermissionToInexistentRole() {
        // Arrange
        when(roleRepository.findById(99L)).thenReturn(Optional.empty());

        // Act and Assert
        assertThrows(EntityNotFoundException.class, () -> roleServiceImpl.assignPermission(99L, 1L));
        verifyNoInteractions(permissionRepository);
        verify(roleRepository, never()).save(any());
    }

    @Test
    void shouldRemovePermissionFromRole() {
        // Arrange
        when(roleRepository.findById(1L)).thenReturn(Optional.of(adminRole));
        when(roleRepository.save(adminRole)).thenReturn(adminRole);

        // Act
        Role updatedRole = roleServiceImpl.removePermission(1L, 2L);

        // Assert
        assertEquals(Set.of(readPermission), updatedRole.getPermissions());
        verify(roleRepository, times(1)).save(adminRole);
    }

    @Test
    void shouldNotRemoveLastPermissionOfRole() {
        // Arrange
        Role role = Role.builder()
                .id(3L)
                .name("Auditor")
                .permissions(Set.of(readPermission))
                .build();
        when(roleRepository.findById(3L)).thenReturn(Optional.of(role));

        // Act and Assert
        assertThrows(ValidationException.class, () -> roleServiceImpl.removePermission(3L, 1L));
        assertEquals(Set.of(readPermission), role.getPermissions());
        verify(roleRepository, never()).save(any());
    }

    @Test
    void shouldNotRenameSystemRole() {
        // Arrange
        Role systemRole = Role.builder().id(1L).name("ADMIN").permissions(Set.of(readPermission)).build();
        when(roleRepository.findById(1L)).thenReturn(Optional.of(systemRole));

        // Act and Assert
        ValidationException ex = assertThrows(ValidationException.class,
                () -> roleServiceImpl.update(1L, "SUPERADMIN", Set.of(1L)));
        assertEquals("El rol del sistema ADMIN no se puede renombrar.", ex.getMessage());
        verify(roleRepository, never()).save(any());
    }

    @Test
    void shouldAllowChangingPermissionsOfSystemRole() {
        // Arrange
        Role systemRole = Role.builder().id(1L).name("ADMIN").permissions(Set.of(readPermission)).build();
        when(roleRepository.findById(1L)).thenReturn(Optional.of(systemRole));
        when(roleRepository.findByName("ADMIN")).thenReturn(Optional.of(systemRole));
        when(permissionRepository.findAllById(Set.of(1L, 2L))).thenReturn(List.of(readPermission, writePermission));
        when(roleRepository.save(systemRole)).thenReturn(systemRole);

        // Act
        Role updatedRole = roleServiceImpl.update(1L, "ADMIN", Set.of(1L, 2L));

        // Assert
        assertEquals("ADMIN", updatedRole.getName());
        assertEquals(Set.of(readPermission, writePermission), updatedRole.getPermissions());
    }

    @Test
    void shouldNotDeleteSystemRole() {
        // Arrange
        Role systemRole = Role.builder().id(2L).name("USER").build();
        when(roleRepository.findById(2L)).thenReturn(Optional.of(systemRole));

        // Act and Assert
        ValidationException ex = assertThrows(ValidationException.class, () -> roleServiceImpl.delete(2L));
        assertEquals("El rol del sistema USER no se puede eliminar.", ex.getMessage());
        verify(roleRepository, never()).delete(any());
    }

    @Test
    void shouldFindAllRolesThroughCrudInterface() {
        List<Role> roles = List.of(adminRole);
        when(roleRepository.findAll()).thenReturn(roles);

        assertSame(roles, roleServiceImpl.findAll());

        verify(roleRepository).findAll();
    }

    @Test
    void shouldFindRoleByIdThroughCrudInterface() {
        when(roleRepository.findById(1L)).thenReturn(Optional.of(adminRole));

        assertSame(adminRole, roleServiceImpl.findById(1L));

        verify(roleRepository).findById(1L);
    }

    @Test
    void shouldRejectMissingRoleThroughCrudInterface() {
        when(roleRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> roleServiceImpl.findById(99L));

        verify(roleRepository).findById(99L);
    }

    @Test
    void shouldKeepPermissionsWhenRemovingUnassignedPermission() {
        when(roleRepository.findById(1L)).thenReturn(Optional.of(adminRole));
        when(roleRepository.save(adminRole)).thenReturn(adminRole);

        Role updatedRole = roleServiceImpl.removePermission(1L, 99L);

        assertSame(adminRole, updatedRole);
        assertEquals(Set.of(readPermission, writePermission), updatedRole.getPermissions());
        verify(roleRepository).save(adminRole);
        verifyNoInteractions(permissionRepository);
    }

    private Permission permission(Long id, String name) {
        return Permission.builder()
                .id(id)
                .name(name)
                .build();
    }
}
