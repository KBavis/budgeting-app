package com.bavis.budgetapp.service.impl;

import com.bavis.budgetapp.dao.MonthlyCategoryPerformanceRepository;
import com.bavis.budgetapp.entity.Category;
import com.bavis.budgetapp.entity.CategoryVt;
import com.bavis.budgetapp.entity.Transaction;
import com.bavis.budgetapp.entity.analysis.MerchantAnalysis;
import com.bavis.budgetapp.entity.analysis.MonthlyCategoryPerformance;
import com.bavis.budgetapp.model.MonthYear;
import com.bavis.budgetapp.service.EffectivityService;
import com.bavis.budgetapp.service.MonthlyCategoryPerformanceService;
import com.bavis.budgetapp.service.TransactionService;
import com.bavis.budgetapp.service.UserService;
import com.bavis.budgetapp.util.GeneralUtil;
import lombok.extern.log4j.Log4j2;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Log4j2
@Service
public class MonthlyCategoryPerformanceServiceImpl implements MonthlyCategoryPerformanceService {

    @Autowired
    private MonthlyCategoryPerformanceRepository repository;

    @Autowired
    private UserService userService;

    @Autowired
    @Lazy
    private TransactionService transactionService;

    @Autowired
    private EffectivityService effectivityService;

    @Override
    @Transactional
    public void deleteMonthlyCategoryPerformances(Long userId, MonthYear monthYear) {
        List<MonthlyCategoryPerformance> existing = repository.findByUserIdAndMonthYear(userId, monthYear);
        if (existing != null && !existing.isEmpty()) {
            log.info("Deleting existing MonthlyCategoryPerformances for User {} for {} {}", userId, monthYear.getMonth(), monthYear.getYear());
            repository.deleteAll(existing);
            repository.flush();
        }
    }

    @Override
    @Transactional
    public void generateMonthlyCategoryPerformances(Long userId, MonthYear monthYear, List<Category> categories) {
        // delete any potential existing monthly category performances 
        deleteMonthlyCategoryPerformances(userId, monthYear);

        List<MonthlyCategoryPerformance> monthlyCategoryPerformances = new ArrayList<>();
        for (Category category : categories) {
            Long categoryId = category.getCategoryId();
            LocalDate asOfDate = monthYear.toEndOfMonthDate();
            CategoryVt catVt = effectivityService.getActiveVt(category.getValidTimes(), asOfDate);
            Long categoryTypeId = catVt.getCategoryType() != null ? catVt.getCategoryType().getCategoryTypeId() : null;
            Double totalAmountAllocated = catVt.getBudgetAmount();

            // fetch Transactions corresponding to month, year, and category
            List<Transaction> categoryTransactions = getCategoryTransactions(monthYear, categoryId);

            Double totalSpend = getTotalSpend(categoryTransactions);
            Integer transactionCount = categoryTransactions.size();

            // a Category without a budget has nothing to utilize; its spending is still reported via totalSpend
            Double categoryUtilization = totalAmountAllocated > 0
                    ? Math.round((totalSpend / totalAmountAllocated) * 100.0) / 100.0
                    : 0.0;

            MonthlyCategoryPerformance categoryPerformance = MonthlyCategoryPerformance.builder()
                    .categoryTypeId(categoryTypeId)
                    .categoryId(categoryId)
                    .categoryPercentUtilization(categoryUtilization)
                    .totalAmountAllocated(totalAmountAllocated)
                    .totalSpend(totalSpend)
                    .monthYear(monthYear)
                    .userId(userId)
                    .transactionCount(transactionCount)
                    .topMerchants(getTopThreeMerchants(categoryTransactions))
                    .build();
            monthlyCategoryPerformances.add(categoryPerformance);
        }

        if (!monthlyCategoryPerformances.isEmpty()) {
            log.info("Saving {} MonthlyCategoryPerformances for User {} for {} {}", categories.size(), userId, monthYear.getMonth(), monthYear.getYear());
            repository.saveAll(monthlyCategoryPerformances);
        } else {
            log.warn("No MonthlyCategoryPerformances generated for User {} for {} {}", userId, monthYear.getMonth(), monthYear.getYear());
        }

    }

    @Override
    public List<MonthlyCategoryPerformance> getPerformances(Long categoryTypeId, MonthYear monthYear) {
        return getPerformances(Collections.singletonList(categoryTypeId), monthYear);
    }

    @Override
    public List<MonthlyCategoryPerformance> getPerformances(List<Long> categoryTypeIds, MonthYear monthYear) {
        // only ever return the authenticated user's own performances, regardless of which CategoryType IDs were requested
        Long userId = userService.getCurrentAuthUser().getUserId();
        return repository.findByUserIdAndCategoryTypeIdInAndMonthYear(userId, categoryTypeIds, monthYear);
    }

    public Double getTotalSpend(List<Transaction> transactions) {
        return transactions.stream()
                .mapToDouble(Transaction::getAmount)
                .sum();
    }

    /**
     * Helper function to retrieve relevant Transactions corresponding to Category
     *
     * @param monthYear
     *          - relevant month and year
     * @param categoryId
     *          - category that Transactions correspond to
     * @return
     *          - relevant Categories
     */
    public List<Transaction> getCategoryTransactions(MonthYear monthYear, Long categoryId) {
        // Transactions are looked up as of today (excluding anything soft-deleted since) and then scoped to the month by
        // their transaction date; looking them up as of the end of the month would drop Transactions synced after it ended
        return Optional.ofNullable(transactionService.fetchCategoryTransactions(categoryId, LocalDate.now())).orElse(Collections.emptyList()).stream()
                .filter(transaction -> GeneralUtil.isDateInMonthAndYear(transaction.getDate(), monthYear))
                .toList();
    }

    /**
     * Retrieve the top 3 merchants based on monthly spending for month
     *
     * TODO: Effectively handle Venmo transactions and missing merchant names
     *
     * @param transactions
     *          - relevant Transactions
     * @return
     *          - top three merchants
     */
    public List<MerchantAnalysis> getTopThreeMerchants(List<Transaction> transactions) {
        Map<String, List<Transaction>> merchantMapping = new HashMap<>();

        // group Transactions based on merchant name
        for (Transaction transaction : transactions) {
            String merchantName = !StringUtils.isEmpty(transaction.getMerchantName()) ? transaction.getMerchantName() : transaction.getName();

            List<Transaction> merchantTransactions = merchantMapping.getOrDefault(merchantName, new ArrayList<>());
            merchantTransactions.add(transaction);

            merchantMapping.put(merchantName, merchantTransactions);
        }

        // generate merchant analysis for Transactions
        List<MerchantAnalysis> merchantAnalyses = new ArrayList<>();
        for (Map.Entry<String, List<Transaction>> entry : merchantMapping.entrySet()) {
            String merchantName = entry.getKey();
            double totalAmountSpent = entry.getValue().stream()
                    .mapToDouble(Transaction::getAmount)
                    .sum();
            int transactionCount = entry.getValue().size();
            Double avgTransactionAmount = BigDecimal.valueOf(totalAmountSpent)
                    .divide(BigDecimal.valueOf(transactionCount), 2, RoundingMode.HALF_UP)
                    .doubleValue();

            MerchantAnalysis analysis = MerchantAnalysis.builder()
                    .totalSpent(totalAmountSpent)
                    .transactionCount(transactionCount)
                    .merchantName(merchantName)
                    .avgTransactionAmount(avgTransactionAmount)
                    .merchantLogoUrl(getMerchantLogoUrl(entry.getValue()))
                    .build();
            merchantAnalyses.add(analysis);
        }

        // extract top 3 greatest spenders by merchant
        List<MerchantAnalysis> top3Spenders = merchantAnalyses.stream()
                .sorted(Comparator.comparing(MerchantAnalysis::getTotalSpent).reversed())
                .limit(3)
                .toList();

        // add relevant merchant ranks
        int rank = 1;
        for (MerchantAnalysis current: top3Spenders) {
            current.setMerchantRank(rank);
            rank += 1;
        }

        return top3Spenders;
    }

    /**
     * Extract logo URL corresponding to List of Transactions for a specific Merchant
     *
     * @param transactions
     *          - list of Transactions corresponding to specific merchant
     * @return
     *          - logo URL
     */
    private String getMerchantLogoUrl(List<Transaction> transactions) {
        for (Transaction transaction : transactions) {
            if (transaction.getLogoUrl() != null) {
                return transaction.getLogoUrl();
            }
        }
        return null;
    }
}
