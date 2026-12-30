package com.bavis.budgetapp.services;

import com.bavis.budgetapp.constants.TemporalConstants;
import com.bavis.budgetapp.dao.MonthlyCategoryPerformanceRepository;
import com.bavis.budgetapp.entity.Category;
import com.bavis.budgetapp.entity.CategoryVt;
import com.bavis.budgetapp.entity.CategoryType;
import com.bavis.budgetapp.entity.Transaction;
import com.bavis.budgetapp.entity.User;
import com.bavis.budgetapp.entity.analysis.MerchantAnalysis;
import com.bavis.budgetapp.entity.analysis.MonthlyCategoryPerformance;
import com.bavis.budgetapp.model.MonthYear;
import com.bavis.budgetapp.service.EffectivityService;
import com.bavis.budgetapp.service.TransactionService;
import com.bavis.budgetapp.service.UserService;
import com.bavis.budgetapp.service.impl.MonthlyCategoryPerformanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.MockitoJUnitRunner;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@RunWith(MockitoJUnitRunner.class)
@ActiveProfiles(profiles = "test")
public class MonthlyCategoryPerformanceServiceTests {

    @Mock
    private MonthlyCategoryPerformanceRepository repository;

    @Mock
    private TransactionService transactionServiceMock;

    @Mock
    private UserService userService;

    @Spy
    private EffectivityService effectivityService = new EffectivityService();

    @InjectMocks
    @Spy
    private MonthlyCategoryPerformanceServiceImpl categoryPerformanceService;

    @Captor
    private ArgumentCaptor<List<MonthlyCategoryPerformance>> argumentCaptor;

    private List<Category> categories;
    private MonthYear monthYear;
    private Long userId;
    private Map<Long, MonthlyCategoryPerformance> map;

    @BeforeEach
    void setup() {
        categories = getCategories();
        monthYear = MonthYear.builder()
                .month("MARCH")
                .year(2024)
                .build();
        userId = 3L;
        map = new HashMap<>();
    }

    @Test
    void testGenerateMonthlyCategoryPerformances_handlesZeroOrLess_allocations() {
        // arrange
        Category zeroAllocation = getCategoryWithBudget(1L, 0.0);
        Category negativeAllocation = getCategoryWithBudget(2L, -50.0);
        Transaction transaction = getMarchTransaction(600.0);

        // mocks
        when(transactionServiceMock.fetchCategoryTransactions(any(Long.class), any())).thenReturn(List.of(transaction));

        // act
        categoryPerformanceService.generateMonthlyCategoryPerformances(userId, monthYear, List.of(zeroAllocation, negativeAllocation));

        // assert - no budget means no utilization, but the actual spending is still reported
        List<MonthlyCategoryPerformance> actualPerformances = getSavedPerformances();
        assertEquals(2, actualPerformances.size());
        assertEquals(0.0, actualPerformances.get(0).getTotalAmountAllocated());
        assertEquals(-50.0, actualPerformances.get(1).getTotalAmountAllocated());
        for (MonthlyCategoryPerformance actual : actualPerformances) {
            assertEquals(0.0, actual.getCategoryPercentUtilization());
            assertEquals(600.0, actual.getTotalSpend());
            assertEquals(1, actual.getTransactionCount());
            assertEquals(1, actual.getTopMerchants().size());
        }
    }

    @Test
    void testGenerateMonthlyCategoryPerformances_zeroAllocation_withoutSpending() {
        when(transactionServiceMock.fetchCategoryTransactions(any(Long.class), any())).thenReturn(Collections.emptyList());

        categoryPerformanceService.generateMonthlyCategoryPerformances(userId, monthYear, List.of(getCategoryWithBudget(1L, 0.0)));

        List<MonthlyCategoryPerformance> actualPerformances = getSavedPerformances();
        assertEquals(1, actualPerformances.size());
        assertEquals(0.0, actualPerformances.get(0).getCategoryPercentUtilization());
        assertEquals(0.0, actualPerformances.get(0).getTotalSpend());
        assertEquals(0, actualPerformances.get(0).getTransactionCount());
    }

    @Test
    void testGenerateMonthlyCategoryPerformances_zeroAllocation_doesNotAffectOtherCategories() {
        Transaction transaction = getMarchTransaction(50.0);
        when(transactionServiceMock.fetchCategoryTransactions(any(Long.class), any())).thenReturn(List.of(transaction));

        categoryPerformanceService.generateMonthlyCategoryPerformances(userId, monthYear,
                List.of(getCategoryWithBudget(1L, 0.0), getCategoryWithBudget(2L, 200.0)));

        List<MonthlyCategoryPerformance> actualPerformances = getSavedPerformances();
        assertEquals(2, actualPerformances.size());
        assertEquals(0.0, actualPerformances.get(0).getCategoryPercentUtilization());
        assertEquals(0.25, actualPerformances.get(1).getCategoryPercentUtilization());
    }

    @Test
    void testGenerateMonthlyCategoryPerformances_savesExpectedPerformances() {
        // arrange
        MonthlyCategoryPerformance expectedPerformance = MonthlyCategoryPerformance.builder()
                .categoryTypeId(1L)
                .categoryId(1L)
                .categoryPercentUtilization(Math.round((600 / 200) * 100.0) / 100.0)
                .totalAmountAllocated(200.0)
                .totalSpend(600.0)
                .monthYear(monthYear)
                .transactionCount(1)
                .topMerchants(getMerchantAnalysis())
                .userId(userId)
                .build();

        // mocks
        when(categoryPerformanceService.getTotalSpend(anyList())).thenReturn(600.00);
        when(categoryPerformanceService.getCategoryTransactions(monthYear, 1L)).thenReturn(getTransactions());
        when(categoryPerformanceService.getTopThreeMerchants(anyList())).thenReturn(getMerchantAnalysis());
        when(repository.saveAll(anyList())).thenReturn(Collections.emptyList());

        // act
        categoryPerformanceService.generateMonthlyCategoryPerformances(userId, monthYear, categories);

        // assert
        verify(repository, times(1)).saveAll(argumentCaptor.capture());
        List<MonthlyCategoryPerformance> actualPerformances = argumentCaptor.getValue();

        assertEquals(1, actualPerformances.size());
        assertEquals(expectedPerformance, actualPerformances.get(0));
    }

    @Test
    void testGenerateMonthlyCategoryPerformances_skipsSaving_whenNoPerformances_generated() {
        categoryPerformanceService.generateMonthlyCategoryPerformances(userId, monthYear, Collections.emptyList());
        verify(repository, never()).saveAll(anyList());
    }

    @Test
    void testGenerateMonthlyCategoryPerformances_callsExpectedFunctions() {
        // mocks
        when(categoryPerformanceService.getTotalSpend(anyList())).thenReturn(600.00);
        when(categoryPerformanceService.getCategoryTransactions(monthYear, 1L)).thenReturn(getTransactions());
        when(categoryPerformanceService.getTopThreeMerchants(anyList())).thenReturn(getMerchantAnalysis());
        when(repository.saveAll(anyList())).thenReturn(Collections.emptyList());

        // act
        categoryPerformanceService.generateMonthlyCategoryPerformances(userId, monthYear, categories);

        // verify
        verify(categoryPerformanceService, times(1)).getCategoryTransactions(any(MonthYear.class), any(Long.class));
        verify(categoryPerformanceService, times(1)).getTotalSpend(anyList());
        verify(categoryPerformanceService, times(1)).getTopThreeMerchants(anyList());
    }

    @Test
    void testGetTopThreeMerchants_returnsTopThreeMerchants() {

        // arrange
        MerchantAnalysis priority1 = MerchantAnalysis.builder()
                .merchantName("Sephora")
                .transactionCount(1)
                .totalSpent(90.0)
                .merchantRank(1)
                .avgTransactionAmount(90.0)
                .build();

        MerchantAnalysis priority2 = MerchantAnalysis.builder()
                .merchantName("Dicks")
                .transactionCount(2)
                .totalSpent(60.0)
                .merchantRank(2)
                .avgTransactionAmount(30.0)
                .build();

        MerchantAnalysis priority3 = MerchantAnalysis.builder()
                .merchantName("Dell")
                .transactionCount(2)
                .totalSpent(30.0)
                .merchantRank(3)
                .avgTransactionAmount(15.0)
                .build();

        List<MerchantAnalysis> merchantAnalyses = categoryPerformanceService.getTopThreeMerchants(getTopThreeMerchantTransactions());

        assertEquals(3, merchantAnalyses.size());
        assertEquals(priority1, merchantAnalyses.get(0));
        assertEquals(priority2, merchantAnalyses.get(1));
        assertEquals(priority3, merchantAnalyses.get(2));
    }

    @Test
    void testGetTopThreeMerchants_usesNameField_whenNoMerchant() {
        Transaction testTransaction = Transaction.builder()
                .transactionId("1")
                .amount(400.0)
                .name("My Test")
                .build();

        List<MerchantAnalysis> merchantAnalyses = categoryPerformanceService.getTopThreeMerchants(Collections.singletonList(testTransaction));

        assertEquals(1, merchantAnalyses.size());
        assertEquals(merchantAnalyses.get(0).getMerchantName(), "My Test");
    }

    @Test
    void testGetTotalSpend_returnsExpectedAmount() {
        assertEquals(190.0, categoryPerformanceService.getTotalSpend(getTopThreeMerchantTransactions()));
    }

    @Test
    void testGetCategoryTransactions_filtersNonActiveTransactions() {
        LocalDate now = LocalDate.now();
        long categoryId = 1L;
        MonthYear currentMonthYear = MonthYear.builder()
                .month(now.getMonth().name())
                .year(now.getYear())
                .build();

        Transaction activeTransaction = Transaction.builder()
                .amount(400.0)
                .date(now)
                .build();

        Transaction nonActiveTransaction = Transaction.builder()
                .amount(400.0)
                .date(now.minusMonths(1))
                .build();

        when(transactionServiceMock.fetchCategoryTransactions(eq(categoryId), any())).thenReturn(List.of(activeTransaction, nonActiveTransaction));

        List<Transaction> actualTransactions = categoryPerformanceService.getCategoryTransactions(currentMonthYear, categoryId);

        assertEquals(1, actualTransactions.size());
        assertEquals(activeTransaction, actualTransactions.get(0));
    }

    @Test
    void testGetCategoryTransactions_pastMonth_looksUpTransactionsAsOfToday() {
        // a past month's Transactions may have been synced after that month ended, so they must not be looked up as of month end
        LocalDate lastMonth = LocalDate.now().minusMonths(1);
        long categoryId = 1L;
        MonthYear pastMonthYear = MonthYear.builder()
                .month(lastMonth.getMonth().name())
                .year(lastMonth.getYear())
                .build();

        Transaction lateSyncedTransaction = Transaction.builder()
                .amount(5.65)
                .date(lastMonth)
                .startDate(LocalDate.now())
                .build();

        when(transactionServiceMock.fetchCategoryTransactions(eq(categoryId), eq(LocalDate.now()))).thenReturn(List.of(lateSyncedTransaction));

        List<Transaction> actualTransactions = categoryPerformanceService.getCategoryTransactions(pastMonthYear, categoryId);

        assertEquals(List.of(lateSyncedTransaction), actualTransactions);
        verify(transactionServiceMock).fetchCategoryTransactions(categoryId, LocalDate.now());
    }

    @Test
    void testGetCategoryTransactions_handlesNullTransactions() {

        when(transactionServiceMock.fetchCategoryTransactions(any(Long.class), any())).thenReturn(null);

        List<Transaction> actualTransactions = categoryPerformanceService.getCategoryTransactions(monthYear, 1L);
        assertEquals(Collections.emptyList(), actualTransactions);
    }

    @Test
    void testDeleteMonthlyCategoryPerformances_DeletesWhenExisting() {
        MonthlyCategoryPerformance existingPerformance = MonthlyCategoryPerformance.builder()
                .categoryPerformanceId(100L)
                .userId(userId)
                .monthYear(monthYear)
                .build();

        when(repository.findByUserIdAndMonthYear(userId, monthYear)).thenReturn(List.of(existingPerformance));

        categoryPerformanceService.deleteMonthlyCategoryPerformances(userId, monthYear);

        verify(repository, times(1)).deleteAll(List.of(existingPerformance));
        verify(repository, times(1)).flush();
    }


    private List<MonthlyCategoryPerformance> getSavedPerformances() {
        verify(repository, times(1)).saveAll(argumentCaptor.capture());
        return argumentCaptor.getValue();
    }

    private Transaction getMarchTransaction(double amount) {
        return Transaction.builder()
                .merchantName("Dunkin'")
                .amount(amount)
                .date(LocalDate.of(2024, 3, 20))
                .build();
    }

    private Category getCategoryWithBudget(Long categoryId, double budgetAmount) {
        Category category = Category.builder()
                .categoryId(categoryId)
                .validTimes(new ArrayList<>())
                .build();
        category.getValidTimes().add(CategoryVt.builder()
                .category(category)
                .categoryType(new CategoryType())
                .budgetAmount(budgetAmount)
                .startDate(TemporalConstants.BEGINNING_OF_TIME)
                .endDate(TemporalConstants.END_OF_TIME)
                .build());
        return category;
    }

    private List<Category> getCategories() {
        CategoryType categoryType = CategoryType.builder()
                .categoryTypeId(1L)
                .build();

        Category category1 = Category.builder()
                .categoryId(1L)
                .validTimes(new ArrayList<>())
                .build();

        CategoryVt vt1 = CategoryVt.builder()
                .category(category1)
                .categoryType(categoryType)
                .budgetAmount(200.00)
                .startDate(TemporalConstants.BEGINNING_OF_TIME)
                .endDate(TemporalConstants.END_OF_TIME)
                .build();

        category1.getValidTimes().add(vt1);

        return List.of(category1);
    }

    private List<Transaction> getTransactions() {
        Transaction transaction1 = Transaction.builder()
                .transactionId("123")
                .amount(200.0)
                .build();

        return List.of(transaction1);
    }

    private List<MerchantAnalysis> getMerchantAnalysis() {
        MerchantAnalysis merchantAnalysis1 = MerchantAnalysis.builder()
                .merchantRank(1)
                .merchantName("Dunkin'")
                .totalSpent(100.00)
                .transactionCount(4)
                .avgTransactionAmount(25.00)
                .build();

        MerchantAnalysis merchantAnalysis2 = MerchantAnalysis.builder()
                .merchantRank(2)
                .merchantName("Dicks")
                .totalSpent(200.00)
                .transactionCount(4)
                .avgTransactionAmount(25.00)
                .build();

        MerchantAnalysis merchantAnalysis3 = MerchantAnalysis.builder()
                .merchantRank(3)
                .merchantName("Yoga")
                .totalSpent(100.00)
                .transactionCount(4)
                .avgTransactionAmount(25.00)
                .build();

        return List.of(merchantAnalysis1, merchantAnalysis2, merchantAnalysis3);
    }

    private List<Transaction> getTopThreeMerchantTransactions() {
        // Dicks --> $60 in total
        Transaction t1 = Transaction.builder()
                .transactionId("1")
                .merchantName("Dicks")
                .amount(20.0)
                .build();

        Transaction t2 = Transaction.builder()
                .transactionId("2")
                .merchantName("Dicks")
                .amount(40.0)
                .build();

        // Sephora --> $90 in total
        Transaction t3 = Transaction.builder()
                .transactionId("3")
                .merchantName("Sephora")
                .amount(90.0)
                .build();

        // Dell --> $30 in total
        Transaction t4 = Transaction.builder()
                .transactionId("4")
                .merchantName("Dell")
                .amount(15.0)
                .build();

        Transaction t5 = Transaction.builder()
                .transactionId("5")
                .merchantName("Dell")
                .amount(15.0)
                .build();

        // CVS --> $ 10 in total (should be filtered out)
        Transaction t6 = Transaction.builder()
                .transactionId("6")
                .merchantName("CVS")
                .amount(10.0)
                .build();

        return List.of(t1, t2, t3, t4, t5, t6);
    }

    @Test
    void testGetPerformances_OnlyReturnsAuthenticatedUsersPerformances() {
        // Arrange - request contains a CategoryType ID that (hypothetically) belongs to another user
        List<Long> requestedCategoryTypeIds = List.of(1L, 2L);
        List<MonthlyCategoryPerformance> expected = List.of(MonthlyCategoryPerformance.builder().userId(10L).build());
        when(userService.getCurrentAuthUser()).thenReturn(User.builder().userId(10L).build());
        when(repository.findByUserIdAndCategoryTypeIdInAndMonthYear(10L, requestedCategoryTypeIds, monthYear)).thenReturn(expected);

        // Act
        List<MonthlyCategoryPerformance> actual = categoryPerformanceService.getPerformances(requestedCategoryTypeIds, monthYear);

        // Assert - query is always constrained to the authenticated user's own rows
        assertEquals(expected, actual);
        verify(repository, never()).findByCategoryTypeIdInAndMonthYear(any(), any());
    }

    @Test
    void testGetPerformances_SingleCategoryType_IsScopedToAuthenticatedUser() {
        when(userService.getCurrentAuthUser()).thenReturn(User.builder().userId(10L).build());
        when(repository.findByUserIdAndCategoryTypeIdInAndMonthYear(10L, List.of(5L), monthYear)).thenReturn(List.of());

        assertEquals(List.of(), categoryPerformanceService.getPerformances(5L, monthYear));
        verify(repository, never()).findByCategoryTypeIdInAndMonthYear(any(), any());
    }
}
