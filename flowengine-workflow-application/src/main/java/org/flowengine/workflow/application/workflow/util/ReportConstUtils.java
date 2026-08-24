package org.flowengine.workflow.application.workflow.util;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;

/**
 * 报表计算常量定义
 */
public final class ReportConstUtils {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ReportConstUtils.class);

    public static final String FORM_DATA_TABLE_PREFIX = "form_data_";
    public static final String BEGIN_USER = "BEGINUSER";
    public static final String BEGIN_TIME = "BEGINTIME";
    public static final String FLOW_INST_ID = "flowInstId";

    private static final DateTimeFormatter SQL_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ReportConstUtils() {
    }

    public enum ValueType {
        SUM, AVG, MIN, MAX, MNEW
    }

    public enum DataRange {
        ALL, DEPT, DEPTUSER
    }

    public enum ValueTimeRange {
        CURWEEK, PREVWEEK, CURMONTH, PREVMONTH, CURQUARTER, PREVQUARTER, CURYEAR, PREVYEAR, HISTORYSUM
    }

    public static String getValueTypeStr(ValueType valueType, String fieldName) {
        return switch (valueType) {
            case SUM -> " sum(" + fieldName + ") ";
            case AVG -> " avg(" + fieldName + ") ";
            case MIN -> " min(" + fieldName + ") ";
            case MAX -> " max(" + fieldName + ") ";
            case MNEW -> " " + fieldName + " ";
        };
    }

    public static String getDataRangeStr(DataRange dataRange, String dataRangeValue) {
        return switch (dataRange) {
            case ALL -> "";
            case DEPT -> " and " + BEGIN_USER + " in (select id from sys_user a where a.office_id in (" + dataRangeValue + ")) ";
            case DEPTUSER -> " and " + BEGIN_USER + " in (" + dataRangeValue + ") ";
        };
    }

    public static String getValueTimeRangeStr(ValueTimeRange valueTimeRange) {
        StringBuilder sql = new StringBuilder();
        Calendar cal = Calendar.getInstance();
        int month = cal.get(Calendar.MONTH) + 1;

        switch (valueTimeRange) {
            case CURWEEK -> {
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
                String weekStart = formatCalendar(cal);
                cal.add(Calendar.DAY_OF_WEEK, 6);
                String weekEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(weekStart).append("' and '").append(weekEnd).append("'");
            }
            case PREVWEEK -> {
                cal.add(Calendar.WEEK_OF_YEAR, -1);
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
                String prevWeekStart = formatCalendar(cal);
                cal.add(Calendar.DAY_OF_WEEK, 6);
                String prevWeekEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(prevWeekStart).append("' and '").append(prevWeekEnd).append("'");
            }
            case CURMONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String monthStart = formatCalendar(cal);
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
                String monthEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(monthStart).append("' and '").append(monthEnd).append("'");
            }
            case PREVMONTH -> {
                cal.add(Calendar.MONTH, -1);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String prevMonthStart = formatCalendar(cal);
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
                String prevMonthEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(prevMonthStart).append("' and '").append(prevMonthEnd).append("'");
            }
            case CURQUARTER -> {
                int currentQuarter = (month - 1) / 3;
                int quarterStartMonth = currentQuarter * 3 + 1;
                cal.set(Calendar.MONTH, quarterStartMonth - 1);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String quarterStart = formatCalendar(cal);
                cal.set(Calendar.MONTH, quarterStartMonth + 2);
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
                String quarterEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(quarterStart).append("' and '").append(quarterEnd).append("'");
            }
            case PREVQUARTER -> {
                int currentQuarter = (month - 1) / 3;
                int quarterStartMonth = currentQuarter * 3 + 1;
                cal.add(Calendar.MONTH, -3);
                cal.set(Calendar.MONTH, quarterStartMonth - 1);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String prevQuarterStart = formatCalendar(cal);
                cal.set(Calendar.MONTH, quarterStartMonth + 2);
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
                String prevQuarterEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(prevQuarterStart).append("' and '").append(prevQuarterEnd).append("'");
            }
            case CURYEAR -> {
                cal.set(Calendar.MONTH, Calendar.JANUARY);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String yearStart = formatCalendar(cal);
                cal.set(Calendar.MONTH, Calendar.DECEMBER);
                cal.set(Calendar.DAY_OF_MONTH, 31);
                String yearEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(yearStart).append("' and '").append(yearEnd).append("'");
            }
            case PREVYEAR -> {
                cal.add(Calendar.YEAR, -1);
                cal.set(Calendar.MONTH, Calendar.JANUARY);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String prevYearStart = formatCalendar(cal);
                cal.set(Calendar.MONTH, Calendar.DECEMBER);
                cal.set(Calendar.DAY_OF_MONTH, 31);
                String prevYearEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(prevYearStart).append("' and '").append(prevYearEnd).append("'");
            }
            case HISTORYSUM -> {
            }
        }
        return sql.toString();
    }

    private static String formatCalendar(Calendar cal) {
        ZonedDateTime zdt = cal.toInstant().atZone(ZoneId.systemDefault());
        return zdt.format(SQL_DATE_TIME_FORMATTER);
    }
}
