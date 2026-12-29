package com.bavis.budgetapp.util;

import com.bavis.budgetapp.constants.TimeType;
import com.bavis.budgetapp.model.MonthYear;
import org.apache.commons.lang3.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.ZoneId;
import java.util.Date;

/**
 * @author Kellen Bavis
 *
 * Utility class for our general operations used through codebase
 */
public class GeneralUtil {

    /**
     * Functionality to add specific measure of time to a Date
     *
     * @param dateTime
     *          - Date/Time object to add a measure of time to
     * @param amount
     *          - The amount of time to be added on
     * @param timeType
     *          - The type of time to be added (HOURS, MINUTES, SECONDS, etc)
     * @return
     *          - New LocalDateTime with the added time
     */
    public static LocalDateTime addTimeToDate(LocalDateTime dateTime, long amount, TimeType timeType){
        return switch (timeType) {
            case HOURS -> dateTime.plusHours(amount);
            case MINUTES -> dateTime.plusMinutes(amount);
            case SECONDS -> dateTime.plusSeconds(amount);
        };
    }

    /**
     * Functionality to transform a LocalDateTime object into a plain Date object
     *
     * @param dateTime
     *              - LocalDateTime object to be transformed
     * @return
     *              - Newly created Date object from LocalDateTime object
     */
    public static Date localDateTimeToDate(LocalDateTime dateTime) {
        return Date.from(dateTime.atZone(ZoneId.systemDefault()).toInstant());
    }

    /**
     * Functionality to determine if a date is within the current month a year
     *
     * @param dateToCheck
     *          - the date to validate
     * @return
     *      - validly of date
     */
    public static boolean isDateInCurrentMonth(LocalDate dateToCheck){
        if(dateToCheck == null) {
            return false;
        }

        LocalDate currentDate = LocalDate.now();

        //Current Month & Year
        int currentYear = currentDate.getYear();
        int currentMonth =  currentDate.getMonthValue();

        return currentYear == dateToCheck.getYear() && currentMonth == dateToCheck.getMonthValue();
    }

    /**
     * Functionality to determine if a date is within the previous month and current year
     *
     * @param dateToCheck
     *          - the date to validate
     * @return
     *      - validly of date
     */
    public static boolean isDateInPreviousMonth(LocalDate dateToCheck){
        if(dateToCheck == null) {
            return false;
        }

        LocalDate currentDate = LocalDate.now();

        //Current Month & Year
        int currentYear = currentDate.getYear();
        int currentMonth =  currentDate.getMonthValue();

        // Account for instance where current month is January
        if (currentMonth != 1){
            return currentYear == dateToCheck.getYear() && currentMonth - 1 == dateToCheck.getMonthValue(); // account for previous month
        } else {
            return dateToCheck.getYear() == currentYear - 1 && 12 == dateToCheck.getMonthValue();
        }
    }

    /**
     * Functionality to determine if a specific MonthYear corresponds to a LocalDate
     *
     * @param dateToCheck
     *          - LocalDate object to check
     * @param monthYear
     *          - MonthYear model to check date against
     * @return
     *          - flag indicating validity of date
     */
    public static boolean isDateInMonthAndYear(LocalDate dateToCheck, MonthYear monthYear) {
        if(dateToCheck == null || monthYear == null) {
            return false;
        }
        Month month = dateToCheck.getMonth();

        if(month == null || monthYear.getMonth() == null) return false;

        return dateToCheck.getYear() == monthYear.getYear() && month.name().equals(monthYear.getMonth().toUpperCase());
    }


    /**
     * Functionality to transform a word to normal case
     *
     * @param input
     *          - Word to transform to normal case
     * @return
     *          - Normal case word
     */
    public static String toNormalCase(String input) {
        if(StringUtils.isBlank(input)) { return  ""; }

        return StringUtils.capitalize(input.toLowerCase()); //transform word to lower case and upper case firs letter
    }

    /**
     * Functionality to update a String to be all lowercase but to avoid NPE
     *
     * @param input
     *          - input to make lower case
     * @return
     *          - lowercase input
     */
    public static String nullSafeToLowerCaseOrEmpty(String input) {
        return input != null ? input.toLowerCase() : "";
    }

    /**
     * Determines if a valid time range (startDate to endDate) is active as of a target date.
     * Active condition: targetDate >= startDate && targetDate <= endDate
     *
     * @param startDate
     *          - Start date of temporal record
     * @param endDate
     *          - End date of temporal record
     * @param targetDate
     *          - Point-in-time evaluation date (defaults to today if null)
     * @return
     *          - true if targetDate is between startDate and endDate inclusive
     */
    public static boolean isActive(LocalDate startDate, LocalDate endDate, LocalDate targetDate) {
        if (startDate == null || endDate == null) {
            return false;
        }
        LocalDate target = (targetDate != null) ? targetDate : LocalDate.now();
        return !target.isBefore(startDate) && !target.isAfter(endDate);
    }

    /**
     * Determines if a valid time range (startDate to endDate) is active as of today.
     *
     * @param startDate
     *          - Start date of temporal record
     * @param endDate
     *          - End date of temporal record
     * @return
     *          - true if today is between startDate and endDate inclusive
     */
    public static boolean isActive(LocalDate startDate, LocalDate endDate) {
        return isActive(startDate, endDate, LocalDate.now());
    }

    /**
     * Calculates how much of a budget has been used, rounded to two decimal places (0.25 is 25%)
     *
     * @param amountSpent
     *          - total amount spent
     * @param amountBudgeted
     *          - total amount budgeted
     * @return
     *          - portion of the budget used, or 0 when there is no budget to measure the spending against
     */
    public static double calculateUtilization(double amountSpent, double amountBudgeted) {
        if (amountBudgeted <= 0) {
            return 0;
        }
        return Math.round((amountSpent / amountBudgeted) * 100.0) / 100.0;
    }

}
