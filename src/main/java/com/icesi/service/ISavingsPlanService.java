package com.icesi.service;
import com.icesi.model.SavingsPlan;
import com.icesi.service.result.PlanProgress;
import java.util.List;
public interface ISavingsPlanService {
    List<SavingsPlan> findAll(Long accessAccountId);
    SavingsPlan findById(Long accessAccountId, Long planId);
    SavingsPlan create(Long accessAccountId, SavingsPlan plan);
    SavingsPlan update(Long accessAccountId, Long planId, SavingsPlan changes);
    void delete(Long accessAccountId, Long planId);
    PlanProgress getProgress(Long accessAccountId, Long planId);
    SavingsPlan close(Long accessAccountId, Long planId);
    SavingsPlan archive(Long accessAccountId, Long planId);
}
