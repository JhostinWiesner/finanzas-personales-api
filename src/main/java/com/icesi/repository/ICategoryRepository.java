package com.icesi.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.icesi.model.Category;

public interface ICategoryRepository extends JpaRepository<Category, Long> {

    @Query("""
            SELECT c FROM Category c
            WHERE c.id = :id AND (c.accessAccount IS NULL OR c.accessAccount.id = :accessAccountId)
            """)
    Optional<Category> findVisibleById(@Param("id") Long id, @Param("accessAccountId") Long accessAccountId);

    @Query("""
            SELECT c FROM Category c
            WHERE c.accessAccount IS NULL OR c.accessAccount.id = :accessAccountId
            ORDER BY c.name ASC
            """)
    List<Category> findVisible(@Param("accessAccountId") Long accessAccountId);

    @Query("""
            SELECT c FROM Category c
            WHERE (c.accessAccount IS NULL OR c.accessAccount.id = :accessAccountId) AND c.type = :type
            ORDER BY c.name ASC
            """)
    List<Category> findVisibleByType(@Param("accessAccountId") Long accessAccountId,
                                     @Param("type") Character type);

    boolean existsByAccessAccountIsNullAndNameIgnoreCase(String name);

    boolean existsByAccessAccountIsNullAndNameIgnoreCaseAndIdNot(String name, Long id);

    boolean existsByAccessAccount_IdAndNameIgnoreCase(Long accessAccountId, String name);

    boolean existsByAccessAccount_IdAndNameIgnoreCaseAndIdNot(Long accessAccountId, String name, Long id);
}
