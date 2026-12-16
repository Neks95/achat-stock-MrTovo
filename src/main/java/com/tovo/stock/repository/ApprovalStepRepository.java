package com.tovo.stock.repository;

import com.tovo.stock.entity.ApprovalStep;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalStepRepository extends JpaRepository<ApprovalStep, Integer> {
    java.util.List<ApprovalStep> findByIdDemandeAchatOrderByNiveauAscIdAsc(Integer idDemandeAchat);
    java.util.List<ApprovalStep> findByIdDemandeAchatOrderByDateDecisionAscIdAsc(Integer idDemandeAchat);
}
