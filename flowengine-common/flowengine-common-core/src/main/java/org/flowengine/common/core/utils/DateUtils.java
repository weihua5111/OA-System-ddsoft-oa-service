package org.flowengine.common.core.utils;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 日期工具类
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class DateUtils {

    public static String YYYY = "yyyy";
    public static String YYYY_MM = "yyyy-MM";
    public static String YYYY_MM_DD = "yyyy-MM-dd";
    public static String YYYYMMDDHHMMSS = "yyyyMMddHHmmss";
    public static String YYYY_MM_DD_HH_MM_SS = "yyyy-MM-dd HH:mm:ss";

    private static final ConcurrentHashMap<String, DateTimeFormatter> FORMATTER_CACHE = new ConcurrentHashMap<>();

    /**
     * 获取当前日期
     */
    public static Date getNowDate() {
        return new Date();
    }

    /**
     * 获取当前日期字符串
     */
    public static String getNowDateStr() {
        return formatDate(new Date());
    }

    /**
     * 获取当前日期时间字符串
     */
    public static String getNowDateTimeStr() {
        return formatDateTime(new Date());
    }

    /**
     * 格式化日期
     */
    public static String formatDate(Date date) {
        return formatDate(date, YYYY_MM_DD);
    }

    /**
     * 格式化日期时间
     */
    public static String formatDateTime(Date date) {
        return formatDate(date, YYYY_MM_DD_HH_MM_SS);
    }

    /**
     * 格式化日期
     */
    public static String formatDate(Date date, String pattern) {
        if (date == null) {
            return null;
        }
        return format(pattern, date);
    }

    /**
     * 格式化日期时间（线程安全）
     */
    public static String format(Date date, String pattern) {
        if (date == null) {
            return null;
        }
        DateTimeFormatter formatter = getFormatter(pattern);
        return formatter.format(date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime());
    }

    /**
     * 解析日期字符串
     */
    public static Date parseDate(String dateStr) {
        return parseDate(dateStr, YYYY_MM_DD);
    }

    /**
     * 解析日期时间字符串
     */
    public static Date parseDateTime(String dateStr) {
        return parseDate(dateStr, YYYY_MM_DD_HH_MM_SS);
    }

    /**
     * 解析日期字符串
     */
    public static Date parseDate(String dateStr, String pattern) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        try {
            DateTimeFormatter formatter = getFormatter(pattern);
            LocalDateTime ldt = LocalDateTime.parse(dateStr, formatter);
            return Date.from(ldt.atZone(ZoneId.systemDefault()).toInstant());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 解析日期时间字符串（线程安全）
     */
    public static LocalDateTime parseDateTime(String dateStr, String pattern) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        DateTimeFormatter formatter = getFormatter(pattern);
        return LocalDateTime.parse(dateStr, formatter);
    }

    /**
     * 获取日期格式化器
     */
    private static DateTimeFormatter getFormatter(String pattern) {
        return FORMATTER_CACHE.computeIfAbsent(pattern, DateTimeFormatter::ofPattern);
    }

    /**
     * 日期加减天数
     */
    public static Date addDays(Date date, int days) {
        LocalDate localDate = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        LocalDate result = localDate.plusDays(days);
        return Date.from(result.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    /**
     * 日期加减小时
     */
    public static Date addHours(Date date, int hours) {
        LocalDateTime localDateTime = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
        LocalDateTime result = localDateTime.plusHours(hours);
        return Date.from(result.atZone(ZoneId.systemDefault()).toInstant());
    }

    /**
     * 日期加减分钟
     */
    public static Date addMinutes(Date date, int minutes) {
        LocalDateTime localDateTime = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
        LocalDateTime result = localDateTime.plusMinutes(minutes);
        return Date.from(result.atZone(ZoneId.systemDefault()).toInstant());
    }

    /**
     * 获取日期的开始时间
     */
    public static Date getStartOfDay(Date date) {
        LocalDate localDate = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        return Date.from(localDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    /**
     * 获取日期的结束时间
     */
    public static Date getEndOfDay(Date date) {
        LocalDate localDate = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        LocalDateTime endOfDay = localDate.atTime(23, 59, 59, 999999999);
        return Date.from(endOfDay.atZone(ZoneId.systemDefault()).toInstant());
    }

    /**
     * 判断两个日期是否同一天
     */
    public static boolean isSameDay(Date date1, Date date2) {
        if (date1 == null || date2 == null) {
            return false;
        }
        LocalDate localDate1 = date1.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        LocalDate localDate2 = date2.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        return localDate1.equals(localDate2);
    }

    /**
     * 判断日期是否在指定范围内
     */
    public static boolean isBetween(Date date, Date start, Date end) {
        if (date == null || start == null || end == null) {
            return false;
        }
        return !date.before(start) && !date.after(end);
    }

    /**
     * 获取两个日期之间的天数
     */
    public static long daysBetween(Date start, Date end) {
        if (start == null || end == null) {
            return 0;
        }
        long diff = end.getTime() - start.getTime();
        return diff / (24 * 60 * 60 * 1000);
    }

    /**
     * 获取两个日期之间的小时数
     */
    public static long hoursBetween(Date start, Date end) {
        if (start == null || end == null) {
            return 0;
        }
        long diff = end.getTime() - start.getTime();
        return diff / (60 * 60 * 1000);
    }

    /**
     * 获取两个日期之间的分钟数
     */
    public static long minutesBetween(Date start, Date end) {
        if (start == null || end == null) {
            return 0;
        }
        long diff = end.getTime() - start.getTime();
        return diff / (60 * 1000);
    }

    /**
     * LocalDateTime转Date
     */
    public static Date toDate(LocalDateTime localDateTime) {
        if (localDateTime == null) {
            return null;
        }
        return Date.from(localDateTime.atZone(ZoneId.systemDefault()).toInstant());
    }

    /**
     * LocalDate转Date
     */
    public static Date toDate(LocalDate localDate) {
        if (localDate == null) {
            return null;
        }
        return Date.from(localDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    /**
     * Date转LocalDateTime
     */
    public static LocalDateTime toLocalDateTime(Date date) {
        if (date == null) {
            return null;
        }
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    /**
     * Date转LocalDate
     */
    public static LocalDate toLocalDate(Date date) {
        if (date == null) {
            return null;
        }
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    /**
     * 获取年份
     */
    public static int getYear(Date date) {
        return toLocalDate(date).getYear();
    }

    /**
     * 获取月份
     */
    public static int getMonth(Date date) {
        return toLocalDate(date).getMonthValue();
    }

    /**
     * 获取日期
     */
    public static int getDay(Date date) {
        return toLocalDate(date).getDayOfMonth();
    }

    /**
     * 获取小时
     */
    public static int getHour(Date date) {
        return toLocalDateTime(date).getHour();
    }

    /**
     * 获取当前时间问候语（0-5点凌晨，6-11点上午，12点中午，13-17点下午，18-23点晚上）
     */
    public static String getTodayHour(Date date) {
        int hour = getHour(date);
        if (hour < 6) {
            return "凌晨";
        } else if (hour < 12) {
            return "上午";
        } else if (hour < 14) {
            return "中午";
        } else if (hour < 18) {
            return "下午";
        } else {
            return "晚上";
        }
    }

    /**
     * 获取分钟
     */
    public static int getMinute(Date date) {
        return toLocalDateTime(date).getMinute();
    }

    /**
     * 获取秒
     */
    public static int getSecond(Date date) {
        return toLocalDateTime(date).getSecond();
    }

    /**
     * 判断是否为今天
     */
    public static boolean isToday(Date date) {
        return isSameDay(date, new Date());
    }

    /**
     * 判断是否为昨天
     */
    public static boolean isYesterday(Date date) {
        Date yesterday = addDays(new Date(), -1);
        return isSameDay(date, yesterday);
    }

    /**
     * 判断是否为明天
     */
    public static boolean isTomorrow(Date date) {
        Date tomorrow = addDays(new Date(), 1);
        return isSameDay(date, tomorrow);
    }

    /**
     * 获取时间戳字符串
     */
    public static String getTimeStr() {
        return String.valueOf(System.currentTimeMillis());
    }

    /**
     * 字符串转时间戳
     */
    public static Long getTimestamp(String dateStr) {
        Date date = parseDateTime(dateStr);
        return date == null ? null : date.getTime();
    }

    /**
     * Date转时间戳
     */
    public static Long getTimestamp(Date date) {
        return date == null ? null : date.getTime();
    }

    /**
     * 时间戳转Date
     */
    public static Date getDate(Long timestamp) {
        return timestamp == null ? null : new Date(timestamp);
    }

    /**
     * 获取当前时间戳
     */
    public static Long currentTimeMillis() {
        return System.currentTimeMillis();
    }

    /**
     * 获取当前秒数
     */
    public static Long currentSeconds() {
        return System.currentTimeMillis() / 1000;
    }

    /**
     * LocalDateTime格式化
     */
    public static String formatLocalDateTime(LocalDateTime localDateTime) {
        return formatLocalDateTime(localDateTime, YYYY_MM_DD_HH_MM_SS);
    }

    /**
     * LocalDateTime格式化
     */
    public static String formatLocalDateTime(LocalDateTime localDateTime, String pattern) {
        if (localDateTime == null) {
            return null;
        }
        DateTimeFormatter formatter = getFormatter(pattern);
        return localDateTime.format(formatter);
    }

    /**
     * LocalDate格式化
     */
    public static String formatLocalDate(LocalDate localDate) {
        return formatLocalDate(localDate, YYYY_MM_DD);
    }

    /**
     * LocalDate格式化
     */
    public static String formatLocalDate(LocalDate localDate, String pattern) {
        if (localDate == null) {
            return null;
        }
        DateTimeFormatter formatter = getFormatter(pattern);
        return localDate.format(formatter);
    }

    /**
     * 字符串转LocalDateTime
     */
    public static LocalDateTime parseLocalDateTime(String dateStr) {
        return parseLocalDateTime(dateStr, YYYY_MM_DD_HH_MM_SS);
    }

    /**
     * 字符串转LocalDateTime
     */
    public static LocalDateTime parseLocalDateTime(String dateStr, String pattern) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        DateTimeFormatter formatter = getFormatter(pattern);
        return LocalDateTime.parse(dateStr, formatter);
    }

    /**
     * 字符串转LocalDate
     */
    public static LocalDate parseLocalDate(String dateStr) {
        return parseLocalDate(dateStr, YYYY_MM_DD);
    }

    /**
     * 字符串转LocalDate
     */
    public static LocalDate parseLocalDate(String dateStr, String pattern) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        DateTimeFormatter formatter = getFormatter(pattern);
        return LocalDate.parse(dateStr, formatter);
    }

    /**
     * 获取今天的开始时间
     */
    public static LocalDateTime getTodayStart() {
        return LocalDate.now().atStartOfDay();
    }

    /**
     * 获取今天的结束时间
     */
    public static LocalDateTime getTodayEnd() {
        return LocalDate.now().atTime(23, 59, 59, 999999999);
    }

    /**
     * 获取指定日期的开始时间
     */
    public static LocalDateTime getDayStart(LocalDate date) {
        return date.atStartOfDay();
    }

    /**
     * 获取指定日期的结束时间
     */
    public static LocalDateTime getDayEnd(LocalDate date) {
        return date.atTime(23, 59, 59, 999999999);
    }

    /**
     * 判断日期是否相等（忽略时间）
     */
    public static boolean equalsIgnoreTime(LocalDateTime dt1, LocalDateTime dt2) {
        if (dt1 == null || dt2 == null) {
            return false;
        }
        return dt1.toLocalDate().equals(dt2.toLocalDate());
    }

    /**
     * 比较两个日期（忽略时间）
     */
    public static int compareDate(LocalDate date1, LocalDate date2) {
        if (date1 == null || date2 == null) {
            return 0;
        }
        return date1.compareTo(date2);
    }

    /**
     * 比较两个日期时间
     */
    public static int compareDateTime(LocalDateTime dt1, LocalDateTime dt2) {
        if (dt1 == null || dt2 == null) {
            return 0;
        }
        return dt1.compareTo(dt2);
    }

    /**
     * 判断是否为工作日
     */
    public static boolean isWeekday(LocalDate date) {
        DayOfWeek dayOfWeek = date.getDayOfWeek();
        return dayOfWeek != DayOfWeek.SATURDAY && dayOfWeek != DayOfWeek.SUNDAY;
    }

    /**
     * 判断是否为周末
     */
    public static boolean isWeekend(LocalDate date) {
        return !isWeekday(date);
    }

    /**
     * 获取日期路径
     */
    public static String datePath() {
        return format("yyyyMMdd", new Date());
    }

    /**
     * 格式化日期
     */
    public static String format(String pattern, Date date) {
        if (date == null) {
            return null;
        }
        DateTimeFormatter formatter = FORMATTER_CACHE.computeIfAbsent(pattern, DateTimeFormatter::ofPattern);
        return formatter.format(date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime());
    }
}
