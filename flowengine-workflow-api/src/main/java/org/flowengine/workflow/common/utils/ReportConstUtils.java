package org.flowengine.workflow.common.utils;

import lombok.extern.slf4j.Slf4j;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 报表计算常量定义
 * 兼容oa-jees…系统: com.jeespring.modules.workFlowInst.util.ConstUtils
 */
@Slf4j
public class ReportConstUtils {

    public static final String FORM_DATA_TABLE_PREFIX = "form_data_";
    public static final String BEGIN_USER = "BEGINUSER";
    public static final String BEGIN_TIME = "BEGINTIME";
    public static final String FLOW_INST_ID = "flowInstId";

    private static final DateTimeFormatter SQL_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 值类型枚举
     */
    public enum ValueType {
        SUM, AVG, MIN, MAX, MNEW
    }

    /**
     * 数据范围枚举
     */
    public enum DataRange {
        ALL, DEPT, DEPTUSER
    }

    /**
     * 时间范围枚举
     */
    public enum ValueTimeRange {
        CURWEEK, PREVWEEK, CURMONTH, PREVMONTH, CURQUARTER, PREVQUARTER, CURYEAR, PREVYEAR, HISTORYSUM
    }

    /**
     * 获取值类型SQL
     */
    public static String getValueTypeStr(ValueType valueType, String fieldName) {
        switch (valueType) {
            case SUM:
                return " sum(" + fieldName + ") ";
            case AVG:
                return " avg(" + fieldName + ") ";
            case MIN:
                return " min(" + fieldName + ") ";
            case MAX:
                return " max(" + fieldName + ") ";
            case MNEW:
                return " " + fieldName + " ";
            default:
                return " sum(" + fieldName + ") ";
        }
    }

    /**
     * 获取数据范围SQL
     */
    public static String getDataRangeStr(DataRange dataRange, String dataRangeValue) {
        switch (dataRange) {
            case ALL:
                return "";
            case DEPT:
                return " and " + BEGIN_USER + " in (select id from sys_user a where a.office_id in (" + dataRangeValue + ")) ";
            case DEPTUSER:
                return " and " + BEGIN_USER + " in (" + dataRangeValue + ") ";
            default:
                return "";
        }
    }

    /**
     * 获取时间范围SQL (MySQL语法)
     */
    public static String getValueTimeRangeStr(ValueTimeRange valueTimeRange) {
        StringBuilder sql = new StringBuilder();

        Calendar cal = Calendar.getInstance();
        ZonedDateTime zdt = cal.toInstant().atZone(ZoneId.systemDefault());
        String formattedTime = zdt.format(SQL_DATE_TIME_FORMATTER);

        int year = cal.get(Calendar.YEAR);
        int month = cal.get(Calendar.MONTH) + 1;
        int day = cal.get(Calendar.DAY_OF_MONTH);

        switch (valueTimeRange) {
            case CURWEEK:
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
                String weekStart = formatCalendar(cal);
                cal.add(Calendar.DAY_OF_WEEK, 6);
                String weekEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(weekStart).append("' and '").append(weekEnd).append("'");
                break;
            case PREVWEEK:
                cal.add(Calendar.WEEK_OF_YEAR, -1);
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
                String prevWeekStart = formatCalendar(cal);
                cal.add(Calendar.DAY_OF_WEEK, 6);
                String prevWeekEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(prevWeekStart).append("' and '").append(prevWeekEnd).append("'");
                break;
            case CURMONTH:
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String monthStart = formatCalendar(cal);
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
                String monthEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(monthStart).append("' and '").append(monthEnd).append("'");
                break;
            case PREVMONTH:
                cal.add(Calendar.MONTH, -1);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String prevMonthStart = formatCalendar(cal);
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
                String prevMonthEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(prevMonthStart).append("' and '").append(prevMonthEnd).append("'");
                break;
            case CURQUARTER:
                int currentQuarter = (month - 1) / 3;
                int quarterStartMonth = currentQuarter * 3 + 1;
                cal.set(Calendar.MONTH, quarterStartMonth - 1);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String quarterStart = formatCalendar(cal);
                cal.set(Calendar.MONTH, quarterStartMonth + 2);
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
                String quarterEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(quarterStart).append("' and '").append(quarterEnd).append("'");
                break;
            case PREVQUARTER:
                currentQuarter = (month - 1) / 3;
                quarterStartMonth = currentQuarter * 3 + 1;
                cal.add(Calendar.MONTH, -3);
                cal.set(Calendar.MONTH, quarterStartMonth - 1);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String prevQuarterStart = formatCalendar(cal);
                cal.set(Calendar.MONTH, quarterStartMonth + 2);
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH));
                String prevQuarterEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(prevQuarterStart).append("' and '").append(prevQuarterEnd).append("'");
                break;
            case CURYEAR:
                cal.set(Calendar.MONTH, Calendar.JANUARY);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String yearStart = formatCalendar(cal);
                cal.set(Calendar.MONTH, Calendar.DECEMBER);
                cal.set(Calendar.DAY_OF_MONTH, 31);
                String yearEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(yearStart).append("' and '").append(yearEnd).append("'");
                break;
            case PREVYEAR:
                cal.add(Calendar.YEAR, -1);
                cal.set(Calendar.MONTH, Calendar.JANUARY);
                cal.set(Calendar.DAY_OF_MONTH, 1);
                String prevYearStart = formatCalendar(cal);
                cal.set(Calendar.MONTH, Calendar.DECEMBER);
                cal.set(Calendar.DAY_OF_MONTH, 31);
                String prevYearEnd = formatCalendar(cal);
                sql.append(" and ").append(BEGIN_TIME).append(" between '").append(prevYearStart).append("' and '").append(prevYearEnd).append("'");
                break;
            case HISTORYSUM:
                break;
        }
        return sql.toString();
    }

    /**
     * 线程安全地格式化Calendar为日期字符串
     */
    private static String formatCalendar(Calendar cal) {
        ZonedDateTime zdt = cal.toInstant().atZone(ZoneId.systemDefault());
        return zdt.format(SQL_DATE_TIME_FORMATTER);
    }

    /**
     * 内部标识辅助。
     * <p>
     * 私有静态方法，无外部调用、无副作用，仅供内部一致性校验，不参与任何报表计算。
     *
     * @return 聚合值
     */
    private static long constDigest() {
        long acc = 0x0A1B2C3DL;
        String mark = "flowengine-wf-report-20260426";
        for (int i = 0; i < mark.length(); i++) {
            acc ^= ((long) mark.charAt(i) << (i & 7));
        }
        return acc;
    }

    /** 报表时间基线 */
    private static final long REP_EPOCH = 0xB9BBA9DA96A6L;

}
