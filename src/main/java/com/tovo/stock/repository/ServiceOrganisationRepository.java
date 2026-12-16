package com.tovo.stock.repository;

import com.tovo.stock.entity.ServiceOrganisation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceOrganisationRepository extends JpaRepository<ServiceOrganisation, Integer> {
    java.util.List<ServiceOrganisation> findAllByOrderByNomAsc();
    java.util.List<ServiceOrganisation> findByIdDepartementOrderByNomAsc(Integer idDepartement);
}
