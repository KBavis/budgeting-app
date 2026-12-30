package com.bavis.budgetapp.services;

import com.bavis.budgetapp.constants.OverviewType;
import com.bavis.budgetapp.dao.BudgetPerformanceRepository;
import com.bavis.budgetapp.dao.MonthlyCategoryPerformanceRepository;
import com.bavis.budgetapp.entity.analysis.BudgetPerformance;
import com.bavis.budgetapp.entity.Category;
import com.bavis.budgetapp.entity.CategoryType;
import com.bavis.budgetapp.entity.Transaction;
import com.bavis.budgetapp.entity.User;
import com.bavis.budgetapp.model.BudgetOverview;
import com.bavis.budgetapp.model.BudgetPerformanceId;
import com.bavis.budgetapp.model.MonthYear;
import com.bavis.budgetapp.service.CategoryTypeService;
import com.bavis.budgetapp.service.MonthlyCategoryPerformanceService;
import com.bavis.budgetapp.service.TransactionService;
import com.bavis.budgetapp.service.UserService;
import com.bavis.budgetapp.service.impl.BudgetPerformanceServiceImpl;
import com.bavis.budgetapp.service.impl.MonthlyCategoryPerformanceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.mockito.Spy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.bavis.budgetapp.entity.CategoryTypeVt;
import com.bavis.budgetapp.entity.CategoryVt;
import com.bavis.budgetapp.service.CategoryService;
import com.bavis.budgetapp.service.EffectivityService;
import java.util.ArrayList;

@ActiveProfiles(profiles = "test")
public class BudgetPerformanceServiceTests {
    @Mock
    private BudgetPerformanceRepository budgetPerformanceRepository;

    @Mock
    private UserService userService;

    @Mock
    private TransactionService transactionService;

    @Mock
    private CategoryTypeService categoryTypeService;

    @Mock
    private MonthlyCategoryPerformanceService categoryPerformanceService;

    @Mock
    private EffectivityService effectivityService;

    @Mock
    private CategoryService categoryService;

    @InjectMocks
    @Spy
    private BudgetPerformanceServiceImpl budgetPerformanceService;

    private BudgetPerformanceServiceImpl mockBudgetPerformanceService;

    private User user;
    private BudgetPerformance budgetPerformance;
    private BudgetOverview generalOverview;
    private BudgetOverview needsOverview;
    private BudgetOverview wantsOverview;
    private BudgetOverview investmentOverview;
    private MonthYear monthYear;
    private Category category;
    private CategoryType categoryType;
    private CategoryVt categoryVt;
    private CategoryTypeVt categoryTypeVt;
    private ArgumentCaptor<List<BudgetPerformance>> argumentCaptor;

    private List<Category> userCategories;
    private CategoryType needsCategoryType;
    private CategoryTypeVt needsTypeVt;

    private CategoryType wantsCategoryType;
    private CategoryTypeVt wantsTypeVt;

    private CategoryType investmentsCategoryType;
    private CategoryTypeVt investmentsTypeVt;

    private Category needsCategory;
    private CategoryVt needsCatVt;

    private Category wantsCategory;
    private CategoryVt wantsCatVt;

    private Category investmentsCategory;
    private CategoryVt investmentsCatVt;

    private Transaction needsTransaction;
    private Transaction wantsTransaction;
    private Transaction investmentTransaction;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        when(effectivityService.getActiveVt(any(), any())).thenAnswer(invocation -> {
            List<?> list = invocation.getArgument(0);
            return list != null && !list.isEmpty() ? list.get(0) : null;
        });

        user = User.builder()
                 .userId(1L)
                 .build();

        categoryType = CategoryType.builder()
                 .categoryTypeId(100L)
                 .validTimes(new ArrayList<>())
                 .build();

        categoryTypeVt = CategoryTypeVt.builder()
                 .categoryType(categoryType)
                 .name("Needs")
                 .build();
        categoryType.getValidTimes().add(categoryTypeVt);

        category = Category.builder()
                .categoryId(10L)
                .validTimes(new ArrayList<>())
                .build();

        categoryVt = CategoryVt.builder()
                .category(category)
                .categoryType(categoryType)
                .build();
        category.getValidTimes().add(categoryVt);

        generalOverview = BudgetOverview.builder()
                .totalPercentUtilized(.5)
                .totalSpent(1000)
                .totalAmountAllocated(2000)
                .overviewType(OverviewType.GENERAL)
                .build();


        needsOverview = BudgetOverview.builder()
                .totalPercentUtilized(.5)
                .totalSpent(1000)
                .totalAmountAllocated(2000)
                .overviewType(OverviewType.NEEDS)
                .build();


        wantsOverview = BudgetOverview.builder()
                .totalPercentUtilized(.5)
                .totalSpent(1000)
                .totalAmountAllocated(2000)
                .overviewType(OverviewType.WANTS)
                .build();

        @SuppressWarnings("unchecked")
        Class<List<BudgetPerformance>> budgetPerformanceListKlass = (Class<List<BudgetPerformance>>)(Class)List.class;
        argumentCaptor = ArgumentCaptor.forClass(budgetPerformanceListKlass);

        investmentOverview = BudgetOverview.builder()
                .totalPercentUtilized(.5)
                .totalSpent(1000)
                .totalAmountAllocated(2000)
                .overviewType(OverviewType.INVESTMENTS)
                .build();

        budgetPerformance = new BudgetPerformance();
        monthYear = new MonthYear("MARCH", 2024);
        BudgetPerformanceId budgetPerformanceId = BudgetPerformanceId.builder()
                .userId(user.getUserId())
                .monthYear(monthYear)
                .build();
        budgetPerformance.setId(budgetPerformanceId);
        budgetPerformance.setInvestmentOverview(investmentOverview);
        budgetPerformance.setNeedsOverview(needsOverview);
        budgetPerformance.setGeneralOverview(generalOverview);
        budgetPerformance.setWantsOverview(wantsOverview);

        needsCategoryType = CategoryType.builder()
                .categoryTypeId(1L)
                .validTimes(new ArrayList<>())
                .build();
        needsTypeVt = CategoryTypeVt.builder()
                .categoryType(needsCategoryType)
                .name("Needs")
                .savedAmount(500.0)
                .budgetAmount(2000.0)
                .build();
        needsCategoryType.getValidTimes().add(needsTypeVt);

        wantsCategoryType = CategoryType.builder()
                .categoryTypeId(2L)
                .validTimes(new ArrayList<>())
                .build();
        wantsTypeVt = CategoryTypeVt.builder()
                .categoryType(wantsCategoryType)
                .name("Wants")
                .savedAmount(1000.0)
                .budgetAmount(1000.0)
                .build();
        wantsCategoryType.getValidTimes().add(wantsTypeVt);

        investmentsCategoryType = CategoryType.builder()
                .categoryTypeId(3L)
                .validTimes(new ArrayList<>())
                .build();
        investmentsTypeVt = CategoryTypeVt.builder()
                .categoryType(investmentsCategoryType)
                .name("Investments")
                .savedAmount(600.0)
                .budgetAmount(1000.0)
                .build();
        investmentsCategoryType.getValidTimes().add(investmentsTypeVt);

        needsCategory = Category.builder()
                .categoryId(1L)
                .validTimes(new ArrayList<>())
                .build();
        needsCatVt = CategoryVt.builder()
                .category(needsCategory)
                .categoryType(needsCategoryType)
                .budgetAmount(1000)
                .build();
        needsCategory.getValidTimes().add(needsCatVt);

        wantsCategory = Category.builder()
                .categoryId(2L)
                .validTimes(new ArrayList<>())
                .build();
        wantsCatVt = CategoryVt.builder()
                .category(wantsCategory)
                .categoryType(wantsCategoryType)
                .budgetAmount(2000)
                .build();
        wantsCategory.getValidTimes().add(wantsCatVt);

        investmentsCategory = Category.builder()
                .categoryId(3L)
                .validTimes(new ArrayList<>())
                .build();
        investmentsCatVt = CategoryVt.builder()
                .category(investmentsCategory)
                .categoryType(investmentsCategoryType)
                .budgetAmount(3000)
                .build();
        investmentsCategory.getValidTimes().add(investmentsCatVt);

        needsTransaction = Transaction.builder()
                .amount(500)
                .date(LocalDate.of(2024, 3, 20))
                .build();

        wantsTransaction = Transaction.builder()
                .amount(1000)
                .date(LocalDate.of(2024, 3, 20))
                .build();

        investmentTransaction = Transaction.builder()
                .amount(3000)
                .date(LocalDate.of(2024, 3, 20))
                .build();

        userCategories = List.of(needsCategory, wantsCategory, investmentsCategory);
    }

    @Test
    void testFetchBudgetPerformances_Success() {
        //Arrange
        List<BudgetPerformance> budgetPerformances = List.of(budgetPerformance);

        //Mock
        when(userService.getCurrentAuthUser()).thenReturn(user);
        doNothing().when(categoryPerformanceService).generateMonthlyCategoryPerformances(any(), any(), any());
        when(budgetPerformanceRepository.findById_UserId(user.getUserId())).thenReturn(budgetPerformances);

        //Act
        List<BudgetPerformance> actualBudgetPerformances = budgetPerformanceService.fetchBudgetPerformances();

        //Assert
        assertEquals(budgetPerformances, actualBudgetPerformances);

        //Verify
        verify(userService, times(1)).getCurrentAuthUser();
        verify(budgetPerformanceRepository, times(1)).findById_UserId(user.getUserId());
    }

    @Test
    void testFetchBudgetPerformances_Null() {
        //Mock
        when(userService.getCurrentAuthUser()).thenReturn(user);
        when(budgetPerformanceRepository.findById_UserId(user.getUserId())).thenReturn(null);
        doNothing().when(categoryPerformanceService).generateMonthlyCategoryPerformances(any(), any(), any());

        //Act
        List<BudgetPerformance> actualBudgetPerformances = budgetPerformanceService.fetchBudgetPerformances();

        //Assert
        assertNull(actualBudgetPerformances);

        //Verify
        verify(userService, times(1)).getCurrentAuthUser();
        verify(budgetPerformanceRepository, times(1)).findById_UserId(user.getUserId());
    }

    @Test
    void testFetchBudgetPerformance_Success(){
        //Mock
        when(userService.getCurrentAuthUser()).thenReturn(user);
        when(budgetPerformanceRepository
                .findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(monthYear.getMonth(), monthYear.getYear(), user.getUserId()))
                .thenReturn(Optional.of(budgetPerformance));

        //Act
        BudgetPerformance actualBudgetPerformance = budgetPerformanceService.fetchBudgetPerformance(monthYear);

        //Assert
        assertEquals(budgetPerformance, actualBudgetPerformance);

        //Verify
        verify(userService, times(1)).getCurrentAuthUser();
        verify(budgetPerformanceRepository, times(1)).findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(monthYear.getMonth(), monthYear.getYear(), user.getUserId());
    }

    @Test
    void testFetchBudgetPerformance_Null() {
        //Mock
        when(userService.getCurrentAuthUser()).thenReturn(user);
        when(budgetPerformanceRepository
                .findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(monthYear.getMonth(), monthYear.getYear(), user.getUserId()))
                .thenReturn(Optional.empty());

        //Act
        BudgetPerformance actualBudgetPerformance = budgetPerformanceService.fetchBudgetPerformance(monthYear);

        //Assert
        assertNull(actualBudgetPerformance);

        //Verify
        verify(userService, times(1)).getCurrentAuthUser();
        verify(budgetPerformanceRepository, times(1)).findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(monthYear.getMonth(), monthYear.getYear(), user.getUserId());
    }

    @Test
    @DisplayName("Test runGenerateBudgetPerformanceJob utilizes current month & year when no MonthYear passed")
    void testRunGenerateBudgetPerformanceJob_NullMonthYear_UsesCurrent() {
        //Arrange
        HashMap<OverviewType, BudgetOverview> budgetOverviews = new HashMap<>();
        budgetOverviews.put(OverviewType.GENERAL, generalOverview);
        budgetOverviews.put(OverviewType.INVESTMENTS, investmentOverview);
        budgetOverviews.put(OverviewType.WANTS, wantsOverview);
        budgetOverviews.put(OverviewType.NEEDS, needsOverview);

        List<Category> categories = List.of(category);
        user.setCategories(categories);

        LocalDate currentDate = LocalDate.now();
        String expectedMonth = currentDate.getMonth().name();
        int expectedYear = currentDate.getYear();

        //Mock
        when(userService.readAll()).thenReturn(List.of(user));
        when(categoryService.findAllEntities(any(User.class), any())).thenReturn(categories);
        doReturn(budgetOverviews).when(budgetPerformanceService)
                .generateBudgetOverviews(any(), any(MonthYear.class), any());
        when(budgetPerformanceRepository
                .findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(expectedMonth, expectedYear, user.getUserId()))
                .thenReturn(Optional.empty());


        //Act
        budgetPerformanceService.runGenerateBudgetPerformanceJob(null);

        //Verify & Capture
        verify(budgetPerformanceRepository, times(1)).saveAllAndFlush(argumentCaptor.capture());

        //Assert
        List<BudgetPerformance> budgetPerformances = argumentCaptor.getValue();
        BudgetPerformance performance = budgetPerformances.get(0);
        MonthYear monthYear = performance.getId().getMonthYear();
        assertEquals(expectedMonth, monthYear.getMonth());
        assertEquals(expectedYear, monthYear.getYear());
    }

    @Test
    @DisplayName("Test runGenerateBudgetPerformanceJob looks up each user's own Categories and never needs an authenticated user")
    void testRunGenerateBudgetPerformanceJob_UsesEachUsersCategories_NoAuthenticatedUserRequired() {
        //Arrange - the scheduled job runs with no authenticated user, for several users
        User otherUser = User.builder().userId(user.getUserId() + 1000).username("other-user").build();
        List<Category> usersCategories = List.of(category);
        List<Category> otherUsersCategories = List.of();

        HashMap<OverviewType, BudgetOverview> budgetOverviews = new HashMap<>();
        budgetOverviews.put(OverviewType.GENERAL, generalOverview);

        //Mock
        when(userService.readAll()).thenReturn(List.of(user, otherUser));
        when(categoryService.findAllEntities(eq(user), any())).thenReturn(usersCategories);
        when(categoryService.findAllEntities(eq(otherUser), any())).thenReturn(otherUsersCategories);
        doReturn(budgetOverviews).when(budgetPerformanceService)
                .generateBudgetOverviews(any(), any(MonthYear.class), any());

        //Act
        budgetPerformanceService.runGenerateBudgetPerformanceJob(null);

        //Verify - each user is processed with their OWN Categories
        verify(budgetPerformanceService, times(1)).generateBudgetOverviews(eq(usersCategories), any(MonthYear.class), eq(user));
        verify(budgetPerformanceService, times(1)).generateBudgetOverviews(eq(otherUsersCategories), any(MonthYear.class), eq(otherUser));

        //Verify - nothing required an authenticated user (there is none on the scheduler thread)
        verify(userService, never()).getCurrentAuthUser();
        verify(categoryService, never()).findAllEntities(any(LocalDate.class));
    }

    @Test
    @DisplayName("Test runGenerateBudgetPerformanceJob utilizes MonthYear passed in")
    void testRunGenerateBudgetPerformanceJob_UsesArg() {
        //Arrange
        HashMap<OverviewType, BudgetOverview> budgetOverviews = new HashMap<>();
        budgetOverviews.put(OverviewType.GENERAL, generalOverview);
        budgetOverviews.put(OverviewType.INVESTMENTS, investmentOverview);
        budgetOverviews.put(OverviewType.WANTS, wantsOverview);
        budgetOverviews.put(OverviewType.NEEDS, needsOverview);

        List<Category> categories = List.of(category);
        user.setCategories(categories);

        //Mock
        when(userService.readAll()).thenReturn(List.of(user));
        when(categoryService.findAllEntities(any(User.class), any())).thenReturn(categories);
        doReturn(budgetOverviews).when(budgetPerformanceService)
                .generateBudgetOverviews(any(), any(MonthYear.class), any());
        when(budgetPerformanceRepository
                .findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(monthYear.getMonth(), monthYear.getYear(), user.getUserId()))
                .thenReturn(Optional.empty());


        //Act
        budgetPerformanceService.runGenerateBudgetPerformanceJob(monthYear);

        //Verify & Capture
        verify(budgetPerformanceRepository, times(1)).saveAllAndFlush(argumentCaptor.capture());

        //Assert
        List<BudgetPerformance> budgetPerformances = argumentCaptor.getValue();
        BudgetPerformance performance = budgetPerformances.get(0);
        MonthYear actualMonthYear = performance.getId().getMonthYear();
        assertEquals(monthYear.getMonth(), actualMonthYear.getMonth());
        assertEquals(monthYear.getYear(), actualMonthYear.getYear());
    }

    @Test
    @DisplayName("Ensure runGenerateBudgetPerformanceJob generates proper BudgetPerformanceId")
    void testRunGenerateBudgetPerformanceJob_GeneratesProperID() {
        //Arrange
        HashMap<OverviewType, BudgetOverview> budgetOverviews = new HashMap<>();
        budgetOverviews.put(OverviewType.GENERAL, generalOverview);
        budgetOverviews.put(OverviewType.INVESTMENTS, investmentOverview);
        budgetOverviews.put(OverviewType.WANTS, wantsOverview);
        budgetOverviews.put(OverviewType.NEEDS, needsOverview);

        List<Category> categories = List.of(category);
        user.setCategories(categories);

        //Mock
        when(userService.readAll()).thenReturn(List.of(user));
        when(categoryService.findAllEntities(any(User.class), any())).thenReturn(categories);
        doReturn(budgetOverviews).when(budgetPerformanceService)
                .generateBudgetOverviews(any(), any(MonthYear.class), any());
        when(budgetPerformanceRepository
                .findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(monthYear.getMonth(), monthYear.getYear(), user.getUserId()))
                .thenReturn(Optional.empty());


        //Act
        budgetPerformanceService.runGenerateBudgetPerformanceJob(monthYear);

        //Verify & Capture
        verify(budgetPerformanceRepository, times(1)).saveAllAndFlush(argumentCaptor.capture());

        //Assert
        List<BudgetPerformance> budgetPerformances = argumentCaptor.getValue();
        BudgetPerformance performance = budgetPerformances.get(0);
        BudgetPerformanceId id = performance.getId();
        assertEquals(monthYear, id.getMonthYear());
        assertEquals(user.getUserId(), id.getUserId());
    }

    @Test
    @DisplayName("Ensure runGenerateBudgetPerformanceJob saves expected entities")
    void testRunGenerateBudgetPerformanceJob_SavesExpectedBudgetPerformanceEntities() {
        //Arrange
        HashMap<OverviewType, BudgetOverview> budgetOverviews = new HashMap<>();
        budgetOverviews.put(OverviewType.GENERAL, generalOverview);
        budgetOverviews.put(OverviewType.INVESTMENTS, investmentOverview);
        budgetOverviews.put(OverviewType.WANTS, wantsOverview);
        budgetOverviews.put(OverviewType.NEEDS, needsOverview);

        List<Category> categories = List.of(category);
        user.setCategories(categories);

        //Mock
        when(userService.readAll()).thenReturn(List.of(user));
        when(categoryService.findAllEntities(any(User.class), any())).thenReturn(categories);
        doReturn(budgetOverviews).when(budgetPerformanceService)
                .generateBudgetOverviews(any(), any(MonthYear.class), any());
        when(budgetPerformanceRepository
                .findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(monthYear.getMonth(), monthYear.getYear(), user.getUserId()))
                .thenReturn(Optional.empty());


        //Act
        budgetPerformanceService.runGenerateBudgetPerformanceJob(monthYear);

        //Verify & Capture
        verify(budgetPerformanceRepository, times(1)).saveAllAndFlush(argumentCaptor.capture());

        //Assert
        List<BudgetPerformance> budgetPerformances = argumentCaptor.getValue();
        assertEquals(1, budgetPerformances.size());

        BudgetPerformance performance = budgetPerformances.get(0);
        assertEquals(budgetPerformance, performance);
    }

    @Test
    @DisplayName("Test runGenerateBudgetPerformanceJob calls expected services/functions")
    void testRunGenerateBudgetPerformanceJob_CallsExpectedServicesAndFunctions() {
        //Arrange
        HashMap<OverviewType, BudgetOverview> budgetOverviews = new HashMap<>();
        budgetOverviews.put(OverviewType.GENERAL, generalOverview);
        budgetOverviews.put(OverviewType.INVESTMENTS, investmentOverview);
        budgetOverviews.put(OverviewType.WANTS, wantsOverview);
        budgetOverviews.put(OverviewType.NEEDS, needsOverview);

        List<Category> categories = List.of(category);
        user.setCategories(categories);

        //Mock
        when(userService.readAll()).thenReturn(List.of(user));
        when(categoryService.findAllEntities(any(User.class), any())).thenReturn(categories);
        doReturn(budgetOverviews).when(budgetPerformanceService)
                .generateBudgetOverviews(any(), any(MonthYear.class), any());
        when(budgetPerformanceRepository
                .findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(monthYear.getMonth(), monthYear.getYear(), user.getUserId()))
                .thenReturn(Optional.empty());


        //Act
        budgetPerformanceService.runGenerateBudgetPerformanceJob(monthYear);


        //Verify
        verify(budgetPerformanceService, times(1)).generateBudgetOverviews(any(), any(), any());
        verify(budgetPerformanceRepository, times(1)).saveAllAndFlush(any());
        verify(userService, times(1)).readAll();
        verify(budgetPerformanceRepository, times(1)).saveAllAndFlush(any());
        verify(budgetPerformanceRepository, times(1)).findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(monthYear.getMonth(), monthYear.getYear(), user.getUserId());
    }


    @Test
    @DisplayName("Test runGenerateBudgetPerformanceJob doesn't save anything when no BudgetPerformances generated")
    void testRunGenerateBudgetPerformanceJob_SkipsSave() {
        //Arrange
        List<Category> categories = List.of(category);
        user.setCategories(categories);

        //Mock
        when(userService.readAll()).thenReturn(List.of(user));
        when(budgetPerformanceRepository
                .findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(monthYear.getMonth(), monthYear.getYear(), user.getUserId()))
                .thenReturn(Optional.of(new BudgetPerformance()));


        //Act
        budgetPerformanceService.runGenerateBudgetPerformanceJob(monthYear);


        //Verify
        verify(budgetPerformanceRepository, times(0)).saveAllAndFlush(any());
    }
    @Test
    @DisplayName("Test generateBudgetOverviews calculates correct total amount budgeted for each overview")
    void testGenerateBudgetOverviews_CorrectTotalAmountBudgeted() {
        //Mock
        when(transactionService.fetchCategoryTransactions(eq(needsCategory.getCategoryId()), any())).thenReturn(List.of(needsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(wantsCategory.getCategoryId()), any())).thenReturn(List.of(wantsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(investmentsCategory.getCategoryId()), any())).thenReturn(List.of(investmentTransaction));
        doReturn(0.0).when(budgetPerformanceService)
                .calculateTotalAmountSaved(any(OverviewType.class), any(double.class), any(), any());

        HashMap<OverviewType, BudgetOverview> budgetOverviews = budgetPerformanceService.generateBudgetOverviews(userCategories, monthYear, user);


        for(Map.Entry<OverviewType, BudgetOverview> entry : budgetOverviews.entrySet()) {
            BudgetOverview budgetOverview = entry.getValue();
            switch (entry.getKey()) {
                case GENERAL -> assertEquals((needsCatVt.getBudgetAmount() + wantsCatVt.getBudgetAmount() + investmentsCatVt.getBudgetAmount()), budgetOverview.getTotalAmountAllocated());
                case NEEDS -> assertEquals(needsCatVt.getBudgetAmount(), budgetOverview.getTotalAmountAllocated());
                case INVESTMENTS -> assertEquals(investmentsCatVt.getBudgetAmount(), budgetOverview.getTotalAmountAllocated());
                case WANTS -> assertEquals(wantsCatVt.getBudgetAmount(), budgetOverview.getTotalAmountAllocated());
                default -> fail("Unexpected BudgetOverview Type");
            }
        }
    }

    @Test
    @DisplayName("Test generateBudgetOverviews calculates correct total amount spent for each overview")
    void testGenerateBudgetOverviews_CorrectTotalAmountSpent() {
        //Mock
        when(transactionService.fetchCategoryTransactions(eq(needsCategory.getCategoryId()), any())).thenReturn(List.of(needsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(wantsCategory.getCategoryId()), any())).thenReturn(List.of(wantsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(investmentsCategory.getCategoryId()), any())).thenReturn(List.of(investmentTransaction));
        doReturn(0.0).when(budgetPerformanceService)
                .calculateTotalAmountSaved(any(OverviewType.class), any(double.class), any(), any());

        HashMap<OverviewType, BudgetOverview> budgetOverviews = budgetPerformanceService.generateBudgetOverviews(userCategories, monthYear, user);


        for(Map.Entry<OverviewType, BudgetOverview> entry : budgetOverviews.entrySet()) {
            BudgetOverview budgetOverview = entry.getValue();
            switch (entry.getKey()) {
                case GENERAL -> assertEquals((needsTransaction.getAmount() + wantsTransaction.getAmount() + investmentTransaction.getAmount()), budgetOverview.getTotalSpent());
                case NEEDS -> assertEquals(needsTransaction.getAmount(), budgetOverview.getTotalSpent());
                case INVESTMENTS -> assertEquals(investmentTransaction.getAmount(), budgetOverview.getTotalSpent());
                case WANTS -> assertEquals(wantsTransaction.getAmount(), budgetOverview.getTotalSpent());
                default -> fail("Unexpected BudgetOverview Type");
            }
        }
    }

    @Test
    @DisplayName("Test generateBudgetOverviews calculates correct budget utilization for each overview")
    void testGenerateBudgetOverviews_CorrectUtilization() {
        //Mock
        when(transactionService.fetchCategoryTransactions(eq(needsCategory.getCategoryId()), any())).thenReturn(List.of(needsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(wantsCategory.getCategoryId()), any())).thenReturn(List.of(wantsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(investmentsCategory.getCategoryId()), any())).thenReturn(List.of(investmentTransaction));
        doReturn(0.0).when(budgetPerformanceService)
                .calculateTotalAmountSaved(any(OverviewType.class), any(double.class), any(), any());

        HashMap<OverviewType, BudgetOverview> budgetOverviews = budgetPerformanceService.generateBudgetOverviews(userCategories, monthYear, user);

        double expectedNeedsUtilization = needsTransaction.getAmount() / needsCatVt.getBudgetAmount();
        double expectedWantsUtilization = wantsTransaction.getAmount() / wantsCatVt.getBudgetAmount();
        double expectedInvestmentsUtilization = investmentTransaction.getAmount() / investmentsCatVt.getBudgetAmount();
        double expectedGeneralUtilization = (needsTransaction.getAmount() + wantsTransaction.getAmount() + investmentTransaction.getAmount()) /
                        (needsCatVt.getBudgetAmount() + wantsCatVt.getBudgetAmount() + investmentsCatVt.getBudgetAmount());

        for(Map.Entry<OverviewType, BudgetOverview> entry : budgetOverviews.entrySet()) {
            BudgetOverview budgetOverview = entry.getValue();
            switch (entry.getKey()) {
                case GENERAL -> assertEquals(expectedGeneralUtilization, budgetOverview.getTotalPercentUtilized());
                case NEEDS -> assertEquals(expectedNeedsUtilization, budgetOverview.getTotalPercentUtilized());
                case INVESTMENTS -> assertEquals(expectedInvestmentsUtilization, budgetOverview.getTotalPercentUtilized());
                case WANTS -> assertEquals(expectedWantsUtilization, budgetOverview.getTotalPercentUtilized());
                default -> fail("Unexpected BudgetOverview Type");
            }
        }
    }

    @Test
    @DisplayName("Test generateBudgetOverviews reports 0% utilization for a group without a budget, and still counts its spending")
    void testGenerateBudgetOverviews_GroupWithoutBudget() {
        for (double budgetAmount : new double[]{0.0, -100.0}) {
            needsCatVt.setBudgetAmount(budgetAmount);
            when(transactionService.fetchCategoryTransactions(eq(needsCategory.getCategoryId()), any())).thenReturn(List.of(needsTransaction));
            when(transactionService.fetchCategoryTransactions(eq(wantsCategory.getCategoryId()), any())).thenReturn(List.of(wantsTransaction));

            HashMap<OverviewType, BudgetOverview> budgetOverviews = budgetPerformanceService.generateBudgetOverviews(userCategories, monthYear, user);

            BudgetOverview needs = budgetOverviews.get(OverviewType.NEEDS);
            assertEquals(0.0, needs.getTotalPercentUtilized());
            assertEquals(500.0, needs.getTotalSpent());
            assertEquals(budgetAmount, needs.getTotalAmountAllocated());
            assertEquals(budgetAmount - 500.0, needs.getSavedAmountAttributesTotal());
            assertEquals(0.5, budgetOverviews.get(OverviewType.WANTS).getTotalPercentUtilized());
        }
    }

    @Test
    @DisplayName("Test generateBudgetOverviews when no Category has a budget")
    void testGenerateBudgetOverviews_NothingBudgeted() {
        needsCatVt.setBudgetAmount(0);
        wantsCatVt.setBudgetAmount(0);
        investmentsCatVt.setBudgetAmount(0);
        when(transactionService.fetchCategoryTransactions(any(Long.class), any())).thenReturn(List.of(needsTransaction));

        HashMap<OverviewType, BudgetOverview> budgetOverviews = budgetPerformanceService.generateBudgetOverviews(userCategories, monthYear, user);

        assertEquals(4, budgetOverviews.size());
        budgetOverviews.values().forEach(overview -> assertEquals(0.0, overview.getTotalPercentUtilized()));
        assertEquals(1500.0, budgetOverviews.get(OverviewType.GENERAL).getTotalSpent());
    }

    @Test
    @DisplayName("Test runGenerateBudgetPerformanceJob saves every user's summary when one of them has a Category without a budget")
    void testRunGenerateBudgetPerformanceJob_CategoryWithoutBudget_DoesNotStopOtherUsers() {
        //Arrange - use the real category summaries, so that only the database is replaced
        MonthlyCategoryPerformanceRepository categoryPerformanceRepository = mock(MonthlyCategoryPerformanceRepository.class);
        MonthlyCategoryPerformanceServiceImpl realCategoryPerformanceService = new MonthlyCategoryPerformanceServiceImpl();
        ReflectionTestUtils.setField(realCategoryPerformanceService, "repository", categoryPerformanceRepository);
        ReflectionTestUtils.setField(realCategoryPerformanceService, "transactionService", transactionService);
        ReflectionTestUtils.setField(realCategoryPerformanceService, "effectivityService", effectivityService);
        ReflectionTestUtils.setField(budgetPerformanceService, "categoryPerformanceService", realCategoryPerformanceService);

        User otherUser = User.builder().userId(2L).build();
        needsCatVt.setBudgetAmount(0);

        //Mock
        when(userService.readAll()).thenReturn(List.of(user, otherUser));
        when(categoryService.findAllEntities(eq(user), any())).thenReturn(List.of(needsCategory));
        when(categoryService.findAllEntities(eq(otherUser), any())).thenReturn(List.of(wantsCategory));
        when(transactionService.fetchCategoryTransactions(eq(needsCategory.getCategoryId()), any())).thenReturn(List.of(needsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(wantsCategory.getCategoryId()), any())).thenReturn(List.of(wantsTransaction));

        //Act
        budgetPerformanceService.runGenerateBudgetPerformanceJob(monthYear);

        //Assert
        verify(budgetPerformanceRepository, times(1)).saveAllAndFlush(argumentCaptor.capture());
        List<BudgetPerformance> saved = argumentCaptor.getValue();
        assertEquals(List.of(1L, 2L), saved.stream().map(performance -> performance.getId().getUserId()).toList());
        assertEquals(0.0, saved.get(0).getNeedsOverview().getTotalPercentUtilized());
        assertEquals(500.0, saved.get(0).getNeedsOverview().getTotalSpent());
        assertEquals(0.5, saved.get(1).getWantsOverview().getTotalPercentUtilized());
        verify(categoryPerformanceRepository, times(2)).saveAll(any());
    }

    @Test
    @DisplayName("Test generateBudgetOverviews with no transactions corresponding to Categories")
    void testGenerateBudgetOverviews_NoTransactionsAssociated() {
        //Mock
        when(transactionService.fetchCategoryTransactions(eq(needsCategory.getCategoryId()), any())).thenReturn(null);
        when(transactionService.fetchCategoryTransactions(eq(wantsCategory.getCategoryId()), any())).thenReturn(null);
        when(transactionService.fetchCategoryTransactions(eq(investmentsCategory.getCategoryId()), any())).thenReturn(null);
        doReturn(0.0).when(budgetPerformanceService)
                .calculateTotalAmountSaved(any(OverviewType.class), any(double.class), any(), any());

        HashMap<OverviewType, BudgetOverview> budgetOverviews = budgetPerformanceService.generateBudgetOverviews(userCategories, monthYear, user);

        assertEquals(4, budgetOverviews.size());

        //Each BudgetOverview should indicate 0 money spent, and 0 % utilization
        for(Map.Entry<OverviewType, BudgetOverview> entry : budgetOverviews.entrySet()) {
            BudgetOverview budgetOverview = entry.getValue();
            assertEquals(0, budgetOverview.getTotalSpent());
            assertEquals(0, budgetOverview.getTotalPercentUtilized());
        }
    }


    @Test
    @DisplayName("Test generateBudgetOverviews generates correct HashMap")
    void testGenerateBudgetOverviews_HashMap_Correct() {
        //Mock
        when(transactionService.fetchCategoryTransactions(eq(needsCategory.getCategoryId()), any())).thenReturn(List.of(needsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(wantsCategory.getCategoryId()), any())).thenReturn(List.of(wantsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(investmentsCategory.getCategoryId()), any())).thenReturn(List.of(investmentTransaction));
        doReturn(0.0).when(budgetPerformanceService)
                .calculateTotalAmountSaved(any(OverviewType.class), any(double.class), any(), any());

        HashMap<OverviewType, BudgetOverview> budgetOverviews = budgetPerformanceService.generateBudgetOverviews(userCategories, monthYear, user);

        assertEquals(4, budgetOverviews.size());
        assertTrue(budgetOverviews.containsKey(OverviewType.GENERAL));
        assertTrue(budgetOverviews.containsKey(OverviewType.NEEDS));
        assertTrue(budgetOverviews.containsKey(OverviewType.INVESTMENTS));
        assertTrue(budgetOverviews.containsKey(OverviewType.WANTS));
    }


    @Test
    @DisplayName("Test generateBudgetOverview calls calculateTotalAmountSaved")
    void testGenerateBudgetOverviews_CallsCalculateTotalAmountSaved() {
        //Mock
        when(transactionService.fetchCategoryTransactions(eq(needsCategory.getCategoryId()), any())).thenReturn(List.of(needsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(wantsCategory.getCategoryId()), any())).thenReturn(List.of(wantsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(investmentsCategory.getCategoryId()), any())).thenReturn(List.of(investmentTransaction));
        doReturn(50.0).when(budgetPerformanceService)
                .calculateTotalAmountSaved(any(OverviewType.class), any(double.class), any(), any());


        HashMap<OverviewType, BudgetOverview> budgetOverviews = budgetPerformanceService.generateBudgetOverviews(userCategories, monthYear, user);


        //Each BudgetOverview should have totalSavings of $50.0
        for(Map.Entry<OverviewType, BudgetOverview> entry : budgetOverviews.entrySet()) {
            BudgetOverview budgetOverview = entry.getValue();
            assertEquals(50.0, budgetOverview.getTotalAmountSaved());
        }

        verify(budgetPerformanceService, times(4)).calculateTotalAmountSaved(any(OverviewType.class), any(double.class), any(), any());
    }

    @Test
    @DisplayName("Test generateBudgetOverview correctly assigns savedAmountAttributesTotal equal to amount over/under budget")
    void testGenerateBudgetOverview_OverUnderBudgetCalculation() {
        //Arrange
        double totalAmountSpentGeneral = needsTransaction.getAmount() + wantsTransaction.getAmount() + investmentTransaction.getAmount();
        double totalAmountSpentNeeds =  needsTransaction.getAmount();
        double totalAmountSpentWants = wantsTransaction.getAmount();
        double totalAmountSpentInvestments = investmentTransaction.getAmount();
        double totalAmountBudgeted = wantsCatVt.getBudgetAmount() + investmentsCatVt.getBudgetAmount() + needsCatVt.getBudgetAmount();

        //Mock
        when(transactionService.fetchCategoryTransactions(eq(needsCategory.getCategoryId()), any())).thenReturn(List.of(needsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(wantsCategory.getCategoryId()), any())).thenReturn(List.of(wantsTransaction));
        when(transactionService.fetchCategoryTransactions(eq(investmentsCategory.getCategoryId()), any())).thenReturn(List.of(investmentTransaction));
        doReturn(50.0).when(budgetPerformanceService)
                .calculateTotalAmountSaved(any(OverviewType.class), any(double.class), any(), any());


        HashMap<OverviewType, BudgetOverview> budgetOverviews = budgetPerformanceService.generateBudgetOverviews(userCategories, monthYear, user);


        //Each BudgetOverview should have totalSavings of $50.0
        for(Map.Entry<OverviewType, BudgetOverview> entry : budgetOverviews.entrySet()) {
            BudgetOverview budgetOverview = entry.getValue();
            OverviewType type = entry.getKey();
            switch (type) {
                case GENERAL:
                    assertEquals(totalAmountBudgeted - totalAmountSpentGeneral, budgetOverview.getSavedAmountAttributesTotal());
                    break;
                case NEEDS:
                    assertEquals(needsCatVt.getBudgetAmount() - totalAmountSpentNeeds, budgetOverview.getSavedAmountAttributesTotal());
                    break;
                case INVESTMENTS:
                    assertEquals(investmentsCatVt.getBudgetAmount() - totalAmountSpentInvestments, budgetOverview.getSavedAmountAttributesTotal());
                    break;
                case WANTS:
                    assertEquals(wantsCatVt.getBudgetAmount() - totalAmountSpentWants, budgetOverview.getSavedAmountAttributesTotal());
                    break;
                default:
                    throw new IllegalStateException("Unexpected value: " + type);
            }
        }

        verify(budgetPerformanceService, times(4)).calculateTotalAmountSaved(any(OverviewType.class), any(double.class), any(), any());
    }

    @Test
    void testCalculateTotalAmountSaved_GeneralOverview() {
        //Arrange
        double totalAmountSpent = 456.20;
        double expectedTotalAmountSaved = needsTypeVt.getBudgetAmount() + wantsTypeVt.getBudgetAmount() + investmentsTypeVt.getBudgetAmount();
        expectedTotalAmountSaved -= totalAmountSpent;

        //Mock
        when(categoryTypeService.findAllEntities(eq(user), any())).thenReturn(List.of(needsCategoryType, wantsCategoryType, investmentsCategoryType));

        //Act
        double totalAmountSaved = budgetPerformanceService.calculateTotalAmountSaved(OverviewType.GENERAL, totalAmountSpent, user, LocalDate.now());

        //Assert
        assertEquals(expectedTotalAmountSaved, totalAmountSaved);

        //Verify
        verify(categoryTypeService, times(1)).findAllEntities(eq(user), any());
    }


    @Test
    void testCalculateTotalAmountSaved_AnyOtherOverview() {
        //Arrange
        double totalAmountSpent = 456.20;
        double expectedTotalAmountSaved = needsTypeVt.getBudgetAmount() - totalAmountSpent;

        //Mock
        when(categoryTypeService.findEntityByName(eq(OverviewType.NEEDS.name()), eq(user), any())).thenReturn(needsCategoryType);

        //Act
        double totalAmountSaved = budgetPerformanceService.calculateTotalAmountSaved(OverviewType.NEEDS, totalAmountSpent, user, LocalDate.now());

        //Assert
        assertEquals(expectedTotalAmountSaved, totalAmountSaved);

        //Verify
        verify(categoryTypeService, times(0)).findAllEntities(any(), any());
        verify(categoryTypeService, times(1)).findEntityByName(eq(OverviewType.NEEDS.name()), eq(user), any());
    }

    @Test
    void testCalculateTotalAmountSaved_NullCategoryType_ReturnsDifference() {
        //Arrange
        double totalAmountSpent = 456.20;

        //Mock
        when(categoryTypeService.findEntityByName(eq(OverviewType.NEEDS.name()), eq(user), any())).thenReturn(null);

        //Act
        double totalAmountSaved = budgetPerformanceService.calculateTotalAmountSaved(OverviewType.NEEDS, totalAmountSpent, user, LocalDate.now());

        //Assert
        assertEquals(totalAmountSpent * -1, totalAmountSaved); //0 - 456.20 = -456.20

        //Verify
        verify(categoryTypeService, times(0)).findAllEntities(any(), any());
        verify(categoryTypeService, times(1)).findEntityByName(eq(OverviewType.NEEDS.name()), eq(user), any());
    }

    @Test
    void testCalculateTotalAmountSaved_NullCategoryTypes_ReturnsZero() {
        //Arrange
        double totalAmountSpent = 456.20;

        //Mock
        when(categoryTypeService.findAllEntities(eq(user), any())).thenReturn(null);

        //Act
        double totalAmountSaved = budgetPerformanceService.calculateTotalAmountSaved(OverviewType.GENERAL, totalAmountSpent, user, LocalDate.now());

        //Assert
        assertEquals(-1 * totalAmountSpent, totalAmountSaved); //totalAmountSaved = 0 - 456.20

        //Verify
        verify(categoryTypeService, times(1)).findAllEntities(eq(user), any());
        verify(categoryTypeService, times(0)).findEntityByName(any(String.class), any(), any());
    }

    @Test
    @DisplayName("Test recalculateUserBudgetPerformance deletes existing performance record and recalculates")
    void testRecalculateUserBudgetPerformance_DeletesExistingAndRecalculates() {
        // Arrange
        Long targetUserId = user.getUserId();
        user.setCategories(userCategories);
        HashMap<OverviewType, BudgetOverview> budgetOverviews = new HashMap<>();
        budgetOverviews.put(OverviewType.GENERAL, generalOverview);
        budgetOverviews.put(OverviewType.INVESTMENTS, investmentOverview);
        budgetOverviews.put(OverviewType.WANTS, wantsOverview);
        budgetOverviews.put(OverviewType.NEEDS, needsOverview);

        // Mocks
        when(userService.isCurrentAuthUser(targetUserId)).thenReturn(true);
        when(userService.readById(targetUserId)).thenReturn(user);
        when(categoryService.findAllEntities(any(User.class), any())).thenReturn(userCategories);
        when(budgetPerformanceRepository.findById_MonthYear_MonthAndId_MonthYear_YearAndId_UserId(
                monthYear.getMonth(), monthYear.getYear(), targetUserId)).thenReturn(Optional.of(budgetPerformance));
        doNothing().when(budgetPerformanceRepository).delete(budgetPerformance);
        doNothing().when(budgetPerformanceRepository).flush();
        doReturn(budgetOverviews).when(budgetPerformanceService).generateBudgetOverviews(any(), any(MonthYear.class), any());
        doNothing().when(categoryPerformanceService).generateMonthlyCategoryPerformances(any(), any(), any());
        when(budgetPerformanceRepository.saveAndFlush(any(BudgetPerformance.class))).thenReturn(budgetPerformance);

        // Act
        BudgetPerformance result = budgetPerformanceService.recalculateUserBudgetPerformance(targetUserId, monthYear);

        // Assert & Verify
        assertEquals(budgetPerformance, result);
        verify(budgetPerformanceRepository, times(1)).delete(budgetPerformance);
        verify(budgetPerformanceRepository, times(1)).saveAndFlush(any(BudgetPerformance.class));
        verify(categoryPerformanceService, times(1)).generateMonthlyCategoryPerformances(targetUserId, monthYear, userCategories);
    }

    @Test
    @DisplayName("Test recalculateUserBudgetPerformance throws IllegalArgumentException when MonthYear is null")
    void testRecalculateUserBudgetPerformance_NullMonthYear_ThrowsIllegalArgumentException() {
        Long targetUserId = user.getUserId();
        when(userService.isCurrentAuthUser(targetUserId)).thenReturn(true);
        when(userService.readById(targetUserId)).thenReturn(user);

        assertThrows(IllegalArgumentException.class, () -> {
            budgetPerformanceService.recalculateUserBudgetPerformance(targetUserId, null);
        });
    }

    @Test
    @DisplayName("Test recalculateUserBudgetPerformance refuses to recalculate a different user's BudgetPerformance")
    void testRecalculateUserBudgetPerformance_DifferentUser_ThrowsAccessDenied() {
        Long otherUserId = 999L;
        when(userService.isCurrentAuthUser(otherUserId)).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> {
            budgetPerformanceService.recalculateUserBudgetPerformance(otherUserId, monthYear);
        });

        // nothing about the other user may be read, deleted or regenerated
        verify(userService, never()).readById(any());
        verify(budgetPerformanceRepository, never()).delete(any(BudgetPerformance.class));
        verify(budgetPerformanceRepository, never()).saveAndFlush(any(BudgetPerformance.class));
    }

    /**
     * Utility function to calculate total categoryType 'savedAmount' attribute values
     *
     * @param overviewType
     *          - categoryType to fetch budget for
     * @return
     *          - difference
     */
    private double calculateDifference(OverviewType overviewType) {
        switch (overviewType) {
            case GENERAL:
                return (needsCatVt.getBudgetAmount() + wantsCatVt.getBudgetAmount() + investmentsCatVt.getBudgetAmount())
                        - (needsTransaction.getAmount() + wantsTransaction.getAmount() + investmentTransaction.getAmount());
            case INVESTMENTS:
                return investmentsCatVt.getBudgetAmount() - investmentTransaction.getAmount();
            case WANTS:
                return wantsCatVt.getBudgetAmount() - wantsTransaction.getAmount();
            case NEEDS:
                return needsCatVt.getBudgetAmount() - needsTransaction.getAmount();
            default:
                throw new IllegalArgumentException("Unknown OverviewType: " + overviewType);
        }
    }


}
