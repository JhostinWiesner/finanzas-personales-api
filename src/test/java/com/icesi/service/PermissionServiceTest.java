package com.icesi.service;

import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.repository.IPermissionRepository;
import com.icesi.service.impl.PermissionServiceImpl;

import com.icesi.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PermissionServiceTest {

    @Mock
    private IPermissionRepository permissionRepository;

    @InjectMocks
    private PermissionServiceImpl permissionService;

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
    void testCreatePermission() {
        when(permissionRepository.existsByName("CREATE_USER")).thenReturn(false);
        when(permissionRepository.save(any(Permission.class))).thenReturn(permission);
        Permission created = permissionService.createPermission("CREATE_USER", "Permiso para crear usuarios");
        assertNotNull(created);
        assertEquals("CREATE_USER", created.getName());
        verify(permissionRepository, times(1)).save(any(Permission.class));
    }

    @Test
    void testCreatePermissionDuplicateThrowsException() {
        when(permissionRepository.existsByName("CREATE_USER")).thenReturn(true);

        assertThrows(BadRequestException.class,
                () -> permissionService.createPermission("CREATE_USER", "Permiso para crear usuarios"));
        verify(permissionRepository, never()).save(any(Permission.class));
    }

    @Test
    void testGetPermissionById() {
        when(permissionRepository.findById(1L)).thenReturn(Optional.of(permission));

        Permission found = permissionService.getPermissionById(1L);

        assertNotNull(found);
        assertEquals(1L, found.getId());
        verify(permissionRepository, times(1)).findById(1L);
    }

    @Test
    void testGetAllPermissions() {
        when(permissionRepository.findAll()).thenReturn(List.of(permission));

        List<Permission> permissions = permissionService.getAllPermissions();

        assertFalse(permissions.isEmpty());
        assertEquals(1, permissions.size());
        verify(permissionRepository, times(1)).findAll();
    }

    @Test
    void testUpdatePermission() {
        Permission updatedDetails = Permission.builder()
                .name("UPDATE_USER")
                .description("Permiso para actualizar usuarios")
                .build();

        when(permissionRepository.findById(1L)).thenReturn(Optional.of(permission));
        when(permissionRepository.save(any(Permission.class))).thenReturn(permission);

        Permission updated = permissionService.updatePermission(1L, updatedDetails);

        assertNotNull(updated);
        assertEquals("UPDATE_USER", updated.getName());
        verify(permissionRepository, times(1)).save(permission);
    }

    @Test
void testDeletePermissionWithRolesSuccess() {
    Role role = Role.builder()
            .id(10L)
            .name("ADMIN")
            .permissions(new HashSet<>())
            .build();
            
    role.getPermissions().add(permission);
    permission.getRoles().add(role);
    when(permissionRepository.findById(1L)).thenReturn(Optional.of(permission));
    doNothing().when(permissionRepository).delete(permission);
    permissionService.deletePermission(1L);
    assertFalse(role.getPermissions().contains(permission));
    assertTrue(permission.getRoles().isEmpty());        
    verify(permissionRepository, times(1)).delete(permission);
}

    @Test
    void testGetPermissionByIdNotFound() {
        when(permissionRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> permissionService.getPermissionById(99L));
        verify(permissionRepository, times(1)).findById(99L);
    }
}