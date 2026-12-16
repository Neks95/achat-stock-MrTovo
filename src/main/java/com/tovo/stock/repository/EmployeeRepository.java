package com.tovo.stock.repository;

import com.tovo.stock.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeRepository extends JpaRepository<Employee, Integer> {
    java.util.List<Employee> findAllByOrderByNomAscPrenomAsc();
    boolean existsByEmailIgnoreCase(String email);
}
