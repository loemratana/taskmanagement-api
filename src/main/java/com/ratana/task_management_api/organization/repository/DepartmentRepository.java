package com.ratana.task_management_api.organization.repository;

import com.ratana.task_management_api.organization.entity.Department;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;


@Repository
public interface DepartmentRepository extends JpaRepository<Department, UUID> {


    @EntityGraph(attributePaths = {"manager"})
    List<Department> findAllByOrderByNameAsc();
    @EntityGraph(attributePaths = {"manager"})
    boolean existsByNameIgnoreCase(String name);
    @EntityGraph(attributePaths = {"manager"})
    Optional<Department> findById(UUID id);

    /** Active departments the user manages (the manager need not be a member). */
    @Query("SELECT d.id FROM Department d WHERE d.manager.id = :managerId AND d.active = true")
    List<UUID> findActiveIdsByManagerId(@Param("managerId") UUID managerId);

}
