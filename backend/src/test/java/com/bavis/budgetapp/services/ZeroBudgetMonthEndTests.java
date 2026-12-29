package com.bavis.budgetapp.services;

import com.bavis.budgetapp.constants.OverviewType;
import com.bavis.budgetapp.constants.TemporalConstants;
import com.bavis.budgetapp.dao.BudgetPerformanceRepository;
import com.bavis.budgetapp.dao.MonthlyCategoryPerformanceRepository;
import com.bavis.budgetapp.entity.Category;
import com.bavis.budgetapp.entity.CategoryType;
import com.bavis.budgetapp.entity.CategoryTypeVt;
import com.bavis.budgetapp.entity.CategoryVt;
import com.bavis.budgetapp.entity.Transaction;
import com.bavis.budgetapp.entity.User;
import com.bavis.budgetapp.entity.analysis.BudgetPerformance;
import com.bavis.budgetapp.entity.analysis.MonthlyCategoryPerformance;
import com.bavis.budgetapp.model.BudgetOverview;
import com.bavis.budgetapp.model.BudgetPerformanceId;
import com.bavis.budgetapp.model.MonthYear;
import com.bavis.budgetapp.service.CategoryService;
import com.bavis.budgetapp.service.CategoryTypeService;
import com.bavis.budgetapp.service.EffectivityService;
import com.bavis.budgetapp.service.TransactionService;
import com.bavis.budgetapp.service.UserService;
import com.bavis.budgetapp.service.impl.BudgetPerformanceServiceImpl;
import com.bavis.budgetapp.service.impl.MonthlyCategoryPerformanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Month-end summaries when a category, a group or everything has a budget of $0 (or less).
 * Both summary services are real and wired together; repositories and the other services are mocked.
 */
public class ZeroBudgetMonthEndTests {

    private static final double TOLERANCE = 0.000001;
    private static final MonthYear MONTH = new MonthYear("MARCH", 2024);
    private static final LocalDate IN_MONTH = LocalDate.of(2024, 3, 15);

    private final BudgetPerformanceRepository summaryRepository = mock(BudgetPerformanceRepository.class);
    private final MonthlyCategoryPerformanceRepository categoryRepository = mock(MonthlyCategoryPerformanceRepository.class);
    private final UserService userService = mock(UserService.class);
    private final CategoryService categoryService = mock(CategoryService.class);
    private final CategoryTypeService categoryTypeService = mock(CategoryTypeService.class);
    private final TransactionService transactionService = mock(TransactionService.class);

    private final BudgetPerformanceServiceImpl summaryService = new BudgetPerformanceServiceImpl();
    private final MonthlyCategoryPerformanceServiceImpl categorySummaryService = new MonthlyCategoryPerformanceServiceImpl();

    // what the mocks serve
    private final Map<OverviewType, CategoryType> groups = new EnumMap<>(OverviewType.class);
    private final Map<Long, List<Category>> categoriesByUser = new HashMap<>();
    private final Map<Long, List<Transaction>> transactionsByCategory = new HashMap<>();
    private long nextCategoryId = 1;

    // what the services saved
    private final List<BudgetPerformance> savedSummaries = new ArrayList<>();
    private final List<MonthlyCategoryPerformance> savedCategories = new ArrayList<>();

    private final User alex = User.builder().userId(1L).username("alex").build();
    private final User sam = User.builder().userId(2L).username("sam").build();

    @BeforeEach
    void setup() {
        EffectivityService effectivityService = new EffectivityService();
        ReflectionTestUtils.setField(categorySummaryService, "repository", categoryRepository);
        ReflectionTestUtils.setField(categorySummaryService, "userService", userService);
        ReflectionTestUtils.setField(categorySummaryService, "transactionService", transactionService);
        ReflectionTestUtils.setField(categorySummaryService, "effectivityService", effectivityService);
        ReflectionTestUtils.setField(summaryService, "repository", summaryRepository);
        ReflectionTestUtils.setField(summaryService, "userService", userService);
        ReflectionTestUtils.setField(summaryService, "transactionService", transactionService);
        ReflectionTestUtils.setField(summaryService, "categoryService", categoryService);
        ReflectionTestUtils.setField(summaryService, "categoryTypeService", categoryTypeService);
        ReflectionTestUtils.setField(summaryService, "categoryPerformanceService", categorySummaryService);
        ReflectionTestUtils.setField(summaryService, "effectivityService", effectivityService);

        setGroupBudget(OverviewType.NEEDS, 0);
        setGroupBudget(OverviewType.WANTS, 0);
        setGroupBudget(OverviewType.INVESTMENTS, 0);

        when(userService.readAll()).thenReturn(List.of(alex, sam));
        when(userService.isCurrentAuthUser(alex.getUserId())).thenReturn(true);
        when(userService.readById(alex.getUserId())).thenReturn(alex);
        when(categoryService.findAllEntities(any(User.class), any(LocalDate.class))).thenAnswer(call -> {
            User user = call.getArgument(0);
            return categoriesOf(user);
        });
        when(categoryTypeService.findAllEntities(any(User.class), any(LocalDate.class)))
                .thenAnswer(call -> new ArrayList<>(groups.values()));
        when(categoryTypeService.findEntityByName(anyString(), any(User.class), any(LocalDate.class))).thenAnswer(call -> {
            String name = call.getArgument(0);
            return groups.get(OverviewType.valueOf(name));
        });
        when(transactionService.fetchCategoryTransactions(anyLong(), any(LocalDate.class))).thenAnswer(call -> {
            Long categoryId = call.getArgument(0);
            return transactionsByCategory.get(categoryId);
        });

        when(summaryRepository.findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(anyString(), anyInt(), anyLong()))
                .thenAnswer(call -> {
                    Long userId = call.getArgument(2);
                    return savedSummaries.stream().filter(s -> s.getId().getUserId().equals(userId)).findFirst();
                });
        when(summaryRepository.saveAllAndFlush(any())).thenAnswer(call -> {
            List<BudgetPerformance> summaries = call.getArgument(0);
            savedSummaries.addAll(summaries);
            return summaries;
        });
        when(summaryRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        when(categoryRepository.saveAll(any())).thenAnswer(call -> {
            List<MonthlyCategoryPerformance> performances = call.getArgument(0);
            savedCategories.addAll(performances);
            return performances;
        });
    }

    // ---- $0 budgets ----

    @Test
    void job_savesEveryonesSummary_whenOnePersonHasAZeroBudgetCategory() {
        Category gifts = addCategory(alex, OverviewType.WANTS, 0, 25, 15);
        Category rent = addCategory(alex, OverviewType.NEEDS, 1000, 500);
        Category food = addCategory(sam, OverviewType.NEEDS, 400, 100);

        summaryService.runGenerateBudgetPerformanceJob(MONTH);

        assertEquals(List.of(1L, 2L), savedSummaries.stream().map(s -> s.getId().getUserId()).toList());
        assertEquals(3, savedCategories.size());
        assertSavedCategory(gifts, 40, 0);
        assertSavedCategory(rent, 500, 0.5);
        assertSavedCategory(food, 100, 0.25);
        assertOverview(savedSummaries.get(0).getWantsOverview(), 40, 0);
        assertOverview(savedSummaries.get(0).getNeedsOverview(), 500, 0.5);
        // $540 spent of $1,000: spending in the $0 category still counts towards the total
        assertOverview(savedSummaries.get(0).getGeneralOverview(), 540, 0.54);
        assertOverview(savedSummaries.get(1).getNeedsOverview(), 100, 0.25);
    }

    @Test
    void job_runTwice_savesNothingNewTheSecondTime() {
        addCategory(alex, OverviewType.WANTS, 0, 40);
        addCategory(sam, OverviewType.NEEDS, 400, 100);

        summaryService.runGenerateBudgetPerformanceJob(MONTH);
        summaryService.runGenerateBudgetPerformanceJob(MONTH);

        assertEquals(2, savedSummaries.size());
        assertEquals(2, savedCategories.size());
    }

    @Test
    void recalculate_replacesAPastMonth_withAZeroBudgetCategory() {
        BudgetPerformance old = new BudgetPerformance();
        old.setId(new BudgetPerformanceId(MONTH, alex.getUserId()));
        savedSummaries.add(old);
        Category gifts = addCategory(alex, OverviewType.WANTS, 0, 40);
        Category rent = addCategory(alex, OverviewType.NEEDS, 1000, 500);

        BudgetPerformance recalculated = summaryService.recalculateUserBudgetPerformance(alex.getUserId(), MONTH);

        verify(summaryRepository).delete(old);
        verify(summaryRepository).saveAndFlush(recalculated);
        assertOverview(recalculated.getWantsOverview(), 40, 0);
        assertOverview(recalculated.getNeedsOverview(), 500, 0.5);
        assertSavedCategory(gifts, 40, 0);
        assertSavedCategory(rent, 500, 0.5);
    }

    /** No spending, spending, a refund, and the same for a negative budget; then the smallest budget above $0. */
    @ParameterizedTest(name = "budget {0}, spent {1} -> used {2}")
    @CsvSource({
            "0, 0, 0", "0, 120, 0", "0, -20, 0",
            "-50, 0, 0", "-50, 120, 0", "-50, -20, 0", "-0.01, 120, 0",
            "0.01, 0.02, 2"
    })
    void budgetsAroundZero_forTheCategoryItsGroupAndTheTotal(double budget, double spent, double expectedUsed) {
        Category category = addCategory(alex, OverviewType.WANTS, budget, spent);

        categorySummaryService.generateMonthlyCategoryPerformances(alex.getUserId(), MONTH, categoriesOf(alex));
        Map<OverviewType, BudgetOverview> overviews = summaryService.generateBudgetOverviews(categoriesOf(alex), MONTH, alex);

        assertSavedCategory(category, spent, expectedUsed);
        assertOverview(overviews.get(OverviewType.WANTS), spent, expectedUsed);
        assertOverview(overviews.get(OverviewType.GENERAL), spent, expectedUsed);
    }

    @Test
    void zeroBudgetGroup_stillShowsTheOverspendInDollars() {
        addCategory(alex, OverviewType.WANTS, 0, 120);

        Map<OverviewType, BudgetOverview> overviews = summaryService.generateBudgetOverviews(categoriesOf(alex), MONTH, alex);

        for (OverviewType type : List.of(OverviewType.WANTS, OverviewType.GENERAL)) {
            assertOverview(overviews.get(type), 120, 0);
            assertEquals(-120, overviews.get(type).getSavedAmountAttributesTotal(), TOLERANCE);
            assertEquals(-120, overviews.get(type).getTotalAmountSaved(), TOLERANCE);
        }
    }

    // ---- budgets above $0 stay the same ----

    @Test
    void budgetsAboveZero_giveTheHandWorkedNumbers() {
        setGroupBudget(OverviewType.NEEDS, 1500);
        setGroupBudget(OverviewType.WANTS, 300);
        setGroupBudget(OverviewType.INVESTMENTS, 500);
        Category rent = addCategory(alex, OverviewType.NEEDS, 1000, 1000);
        Category food = addCategory(alex, OverviewType.NEEDS, 300, 60, 40);
        Category fun = addCategory(alex, OverviewType.WANTS, 150, 200);
        Category fund = addCategory(alex, OverviewType.INVESTMENTS, 500);

        categorySummaryService.generateMonthlyCategoryPerformances(alex.getUserId(), MONTH, categoriesOf(alex));
        Map<OverviewType, BudgetOverview> overviews = summaryService.generateBudgetOverviews(categoriesOf(alex), MONTH, alex);

        assertSavedCategory(rent, 1000, 1.0);
        assertSavedCategory(food, 100, 0.33);  // 100 / 300
        assertSavedCategory(fun, 200, 1.33);   // 200 / 150
        assertSavedCategory(fund, 0, 0);
        // expected: spent, budgeted, used, budgeted - spent, group budget - spent
        assertEquals(new BudgetOverview(OverviewType.NEEDS, 1100, 1300, 0.85, 200, 400), overviews.get(OverviewType.NEEDS));
        assertEquals(new BudgetOverview(OverviewType.WANTS, 200, 150, 1.33, -50, 100), overviews.get(OverviewType.WANTS));
        assertEquals(new BudgetOverview(OverviewType.INVESTMENTS, 0, 500, 0, 500, 500), overviews.get(OverviewType.INVESTMENTS));
        assertEquals(new BudgetOverview(OverviewType.GENERAL, 1300, 1950, 0.67, 650, 1000), overviews.get(OverviewType.GENERAL));
    }

    @Test
    void budgetsAboveZero_matchTheOldFormula_overManyAmounts() {
        Random random = new Random(20240331); // fixed seed, so every run compares the same amounts
        for (int i = 0; i < 500; i++) {
            double budget = (1 + random.nextInt(500_000)) / 100.0;        // $0.01 to $5,000.00
            double spent = (random.nextInt(1_050_001) - 50_000) / 100.0;  // -$500.00 (refund) to $10,000.00
            double oldUsed = Math.round(spent / budget * 100) / 100.0;
            String amounts = "budget " + budget + ", spent " + spent;
            List<Category> one = List.of(addCategory(alex, OverviewType.NEEDS, budget, spent));

            savedCategories.clear();
            categorySummaryService.generateMonthlyCategoryPerformances(alex.getUserId(), MONTH, one);
            Map<OverviewType, BudgetOverview> overviews = summaryService.generateBudgetOverviews(one, MONTH, alex);

            MonthlyCategoryPerformance saved = savedCategories.get(0);
            assertEquals(oldUsed, saved.getCategoryPercentUtilization(), amounts);
            assertEquals(spent, saved.getTotalSpend(), amounts);
            assertEquals(budget, saved.getTotalAmountAllocated(), amounts);
            // a group's savings use the group's own budget, which is $0 here
            assertEquals(new BudgetOverview(OverviewType.NEEDS, spent, budget, oldUsed, budget - spent, 0 - spent),
                    overviews.get(OverviewType.NEEDS), amounts);
            assertEquals(new BudgetOverview(OverviewType.GENERAL, spent, budget, oldUsed, budget - spent, 0 - spent),
                    overviews.get(OverviewType.GENERAL), amounts);
        }
    }

    // ---- helpers ----

    private void assertSavedCategory(Category category, double spent, double used) {
        List<MonthlyCategoryPerformance> matches = savedCategories.stream()
                .filter(p -> p.getCategoryId().equals(category.getCategoryId())).toList();
        assertEquals(1, matches.size(), "saved once");
        MonthlyCategoryPerformance saved = matches.get(0);
        assertEquals(spent, saved.getTotalSpend(), TOLERANCE, "category spending");
        assertEquals(used, saved.getCategoryPercentUtilization(), TOLERANCE, "category used");
        assertEquals(transactionsByCategory.get(category.getCategoryId()).size(), saved.getTransactionCount());
    }

    private void assertOverview(BudgetOverview overview, double spent, double used) {
        assertEquals(spent, overview.getTotalSpent(), TOLERANCE, overview.getOverviewType() + " spending");
        assertEquals(used, overview.getTotalPercentUtilized(), TOLERANCE, overview.getOverviewType() + " used");
    }

    private List<Category> categoriesOf(User user) {
        return categoriesByUser.getOrDefault(user.getUserId(), List.of());
    }

    private void setGroupBudget(OverviewType type, double budget) {
        CategoryType group = CategoryType.builder().categoryTypeId(type.ordinal() + 1L).build();
        group.getValidTimes().add(CategoryTypeVt.builder()
                .categoryType(group)
                .name(type.getType())
                .budgetAmount(budget)
                .startDate(TemporalConstants.BEGINNING_OF_TIME)
                .endDate(TemporalConstants.END_OF_TIME)
                .build());
        groups.put(type, group);
    }

    private Category addCategory(User user, OverviewType group, double budget, double... amounts) {
        Category category = Category.builder().categoryId(nextCategoryId++).user(user).build();
        category.getValidTimes().add(CategoryVt.builder()
                .category(category)
                .categoryType(groups.get(group))
                .budgetAmount(budget)
                .startDate(TemporalConstants.BEGINNING_OF_TIME)
                .endDate(TemporalConstants.END_OF_TIME)
                .build());
        List<Transaction> transactions = new ArrayList<>();
        for (double amount : amounts) {
            transactions.add(Transaction.builder().name("Made-up shop").amount(amount).date(IN_MONTH).build());
        }
        transactionsByCategory.put(category.getCategoryId(), transactions);
        categoriesByUser.computeIfAbsent(user.getUserId(), id -> new ArrayList<>()).add(category);
        return category;
    }
}
