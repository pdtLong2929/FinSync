package com.finsync.service;

import com.finsync.dto.BudgetAndSavingsDtos.BudgetResponse;
import com.finsync.dto.BudgetAndSavingsDtos.CreateBudgetRequest;
import com.finsync.dto.BudgetAndSavingsDtos.UpdateBudgetRequest;
import com.finsync.dto.PersonalFinanceDtos.TransactionPageResponse;
import com.finsync.entity.enums.BudgetPeriodType;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.security.SessionPrincipal;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface BudgetService {

    List<BudgetResponse> listBudgets(SessionPrincipal principal,
                                     CurrencyCode currencyCode,
                                     BudgetPeriodType periodType,
                                     LocalDate activeOn,
                                     boolean includeArchived);

    BudgetResponse getBudget(SessionPrincipal principal, UUID budgetId);

    TransactionPageResponse listBudgetTransactions(SessionPrincipal principal, UUID budgetId, int page, int size);

    BudgetResponse createBudget(SessionPrincipal principal, CreateBudgetRequest request);

    BudgetResponse updateBudget(SessionPrincipal principal, UUID budgetId, UpdateBudgetRequest request);

    BudgetResponse archiveBudget(SessionPrincipal principal, UUID budgetId);

    BudgetResponse unarchiveBudget(SessionPrincipal principal, UUID budgetId);
}
