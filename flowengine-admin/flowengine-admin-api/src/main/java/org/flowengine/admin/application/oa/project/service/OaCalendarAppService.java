package org.flowengine.admin.application.oa.project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.CalendarEventQueryDTO;
import org.flowengine.admin.application.oa.project.dto.CalendarEventSaveRequest;
import org.flowengine.admin.application.oa.project.dto.CalendarEventVO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;
import org.flowengine.community.domain.repository.oa.CalendarEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261106-chenweihua-个人日历应用服务
 *
 * 依赖：CalendarEventRepository（domain 接口，实现在 community-infrastructure）
 * 被依赖：OaCalendarController
 * 约束：
 *  1. 只注入 Repository 接口，不出现 *Mapper；
 *  2. 时间一律按本地时间字符串（yyyy-MM-dd HH:mm:ss）进出，不做时区换算；
 *  3. 重复事件在查询窗口内展开，编辑/删除作用于整个序列 —— 与主流日历「改重复日程=改系列」一致；
 *  4. 单次查询窗口上限 366 天，避免异常参数把展开量放大。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class OaCalendarAppService {

    /** 查询窗口上限：366 天（含端点），覆盖闰年整年 */
    private static final long MAX_RANGE_DAYS = 366;

    /** 单个重复序列在窗口内的最大展开次数：窗口最多 366 天，每日重复也只需 367 条 */
    private static final int MAX_OCCURRENCES = 367;

    /** 标题长度上限，与表结构 varchar(200) 对齐 */
    private static final int MAX_TITLE_LENGTH = 200;

    /** 地点长度上限，与表结构 varchar(200) 对齐 */
    private static final int MAX_LOCATION_LENGTH = 200;

    /** 备注长度上限，与两端编辑器的 maxlength 对齐（列为 TEXT，限制只防滥用） */
    private static final int MAX_CONTENT_LENGTH = 500;

    /** 提醒范围：0 ~ 7 天（分钟） */
    private static final int MAX_REMIND_MINUTES = 7 * 24 * 60;

    private static final DateTimeFormatter LOCAL_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 入参兼容「有秒 / 无秒」两种写法（移动端时间选择器不一定给秒） */
    private static final DateTimeFormatter FLEXIBLE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[:ss]");

    private static final String TYPE_PERSONAL = "personal";
    private static final String RULE_NONE = "NONE";

    private static final Set<String> EVENT_TYPES = Set.of("personal", "meeting", "task", "birthday", "holiday");
    private static final Map<String, String> TYPE_NAMES = Map.of(
        "personal", "日程",
        "meeting", "会议",
        "task", "任务",
        "birthday", "生日",
        "holiday", "节假日"
    );
    private static final Map<String, String> TYPE_COLORS = Map.of(
        "personal", "#0E62FF",
        "meeting", "#FF782B",
        "task", "#00B996",
        "birthday", "#EB2F96",
        "holiday", "#FF434D"
    );

    private final CalendarEventRepository calendarEventRepository;

    /**
     * 查询窗口内的个人日程（含重复事件展开）。
     *
     * @param userId 当前登录用户
     * @param query  查询条件（startTime/endTime/keyword/eventType）
     */
    @Transactional(readOnly = true)
    public List<CalendarEventVO> listEvents(Long userId, CalendarEventQueryDTO query) {        requireUser(userId);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime rangeStart = parseTimeOrDefault(
            query == null ? null : query.getStartTime(),
            now.toLocalDate().withDayOfMonth(1).atStartOfDay()
        );
        LocalDateTime rangeEnd = parseTimeOrDefault(
            query == null ? null : query.getEndTime(),
            rangeStart.plusMonths(1)
        );
        validateRange(rangeStart, rangeEnd);

        String keyword = normalizeKeyword(query == null ? null : query.getKeyword());
        String eventType = normalizeEventType(query == null ? null : query.getEventType(), false);

        List<CalendarEventVO> result = new ArrayList<>();
        Set<String> recurringSeriesIds = new HashSet<>();

        // 1) 非重复事件：区间重叠即命中（跨天事件不能只看 start_time）
        for (CalendarEvent event : calendarEventRepository.findByUserIdAndRange(userId, rangeStart, rangeEnd)) {
            if (isRecurring(event)) {
                // 序列本身也落在窗口内，交给下面的展开逻辑统一产出，避免同一条日程出现两次
                recurringSeriesIds.add(String.valueOf(event.getId()));
                continue;
            }
            result.add(toVO(event, event.getStartTime(), event.getEndTime(), false));
        }

        // 2) 重复事件：从序列起点按规则展开到窗口（起点晚于窗口终点的序列不可能命中，SQL 已截断）
        for (CalendarEvent series : calendarEventRepository.findRecurringByUserId(userId, rangeEnd)) {
            // 区间查询已覆盖到的序列也要展开：窗口可能命中第 N 次发生而不是首次
            recurringSeriesIds.add(String.valueOf(series.getId()));
            expandSeries(series, rangeStart, rangeEnd, result);
        }
        log.debug("日历查询: userId={}, range=[{}, {}], recurringSeries={}, rows={}",
            userId, rangeStart, rangeEnd, recurringSeriesIds.size(), result.size());

        return result.stream()
            .filter(item -> matchesEventType(item, eventType))
            .filter(item -> matchesKeyword(item, keyword))
            // startTime 是定长本地时间串，字典序即时间序；null 兜底到最后
            .sorted(Comparator.comparing(CalendarEventVO::getStartTime, Comparator.nullsLast(String::compareTo)))
            .toList();
    }

    /**
     * 查询单条日程详情。
     */
    @Transactional(readOnly = true)
    public CalendarEventVO getEvent(Long userId, String id) {
        CalendarEvent event = requireOwnedEvent(userId, id);
        return toVO(event, event.getStartTime(), event.getEndTime(), isRecurring(event));
    }

    /**
     * 新建日程。
     */
    public CalendarEventVO createEvent(Long userId, CalendarEventSaveRequest request) {
        requireUser(userId);
        CalendarEventSaveRequest payload = requirePayload(request);
        String title = requireTitle(payload.getTitle());

        LocalDateTime start = parseRequiredTime(payload.getStartTime(), "开始时间");
        LocalDateTime end = parseOptionalTime(payload.getEndTime(), "结束时间");
        boolean allDay = Boolean.TRUE.equals(payload.getAllDay());
        start = normalizeAllDayStart(start, allDay);
        end = normalizeEnd(start, end, allDay);
        validateTimeOrder(start, end);

        CalendarEvent event = CalendarEvent.create(userId, title, start, end, normalizeEventType(payload.getEventType(), true));
        applyEditableFields(event, payload, start, end, allDay);
        // OaBasePO 覆写基类字段时未保留 @TableField(fill=...)，MP 自动填充不会生效，
        // 因此创建/更新时间与操作人在应用层显式赋值。
        LocalDateTime now = LocalDateTime.now();
        String operator = String.valueOf(userId);
        event.setCreateBy(operator);
        event.setCreateTime(now);
        event.setUpdateBy(operator);
        event.setUpdateTime(now);
        CalendarEvent saved = calendarEventRepository.save(event);
        log.info("创建日程: userId={}, id={}, title={}", userId, saved.getId(), saved.getTitle());
        return toVO(saved, saved.getStartTime(), saved.getEndTime(), isRecurring(saved));
    }

    /**
     * 编辑日程（重复事件修改整个序列）。
     */
    public CalendarEventVO updateEvent(Long userId, String id, CalendarEventSaveRequest request) {
        CalendarEvent existing = requireOwnedEvent(userId, id);
        CalendarEventSaveRequest payload = requirePayload(request);

        String title = requireTitle(payload.getTitle());
        LocalDateTime start = parseRequiredTime(payload.getStartTime(), "开始时间");
        LocalDateTime end = parseOptionalTime(payload.getEndTime(), "结束时间");
        boolean allDay = Boolean.TRUE.equals(payload.getAllDay());
        start = normalizeAllDayStart(start, allDay);
        end = normalizeEnd(start, end, allDay);
        validateTimeOrder(start, end);

        existing.setTitle(title);
        existing.setStartTime(start);
        existing.setEndTime(end);
        existing.setEventType(normalizeEventType(payload.getEventType(), true));
        applyEditableFields(existing, payload, start, end, allDay);
        existing.setUpdateBy(String.valueOf(userId));
        existing.setUpdateTime(LocalDateTime.now());
        CalendarEvent saved = calendarEventRepository.save(existing);
        log.info("编辑日程: userId={}, id={}, title={}", userId, saved.getId(), saved.getTitle());
        return toVO(saved, saved.getStartTime(), saved.getEndTime(), isRecurring(saved));
    }

    /**
     * 删除日程（重复事件删除整个序列）。
     */
    public void deleteEvent(Long userId, String id) {
        CalendarEvent existing = requireOwnedEvent(userId, id);
        calendarEventRepository.deleteById(String.valueOf(existing.getId()));
        log.info("删除日程: userId={}, id={}", userId, existing.getId());
    }

    // ==================== 重复事件展开 ====================

    /**
     * 把一个重复序列在窗口内展开成多条「发生」。
     *
     * <p>第 N 次发生的时间用 base.plus(period * N) 计算，而不是逐次累加：
     * 月末日期（1 月 31 日按月重复）逐次累加会漂移成 28 日，乘法计算才能保持日历语义。</p>
     */
    private void expandSeries(CalendarEvent series, LocalDateTime rangeStart, LocalDateTime rangeEnd,
                              List<CalendarEventVO> out) {
        LocalDateTime baseStart = series.getStartTime();
        if (baseStart == null || baseStart.isAfter(rangeEnd)) {
            return;
        }
        Recurrence recurrence = Recurrence.parse(series.getRecurrenceRule());
        if (recurrence == Recurrence.NONE) {
            return;
        }

        Duration duration = series.getEndTime() == null ? Duration.ZERO : Duration.between(baseStart, series.getEndTime());
        long firstIndex = recurrence.estimateIndexBefore(baseStart, rangeStart);
        int produced = 0;
        for (long index = firstIndex; produced < MAX_OCCURRENCES; index++) {
            LocalDateTime occurrenceStart = recurrence.plus(baseStart, index);
            if (occurrenceStart.isAfter(rangeEnd)) {
                break;
            }
            LocalDateTime occurrenceEnd = occurrenceStart.plus(duration);
            if (!occurrenceEnd.isBefore(rangeStart)) {
                out.add(toVO(series, occurrenceStart, occurrenceEnd, true));
                produced++;
            }
        }
    }

    /** 重复频率；expanded 索引计算与推进集中在这里，避免调用处写四份 switch */
    private enum Recurrence {
        NONE,
        DAILY,
        WEEKLY,
        MONTHLY,
        YEARLY;

        static Recurrence parse(String rule) {
            if (rule == null || rule.isBlank()) {
                return NONE;
            }
            String normalized = rule.toUpperCase();
            if (normalized.contains("DAILY")) {
                return DAILY;
            }
            if (normalized.contains("WEEKLY")) {
                return WEEKLY;
            }
            if (normalized.contains("MONTHLY")) {
                return MONTHLY;
            }
            if (normalized.contains("YEARLY") || normalized.contains("ANNUAL")) {
                return YEARLY;
            }
            return NONE;
        }

        /** 第 index 次发生的开始时间（index 从 0 起） */
        LocalDateTime plus(LocalDateTime base, long index) {
            return switch (this) {
                case DAILY -> base.plusDays(index);
                case WEEKLY -> base.plusWeeks(index);
                case MONTHLY -> base.plusMonths(index);
                case YEARLY -> base.plusYears(index);
                default -> base;
            };
        }

        /**
         * 估算「窗口起点之前最后一次发生」的索引，避免从序列首日逐次跳到当前窗口。
         *
         * <p>多减 1 是防御：月末/闰年下界可能比估算值略早，宁可多算一条再被
         * occurrenceEnd 过滤，也不要漏掉跨进窗口的那一次发生。</p>
         */
        long estimateIndexBefore(LocalDateTime base, LocalDateTime target) {
            if (!target.isAfter(base)) {
                return 0;
            }
            long estimate = switch (this) {
                case DAILY -> ChronoUnit.DAYS.between(base, target);
                case WEEKLY -> ChronoUnit.WEEKS.between(base, target);
                case MONTHLY -> ChronoUnit.MONTHS.between(base, target);
                case YEARLY -> ChronoUnit.YEARS.between(base, target);
                default -> 0;
            };
            return Math.max(0, estimate - 1);
        }
    }

    // ==================== 校验与归一化 ====================

    private void requireUser(Long userId) {
        if (userId == null) {
            throw new ServiceException("未获取到登录用户，请重新登录");
        }
    }

    private CalendarEventSaveRequest requirePayload(CalendarEventSaveRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        return request;
    }

    private String requireTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new ServiceException("日程标题不能为空");
        }
        String trimmed = title.trim();
        if (trimmed.length() > MAX_TITLE_LENGTH) {
            // 注意：不能写成 ServiceException(msg, MAX_TITLE_LENGTH)。ServiceException 另有
            // (String message, Integer code) 重载，int 实参会优先匹配它 —— 占位符不替换，
            // 业务码被写成长度常量本身（如 200 表示成功），前端据此判成功，校验形同虚设。
            throw new ServiceException("日程标题不能超过" + MAX_TITLE_LENGTH + "个字符");
        }
        return trimmed;
    }

    private void validateRange(LocalDateTime start, LocalDateTime end) {
        if (!end.isAfter(start)) {
            throw new ServiceException("查询结束时间必须晚于开始时间");
        }
        if (ChronoUnit.DAYS.between(start, end) > MAX_RANGE_DAYS) {
            throw new ServiceException("单次查询时间跨度不能超过" + MAX_RANGE_DAYS + "天");
        }
    }

    private void validateTimeOrder(LocalDateTime start, LocalDateTime end) {
        if (end != null && end.isBefore(start)) {
            throw new ServiceException("结束时间不能早于开始时间");
        }
    }

    /** 全天事件按「当天 00:00:00」落库，避免时区与展示口径在两端各算一次 */
    private LocalDateTime normalizeAllDayStart(LocalDateTime start, boolean allDay) {
        return allDay ? start.toLocalDate().atStartOfDay() : start;
    }

    /** 全天事件的结束时间归一到当天 23:59:59；未填结束时间则与开始同一天 */
    private LocalDateTime normalizeEnd(LocalDateTime start, LocalDateTime end, boolean allDay) {
        if (!allDay) {
            return end;
        }
        LocalDate endDate = end == null ? start.toLocalDate() : end.toLocalDate();
        if (endDate.isBefore(start.toLocalDate())) {
            endDate = start.toLocalDate();
        }
        return endDate.atTime(23, 59, 59);
    }

    private CalendarEvent requireOwnedEvent(Long userId, String id) {
        requireUser(userId);
        Long eventId = parseEventId(id);
        CalendarEvent event = calendarEventRepository.findById(String.valueOf(eventId))
            .orElseThrow(() -> new ServiceException("日程不存在或已删除"));
        if (!userId.equals(event.getUserId())) {
            // 不区分「不存在」与「无权限」，避免通过错误信息探测他人日程ID
            throw new ServiceException("日程不存在或已删除");
        }
        return event;
    }

    private Long parseEventId(String id) {
        if (id == null || id.isBlank()) {
            throw new ServiceException("日程ID不能为空");
        }
        try {
            return Long.valueOf(id.trim());
        } catch (NumberFormatException ex) {
            throw new ServiceException("日程ID格式不正确");
        }
    }

    private LocalDateTime parseTimeOrDefault(String value, LocalDateTime fallback) {
        return value == null || value.isBlank() ? fallback : parseTime(value, "时间");
    }

    private LocalDateTime parseRequiredTime(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("{}不能为空", label);
        }
        return parseTime(value, label);
    }

    private LocalDateTime parseOptionalTime(String value, String label) {
        return value == null || value.isBlank() ? null : parseTime(value, label);
    }

    /**
     * 解析本地时间字符串。
     *
     * <p>兼容日期（yyyy-MM-dd）与带 T 的 ISO 写法：移动端日期选择器只给日期，
     * 让后端统一补零点，前端就不必为「全天/非全天」维护两套拼接逻辑。</p>
     */
    private LocalDateTime parseTime(String value, String label) {
        String trimmed = value.trim();
        try {
            if (trimmed.length() == 10) {
                return LocalDate.parse(trimmed).atStartOfDay();
            }
            String normalized = trimmed.replace('T', ' ');
            if (normalized.length() > 19) {
                normalized = normalized.substring(0, 19);
            }
            return LocalDateTime.parse(normalized, FLEXIBLE_FORMATTER);
        } catch (DateTimeParseException | StringIndexOutOfBoundsException ex) {
            throw new ServiceException("{}格式不正确，应为 yyyy-MM-dd HH:mm:ss", label);
        }
    }

    private String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return "";
        }
        return keyword.trim().toLowerCase();
    }

    private String normalizeEventType(String eventType, boolean defaultPersonal) {
        if (eventType == null || eventType.isBlank()) {
            return defaultPersonal ? TYPE_PERSONAL : null;
        }
        String normalized = eventType.trim().toLowerCase();
        if (!EVENT_TYPES.contains(normalized)) {
            throw new ServiceException("不支持的事件类型: {}", eventType);
        }
        return normalized;
    }

    private String normalizeRecurrenceRule(String rule) {
        Recurrence recurrence = Recurrence.parse(rule);
        return recurrence == Recurrence.NONE ? RULE_NONE : recurrence.name();
    }

    // ==================== 映射 ====================

    /** 把请求里与时间无关的可编辑字段落到聚合根上 */
    private void applyEditableFields(CalendarEvent event, CalendarEventSaveRequest payload,
                                     LocalDateTime start, LocalDateTime end, boolean allDay) {
        event.setAllDay(allDay);
        event.setLocation(normalizeLocation(payload.getLocation()));
        event.setContent(normalizeContent(payload.getContent()));
        event.setRemindMinutes(normalizeRemindMinutes(payload.getRemindMinutes()));
        event.setRecurrenceRule(normalizeRecurrenceRule(payload.getRecurrenceRule()));
        event.setColor(normalizeColor(payload.getColor(), event.getEventType()));
        // 事件结束时间允许为空（瞬时事件），但 CalendarEvent.reschedule 无法表达 null，这里直接赋值
        event.setStartTime(start);
        event.setEndTime(end);
    }

    /** 地点：去空白；空串落库为 null，避免「空字符串地点」参与关键词匹配时产生噪声 */
    private String normalizeLocation(String location) {
        if (location == null || location.isBlank()) {
            return null;
        }
        String trimmed = location.trim();
        if (trimmed.length() > MAX_LOCATION_LENGTH) {
            throw new ServiceException("日程地点不能超过" + MAX_LOCATION_LENGTH + "个字符");
        }
        return trimmed;
    }

    /** 备注：去空白并限制长度，防止绕过前端 maxlength 直接调用接口写入超长内容 */
    private String normalizeContent(String content) {
        if (content == null || content.isBlank()) {
            return null;
        }
        String trimmed = content.trim();
        if (trimmed.length() > MAX_CONTENT_LENGTH) {
            throw new ServiceException("日程备注不能超过" + MAX_CONTENT_LENGTH + "个字符");
        }
        return trimmed;
    }

    private Integer normalizeRemindMinutes(Integer remindMinutes) {
        if (remindMinutes == null) {
            return null;
        }
        if (remindMinutes < 0 || remindMinutes > MAX_REMIND_MINUTES) {
            throw new ServiceException("提醒时间需在0~" + MAX_REMIND_MINUTES + "分钟之间");
        }
        return remindMinutes;
    }

    private String normalizeColor(String color, String eventType) {
        if (color == null || color.isBlank()) {
            return TYPE_COLORS.getOrDefault(eventType, TYPE_COLORS.get(TYPE_PERSONAL));
        }
        String trimmed = color.trim();
        if (!trimmed.matches("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{3})$")) {
            throw new ServiceException("颜色格式不正确，应为 #RRGGBB");
        }
        return trimmed.toUpperCase();
    }

    private boolean isRecurring(CalendarEvent event) {
        return Recurrence.parse(event.getRecurrenceRule()) != Recurrence.NONE;
    }

    private boolean matchesEventType(CalendarEventVO item, String eventType) {
        return eventType == null || eventType.equalsIgnoreCase(item.getEventType());
    }

    private boolean matchesKeyword(CalendarEventVO item, String keyword) {
        if (keyword.isEmpty()) {
            return true;
        }
        return contains(item.getTitle(), keyword)
            || contains(item.getLocation(), keyword)
            || contains(item.getContent(), keyword);
    }

    private boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase().contains(keyword);
    }

    private CalendarEventVO toVO(CalendarEvent event, LocalDateTime start, LocalDateTime end, boolean recurring) {
        CalendarEventVO vo = new CalendarEventVO();
        vo.setId(String.valueOf(event.getId()));
        vo.setSeriesId(String.valueOf(event.getId()));
        // 序列锚点：重复事件的每一次发生都用它回填编辑器，否则编辑第 N 次发生会把整条序列挪到第 N 次
        vo.setSeriesStartTime(formatTime(event.getStartTime()));
        vo.setSeriesEndTime(formatTime(event.getEndTime()));
        vo.setTitle(event.getTitle());
        vo.setContent(event.getContent());
        vo.setStartTime(formatTime(start == null ? event.getStartTime() : start));
        vo.setEndTime(formatTime(end == null ? event.getEndTime() : end));
        vo.setAllDay(Boolean.TRUE.equals(event.getAllDay()));
        String eventType = event.getEventType() == null ? TYPE_PERSONAL : event.getEventType();
        vo.setEventType(eventType);
        vo.setEventTypeName(TYPE_NAMES.getOrDefault(eventType, "日程"));
        vo.setLocation(event.getLocation());
        vo.setColor(normalizeColorQuietly(event.getColor(), eventType));
        vo.setRemindMinutes(event.getRemindMinutes());
        vo.setRecurrenceRule(normalizeRecurrenceRule(event.getRecurrenceRule()));
        vo.setRecurring(recurring);
        vo.setCreateBy(event.getCreateBy());
        vo.setCreateTime(formatTime(event.getCreateTime()));
        vo.setUpdateTime(formatTime(event.getUpdateTime()));
        return vo;
    }

    /** 存量数据可能没有颜色或颜色不合法，读取时降级为类型默认色而不是让整页查询失败 */
    private String normalizeColorQuietly(String color, String eventType) {
        if (color == null || !color.matches("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{3})$")) {
            return TYPE_COLORS.getOrDefault(eventType, TYPE_COLORS.get(TYPE_PERSONAL));
        }
        return color.toUpperCase();
    }

    private String formatTime(LocalDateTime time) {
        return time == null ? null : time.format(LOCAL_FORMATTER);
    }
}
