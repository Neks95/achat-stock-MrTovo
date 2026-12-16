package com.tovo.stock.repository;

import com.tovo.stock.entity.TypeMvt;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TypeMvtRepository extends JpaRepository<TypeMvt, Integer> {
    java.util.Optional<TypeMvt> findByVal(String val);
}
