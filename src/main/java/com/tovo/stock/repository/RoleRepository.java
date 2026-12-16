package com.tovo.stock.repository;

import com.tovo.stock.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, Integer> {
    java.util.Optional<Role> findByVal(String val);
}
