package com.miva.domain;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(String name);

    Optional<Role> findByNameIgnoreCase(String name);

    List<Role> findAllByOrderByIdAsc();

    /** Roles that inherit from this one */
    List<Role> findByParentId(Long parentId);
}
