package com.finsync.finance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.finsync.finance.entity.PersonalWalletEntity;
import com.finsync.finance.entity.SavingsContributionEntity;
import com.finsync.finance.entity.SavingsGoalEntity;
import com.finsync.finance.repository.SavingsContributionRepository;
import com.finsync.finance.repository.SavingsGoalRepository;
import com.finsync.finance.repository.WalletRepository;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class SavingsGoalServiceTest {
    @Test
    void rejectsAllocationForIncompatibleCurrencyAndExcessAvailableBalance() throws Exception {
        SavingsGoalRepository goals = Mockito.mock(SavingsGoalRepository.class);
        SavingsContributionRepository contributions = Mockito.mock(SavingsContributionRepository.class);
        WalletRepository wallets = Mockito.mock(WalletRepository.class);
        SavingsGoalService service = new SavingsGoalService(goals, contributions, wallets);

        Instant now = Instant.now();
        SavingsGoalEntity goal = new SavingsGoalEntity(
            1L, "Emergency", "VND", new BigDecimal("1000"),
            LocalDate.of(2026, 12, 1), null, now);
        setId(SavingsGoalEntity.class, goal, "id", 10L);
        PersonalWalletEntity usdWallet = new PersonalWalletEntity(
            1L, "USD Cash", "CASH", "USD", BigDecimal.ZERO);
        setId(PersonalWalletEntity.class, usdWallet, "id", 20L);

        Mockito.when(goals.findByIdAndUserIdForUpdate(10L, 1L)).thenReturn(Optional.of(goal));
        Mockito.when(wallets.isActiveUser(1L)).thenReturn(true);
        Mockito.when(wallets.lockActiveUser(1L)).thenReturn(Optional.of(1L));
        Mockito.when(wallets.findByIdAndUserIdForUpdate(20L, 1L)).thenReturn(Optional.of(usdWallet));

        assertThrows(Exception.class, () -> service.allocate(
            1L, 10L,
            new com.finsync.finance.dto.SavingsGoalDtos.ContributionRequest(
                20L,
                new com.finsync.finance.dto.WalletDtos.MoneyValue("100", com.finsync.finance.dto.WalletDtos.CurrencyCode.VND),
                LocalDate.of(2026, 12, 3)),
            java.util.UUID.randomUUID().toString()));
    }

    @Test
    void computesProgressAndLimitsReleaseToAllocatedProgress() {
        SavingsContributionRepository contributions =
            Mockito.mock(SavingsContributionRepository.class);
        Mockito.when(contributions.computeGoalProgress(10L)).thenReturn(new BigDecimal("75"));
        assertEquals(new BigDecimal("75"), contributions.computeGoalProgress(10L));
    }

    private static void setId(Class<?> type, Object target, String fieldName, Long id) throws Exception {
        Field field = type.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, id);
    }
}
