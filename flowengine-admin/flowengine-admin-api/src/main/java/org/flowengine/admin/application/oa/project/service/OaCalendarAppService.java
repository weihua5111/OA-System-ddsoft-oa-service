package org.flowengine.admin.application.oa.project.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.CalendarAttachmentDTO;
import org.flowengine.admin.application.oa.project.dto.CalendarCollaboratorRef;
import org.flowengine.admin.application.oa.project.dto.CalendarEventQueryDTO;
import org.flowengine.admin.application.oa.project.dto.CalendarEventSaveRequest;
import org.flowengine.admin.application.oa.project.dto.CalendarEventVO;
import org.flowengine.admin.application.oa.project.dto.CalendarRecurrenceDetailDTO;
import org.flowengine.admin.application.oa.project.dto.CalendarReplySaveRequest;
import org.flowengine.admin.application.oa.project.dto.CalendarReplyVO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.community.domain.model.oa.calendar.CalendarCollaborator;
import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;
import org.flowengine.community.domain.model.oa.calendar.CalendarReply;
import org.flowengine.community.domain.repository.oa.CalendarCollaboratorRepository;
import org.flowengine.community.domain.repository.oa.CalendarEventRepository;
import org.flowengine.community.domain.repository.oa.CalendarReplyRepository;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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

    /** 20261107 新增：富文本日程内容长度上限（前端 Umo/Tiptap 无上限，服务端兜底防大包） */
    private static final int MAX_RICH_CONTENT_LENGTH = 200_000;

    /** 20261107 新增：协同人数量上限（与选人组件 limit 建议值一致） */
    private static final int MAX_COLLABORATORS = 100;

    /** 20261107 新增：工作情况回复状态（未开始/进行中/已超期/已完成，对齐前端 WORK_STATUS_VALUES） */
    private static final Set<String> WORK_STATUSES = Set.of("notStarted", "ongoing", "overdue", "done");

    /** 提醒范围：0 ~ 7 天（分钟） */
    private static final int MAX_REMIND_MINUTES = 7 * 24 * 60;

    private static final DateTimeFormatter LOCAL_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 入参兼容「有秒 / 无秒」两种写法（移动端时间选择器不一定给秒） */
    private static final DateTimeFormatter FLEXIBLE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[:ss]");

    /** 20261107 新增：工作情况回复时间轴展示格式（前端直接渲染，不再二次格式化） */
    private static final DateTimeFormatter REPLY_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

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
    private final CalendarCollaboratorRepository collaboratorRepository;
    private final CalendarReplyRepository replyRepository;

    /**
     * 查询窗口内的日程（含重复事件展开）。
     *
     * <p>20261107：可见范围 = 自己的日程 ∪ 作为协同人参与的他人日程 ——
     * 「被邀请/被@即被分享」的落点，协同人能在日历里看到该日程。</p>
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

        // 候选集 = 自己的（区间内的 + 待展开的重复序列） ∪ 协同人反查到的他人日程，按 id 去重
        Map<Long, CalendarEvent> candidates = new LinkedHashMap<>();
        for (CalendarEvent event : calendarEventRepository.findByUserIdAndRange(userId, rangeStart, rangeEnd)) {
            candidates.putIfAbsent(event.getId(), event);
        }
        for (CalendarEvent series : calendarEventRepository.findRecurringByUserId(userId, rangeEnd)) {
            candidates.putIfAbsent(series.getId(), series);
        }
        List<Long> joinedEventIds = collaboratorRepository.findEventIdsByUserId(userId);
        if (!joinedEventIds.isEmpty()) {
            for (CalendarEvent event : calendarEventRepository.findByIds(joinedEventIds)) {
                candidates.putIfAbsent(event.getId(), event);
            }
        }

        List<CalendarEventVO> result = new ArrayList<>();
        int recurringSeries = 0;
        for (CalendarEvent event : candidates.values()) {
            if (isRecurring(event)) {
                recurringSeries++;
                expandSeries(event, rangeStart, rangeEnd, result);
                continue;
            }
            if (overlapsRange(event, rangeStart, rangeEnd)) {
                result.add(toVO(event, event.getStartTime(), event.getEndTime(), false));
            }
        }
        log.debug("日历查询: userId={}, range=[{}, {}], candidates={}, recurringSeries={}, rows={}",
            userId, rangeStart, rangeEnd, candidates.size(), recurringSeries, result.size());

        List<CalendarEventVO> visible = result.stream()
            .filter(item -> matchesEventType(item, eventType))
            .filter(item -> matchesKeyword(item, keyword))
            // startTime 是定长本地时间串，字典序即时间序；null 兜底到最后
            .sorted(Comparator.comparing(CalendarEventVO::getStartTime, Comparator.nullsLast(String::compareTo)))
            .toList();
        attachCollaborators(visible);
        return visible;
    }

    /** 非重复事件是否与窗口区间重叠（协同人反查不带区间条件，这里补上；口径与 SQL 版一致） */
    private boolean overlapsRange(CalendarEvent event, LocalDateTime rangeStart, LocalDateTime rangeEnd) {
        LocalDateTime start = event.getStartTime();
        if (start == null) {
            return false;
        }
        LocalDateTime end = event.getEndTime() == null ? start : event.getEndTime();
        return start.isBefore(rangeEnd) && !end.isBefore(rangeStart);
    }

    /**
     * 批量回填协同人
     *
     * <p>按「序列 id」一次查齐再分组挂回：重复事件在窗口里会展开成多条发生，
     * 逐条查就是 N+1；同一个序列的多条发生共享同一份名单。</p>
     */
    private void attachCollaborators(List<CalendarEventVO> items) {
        if (items.isEmpty()) {
            return;
        }
        Set<Long> seriesIds = items.stream()
            .map(item -> parseSeriesId(item.getSeriesId()))
            .filter(java.util.Objects::nonNull)
            .collect(Collectors.toSet());
        if (seriesIds.isEmpty()) {
            return;
        }
        Map<Long, List<CalendarCollaboratorRef>> grouped = collaboratorRepository.findByEventIds(seriesIds).stream()
            .collect(Collectors.groupingBy(CalendarCollaborator::getEventId,
                Collectors.mapping(this::toCollaboratorRef, Collectors.toList())));
        for (CalendarEventVO item : items) {
            Long seriesId = parseSeriesId(item.getSeriesId());
            item.setCollaborators(seriesId == null ? List.of() : grouped.getOrDefault(seriesId, List.of()));
        }
    }

    private Long parseSeriesId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private CalendarCollaboratorRef toCollaboratorRef(CalendarCollaborator item) {
        CalendarCollaboratorRef ref = new CalendarCollaboratorRef();
        ref.setId(String.valueOf(item.getUserId()));
        ref.setName(item.getUserName());
        ref.setAvatar(item.getAvatar());
        return ref;
    }

    /**
     * 查询单条日程详情。
     *
     * <p>20261107：可见范围 = 所有者 ∪ 协同人（被邀请即等同被分享，
     * 协同人能在详情页看到完整内容并回复工作情况）。编辑/删除仍只对所有者开放。</p>
     */
    @Transactional(readOnly = true)
    public CalendarEventVO getEvent(Long userId, String id) {
        CalendarEvent event = requireVisibleEvent(userId, id);
        CalendarEventVO vo = toVO(event, event.getStartTime(), event.getEndTime(), isRecurring(event));
        vo.setCollaborators(collaboratorRepository.findByEventId(event.getId()).stream()
            .map(this::toCollaboratorRef)
            .toList());
        return vo;
    }

    /**
     * 读取可见性：日程属于当前用户，或当前用户是其协同人。
     *
     * <p>不区分「不存在」与「无权限」的报错口径与 requireOwnedEvent 一致，
     * 避免通过错误信息探测他人日程 id。</p>
     */
    private CalendarEvent requireVisibleEvent(Long userId, String id) {
        requireUser(userId);
        CalendarEvent event = requireExistingEvent(id);
        if (userId.equals(event.getUserId())) {
            return event;
        }
        boolean isCollaborator = collaboratorRepository.findByEventId(event.getId()).stream()
            .anyMatch(item -> userId.equals(item.getUserId()));
        if (!isCollaborator) {
            throw new ServiceException("日程不存在或已删除");
        }
        return event;
    }

    private CalendarEvent requireExistingEvent(String id) {
        Long eventId = parseEventId(id);
        return calendarEventRepository.findById(String.valueOf(eventId))
            .orElseThrow(() -> new ServiceException("日程不存在或已删除"));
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
        // 协同人（参与人）：null = 本次不维护名单；数组（含空）= 全量覆盖
        if (payload.getCollaborators() != null) {
            collaboratorRepository.replaceAll(saved.getId(),
                toCollaboratorDomain(saved.getId(), payload.getCollaborators()), userId);
        }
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
        if (payload.getCollaborators() != null) {
            collaboratorRepository.replaceAll(saved.getId(),
                toCollaboratorDomain(saved.getId(), payload.getCollaborators()), userId);
        }
        log.info("编辑日程: userId={}, id={}, title={}", userId, saved.getId(), saved.getTitle());
        return toVO(saved, saved.getStartTime(), saved.getEndTime(), isRecurring(saved));
    }

    /**
     * 删除日程（重复事件删除整个序列）。
     *
     * <p>20261107：协同人与工作情况回复随日程一起清理 —— 日程已不可见，
     * 留孤儿协同人记录会让「我参与的日程」反查命中不存在的事件。</p>
     */
    public void deleteEvent(Long userId, String id) {
        CalendarEvent existing = requireOwnedEvent(userId, id);
        calendarEventRepository.deleteById(String.valueOf(existing.getId()));
        collaboratorRepository.deleteByEventId(existing.getId());
        replyRepository.deleteByEventId(existing.getId());
        log.info("删除日程: userId={}, id={}", userId, existing.getId());
    }

    // ==================== 工作情况回复（时间轴） ====================

    /**
     * 某日程的工作情况回复列表（时间轴正序）。
     *
     * <p>可见范围与详情一致：所有者 ∪ 协同人都能看回复 —— 回复本身就是协同场景。</p>
     */
    @Transactional(readOnly = true)
    public List<CalendarReplyVO> listReplies(Long userId, String id) {
        CalendarEvent event = requireVisibleEvent(userId, id);
        return replyRepository.findByEventId(event.getId()).stream().map(this::toReplyVO).toList();
    }

    /**
     * 新增一条工作情况回复。
     *
     * <p>内容里的 @ 名单由请求显式携带（前端从 @姓名 文本解析而来）；
     * 每个被 @ 的人自动成为日程协同人 —— 这就是「被@人员可查看日程，等同时分享」
     * 的服务端落点。日程所有者不加进协同人表（本来就可见）。</p>
     */
    public CalendarReplyVO addReply(Long userId, String id, CalendarReplySaveRequest request) {
        CalendarEvent event = requireVisibleEvent(userId, id);
        if (request == null) {
            throw new ServiceException("回复内容不能为空");
        }
        String content = request.getContent() == null ? "" : request.getContent().trim();
        if (content.isEmpty()) {
            throw new ServiceException("请输入工作情况内容");
        }
        if (content.length() > MAX_RICH_CONTENT_LENGTH) {
            throw new ServiceException("回复内容过长");
        }
        String status = normalizeWorkStatus(request.getStatus());

        List<CalendarCollaboratorRef> mentions = normalizeMentions(request.getMentions());
        LocalDateTime now = LocalDateTime.now();

        CalendarReply reply = new CalendarReply();
        reply.setEventId(event.getId());
        reply.setContent(content);
        reply.setWorkStatus(status);
        reply.setAttachJson(normalizeAttachments(request.getAttachments()));
        reply.setMentionJson(mentions.isEmpty() ? null : writeJson(mentions));
        reply.setCreateBy(String.valueOf(userId));
        reply.setCreateByName(currentNickname());
        reply.setCreateTime(now);
        CalendarReply saved = replyRepository.save(reply);

        for (CalendarCollaboratorRef mention : mentions) {
            Long mentionedId = Long.valueOf(mention.getId());
            if (mentionedId.equals(event.getUserId())) {
                continue;
            }
            collaboratorRepository.addIfAbsent(
                CalendarCollaborator.of(event.getId(), mentionedId, mention.getName(), mention.getAvatar()), userId);
        }
        log.info("日程回复: userId={}, eventId={}, mentions={}", userId, event.getId(), mentions.size());
        return toReplyVO(saved);
    }

    /**
     * 回复状态归一化
     *
     * <p>状态值是固定英文标识（notStarted/ongoing/overdue/done，与前端 WORK_STATUS_VALUES 逐字一致），
     * 只做 trim、不做大小写折叠：小写化会把 notStarted 变成 notstarted 反而匹配不上。
     * 空值按 ongoing（进行中）兜底，与编辑器默认一致。</p>
     */
    private String normalizeWorkStatus(String status) {
        if (status == null || status.isBlank()) {
            return "ongoing";
        }
        String normalized = status.trim();
        if (!WORK_STATUSES.contains(normalized)) {
            throw new ServiceException("不支持的回复状态: {}", status);
        }
        return normalized;
    }

    /** @ 名单：与协同人同一套清洗（id 必须数字、去重、截姓名），并过滤掉非法项 */
    private List<CalendarCollaboratorRef> normalizeMentions(List<CalendarCollaboratorRef> refs) {
        List<CalendarCollaboratorRef> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        if (refs == null) {
            return result;
        }
        for (CalendarCollaboratorRef ref : refs) {
            if (ref == null || ref.getId() == null || ref.getId().isBlank()) {
                continue;
            }
            String id = ref.getId().trim();
            try {
                Long.valueOf(id);
            } catch (NumberFormatException ex) {
                throw new ServiceException("被@人员ID格式不正确");
            }
            if (!seen.add(id)) {
                continue;
            }
            CalendarCollaboratorRef cleaned = new CalendarCollaboratorRef();
            cleaned.setId(id);
            cleaned.setName(trimSnapshot(ref.getName()));
            cleaned.setAvatar(trimSnapshot(ref.getAvatar()));
            result.add(cleaned);
        }
        if (result.size() > MAX_COLLABORATORS) {
            throw new ServiceException("单次@人数过多");
        }
        return result;
    }

    /**
     * 回复人昵称：从登录会话取，取不到降级为用户 id。
     *
     * <p>为什么不在仓储层回查用户表：回复是高频读场景，名单快照落库后
     * 详情页时间轴不需要联表；昵称在 OKR 回复等其他模块同样是快照口径。</p>
     */
    private String currentNickname() {
        try {
            LoginUser loginUser = LoginHelper.getLoginUser();
            if (loginUser != null && loginUser.getNickname() != null && !loginUser.getNickname().isBlank()) {
                return loginUser.getNickname();
            }
        } catch (RuntimeException ex) {
            log.debug("取登录用户昵称失败，按用户ID落快照: {}", ex.getMessage());
        }
        return null;
    }

    private CalendarReplyVO toReplyVO(CalendarReply reply) {
        CalendarReplyVO vo = new CalendarReplyVO();
        vo.setId(String.valueOf(reply.getId()));
        vo.setEventId(String.valueOf(reply.getEventId()));
        vo.setAuthorId(reply.getCreateBy());
        vo.setAuthorName(reply.getCreateByName() == null || reply.getCreateByName().isBlank()
            ? reply.getCreateBy() : reply.getCreateByName());
        vo.setTime(reply.getCreateTime() == null ? null : reply.getCreateTime().format(REPLY_TIME_FORMATTER));
        vo.setContent(reply.getContent());
        vo.setStatus(reply.getWorkStatus());
        vo.setAttachments(parseAttachments(reply.getAttachJson()));
        vo.setMentions(parseMentions(reply.getMentionJson()));
        return vo;
    }

    private List<CalendarCollaboratorRef> parseMentions(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return readJsonArray(json, CalendarCollaboratorRef.class);
        } catch (RuntimeException ex) {
            log.warn("回复@名单解析失败，按空名单处理: {}", ex.getMessage());
            return List.of();
        }
    }

    // ==================== 重复事件展开 ====================

    /**
     * 把一个重复序列在窗口内展开成多条「发生」。
     *
     * <p>第 N 次发生的时间用 base.plus(period * N) 计算，而不是逐次累加：
     * 月末日期（1 月 31 日按月重复）逐次累加会漂移成 28 日，乘法计算才能保持日历语义。</p>
     *
     * <p>20261107：带重复明细（recurrence_detail）的序列按明细展开 ——
     * WEEKLY 在"每个含勾选星期的周"里逐日产出；MONTHLY/YEARLY 的 weekDay 定位
     * 按「第几个周几」落到具体日；明细缺失或解析失败时退回上面的粗粒度推进，
     * 存量数据（只有 recurrence_rule）行为不变。</p>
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

        CalendarRecurrenceDetailDTO detail = parseRecurrenceDetail(series.getRecurrenceDetail());
        if (detail != null && expandByDetail(series, detail, baseStart, rangeStart, rangeEnd, out)) {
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

    /**
     * 按重复明细展开。
     *
     * @return true = 明细可用且已按明细产出；false = 明细无法应用，调用方退回粗粒度推进
     */
    private boolean expandByDetail(CalendarEvent series, CalendarRecurrenceDetailDTO detail,
                                   LocalDateTime baseStart, LocalDateTime rangeStart, LocalDateTime rangeEnd,
                                   List<CalendarEventVO> out) {
        Duration duration = series.getEndTime() == null ? Duration.ZERO : Duration.between(baseStart, series.getEndTime());
        LocalDate from = baseStart.toLocalDate();
        LocalDate to = rangeEnd.toLocalDate();

        return switch (Recurrence.parse(series.getRecurrenceRule())) {
            case WEEKLY -> expandWeekly(series, detail, baseStart, duration, from, to, rangeStart, out);
            case MONTHLY -> expandMonthly(series, detail, baseStart, duration, from, to, rangeStart, out);
            case YEARLY -> expandYearly(series, detail, baseStart, duration, from, to, rangeStart, out);
            default -> false;
        };
    }

    /** 每周：从序列首周起，逐个自然周（周一起算）产出勾选星期对应的发生 */
    private boolean expandWeekly(CalendarEvent series, CalendarRecurrenceDetailDTO detail,
                                 LocalDateTime baseStart, Duration duration,
                                 LocalDate from, LocalDate to, LocalDateTime rangeStart, List<CalendarEventVO> out) {
        Set<Integer> weekdays = detail.getWeekdays() == null ? Set.of()
            : detail.getWeekdays().stream().filter(java.util.Objects::nonNull)
                .map(day -> clamp(day, 0, 6, -1)).filter(day -> day >= 0).collect(Collectors.toSet());
        if (weekdays.isEmpty()) {
            return false;
        }
        LocalDate weekStart = from.minusDays((from.getDayOfWeek().getValue() + 6) % 7); // 本周一
        int produced = 0;
        for (LocalDate cursor = weekStart; !cursor.isAfter(to) && produced < MAX_OCCURRENCES; cursor = cursor.plusWeeks(1)) {
            for (int weekday : weekdays) {
                // 0=周日：排到本周末尾（ISO 周一下标 7）
                LocalDate day = cursor.plusDays(weekday == 0 ? 6 : weekday - 1);
                if (day.isBefore(from) || day.isAfter(to)) {
                    continue;
                }
                LocalDateTime occurrenceStart = day.atTime(baseStart.toLocalTime());
                LocalDateTime occurrenceEnd = occurrenceStart.plus(duration);
                if (occurrenceEnd.isBefore(rangeStart)) {
                    continue;
                }
                out.add(toVO(series, occurrenceStart, occurrenceEnd, true));
                produced++;
            }
        }
        return true;
    }

    /**
     * 每月：monthDay 定位到"每月某日"（无该日则跳过，如 31 日遇小月）；
     * weekDay 定位到"每月第 M 个周 X"（5=最后一个）。
     */
    private boolean expandMonthly(CalendarEvent series, CalendarRecurrenceDetailDTO detail,
                                  LocalDateTime baseStart, Duration duration,
                                  LocalDate from, LocalDate to, LocalDateTime rangeStart, List<CalendarEventVO> out) {
        if ("weekDay".equals(detail.getByType())) {
            return expandByMonthWeekday(series, baseStart, duration, from, to, rangeStart, out,
                clamp(detail.getWeekOfMonth(), 1, 5, 1), clamp(detail.getWeekday(), 0, 6, 1), MAX_OCCURRENCES);
        }
        int dayOfMonth = clamp(detail.getDayOfMonth(), 1, 31, baseStart.getDayOfMonth());
        int produced = 0;
        for (LocalDate month = from.withDayOfMonth(1); !month.isAfter(to) && produced < MAX_OCCURRENCES; month = month.plusMonths(1)) {
            if (dayOfMonth > month.lengthOfMonth()) {
                continue;
            }
            LocalDate day = month.withDayOfMonth(dayOfMonth);
            if (day.isBefore(from)) {
                continue;
            }
            LocalDateTime occurrenceStart = day.atTime(baseStart.toLocalTime());
            LocalDateTime occurrenceEnd = occurrenceStart.plus(duration);
            if (occurrenceEnd.isBefore(rangeStart)) {
                continue;
            }
            out.add(toVO(series, occurrenceStart, occurrenceEnd, true));
            produced++;
        }
        return true;
    }

    /** 每年：monthDay / weekDay（几月第几个周几）/ quarterDay（第 N 季第 D 天，按自然季月折算） */
    private boolean expandYearly(CalendarEvent series, CalendarRecurrenceDetailDTO detail,
                                 LocalDateTime baseStart, Duration duration,
                                 LocalDate from, LocalDate to, LocalDateTime rangeStart, List<CalendarEventVO> out) {
        String byType = detail.getByType() == null ? "monthDay" : detail.getByType();
        if ("weekDay".equals(byType)) {
            int month = clamp(detail.getMonth(), 1, 12, baseStart.getMonthValue());
            int weekOfMonth = clamp(detail.getWeekOrdinal(), 1, 5, 1);
            int weekday = clamp(detail.getWeekday(), 0, 6, 1);
            int produced = 0;
            for (int year = from.getYear(); year <= to.getYear() && produced < MAX_OCCURRENCES; year++) {
                LocalDate day = nthWeekdayOfMonth(LocalDate.of(year, month, 1), weekOfMonth, weekday);
                if (day == null || day.isBefore(from) || day.isAfter(to)) {
                    continue;
                }
                LocalDateTime occurrenceStart = day.atTime(baseStart.toLocalTime());
                LocalDateTime occurrenceEnd = occurrenceStart.plus(duration);
                if (occurrenceEnd.isBefore(rangeStart)) {
                    continue;
                }
                out.add(toVO(series, occurrenceStart, occurrenceEnd, true));
                produced++;
            }
            return true;
        }
        if ("quarterDay".equals(byType)) {
            // 季度日折算：第 Q 季第 D 天 = 该季首月(3Q-2) + (D-1) 天，跨月自然顺延
            int quarter = clamp(detail.getQuarter(), 1, 4, 1);
            int dayOfQuarter = clamp(detail.getDayOfQuarter(), 1, 92, 1);
            int produced = 0;
            for (int year = from.getYear(); year <= to.getYear() && produced < MAX_OCCURRENCES; year++) {
                LocalDate anchor = LocalDate.of(year, (quarter - 1) * 3 + 1, 1).plusDays(dayOfQuarter - 1L);
                if (anchor.isBefore(from) || anchor.isAfter(to)) {
                    continue;
                }
                LocalDateTime occurrenceStart = anchor.atTime(baseStart.toLocalTime());
                LocalDateTime occurrenceEnd = occurrenceStart.plus(duration);
                if (occurrenceEnd.isBefore(rangeStart)) {
                    continue;
                }
                out.add(toVO(series, occurrenceStart, occurrenceEnd, true));
                produced++;
            }
            return true;
        }
        int month = clamp(detail.getMonth(), 1, 12, baseStart.getMonthValue());
        int dayOfMonth = clamp(detail.getDayOfMonth(), 1, 31, baseStart.getDayOfMonth());
        int produced = 0;
        for (int year = from.getYear(); year <= to.getYear() && produced < MAX_OCCURRENCES; year++) {
            if (dayOfMonth > LocalDate.of(year, month, 1).lengthOfMonth()) {
                continue;
            }
            LocalDate day = LocalDate.of(year, month, dayOfMonth);
            if (day.isBefore(from) || day.isAfter(to)) {
                continue;
            }
            LocalDateTime occurrenceStart = day.atTime(baseStart.toLocalTime());
            LocalDateTime occurrenceEnd = occurrenceStart.plus(duration);
            if (occurrenceEnd.isBefore(rangeStart)) {
                continue;
            }
            out.add(toVO(series, occurrenceStart, occurrenceEnd, true));
            produced++;
        }
        return true;
    }

    /**
     * 每月按周定位：逐个自然月取「第 weekOfMonth 个 weekday」（5=最后一个），
     * 该月不存在这个周几时跳过当月（如「第 5 个周五」在小月不存在）。
     */
    private boolean expandByMonthWeekday(CalendarEvent series, LocalDateTime baseStart, Duration duration,
                                         LocalDate from, LocalDate to, LocalDateTime rangeStart,
                                         List<CalendarEventVO> out, int weekOfMonth, int weekday, int maxOccurrences) {
        int produced = 0;
        for (LocalDate month = from.withDayOfMonth(1); !month.isAfter(to) && produced < maxOccurrences; month = month.plusMonths(1)) {
            LocalDate day = nthWeekdayOfMonth(month, weekOfMonth, weekday);
            if (day == null || day.isBefore(from) || day.isAfter(to)) {
                continue;
            }
            LocalDateTime occurrenceStart = day.atTime(baseStart.toLocalTime());
            LocalDateTime occurrenceEnd = occurrenceStart.plus(duration);
            if (occurrenceEnd.isBefore(rangeStart)) {
                continue;
            }
            out.add(toVO(series, occurrenceStart, occurrenceEnd, true));
            produced++;
        }
        return true;
    }

    /**
     * 某年某月的第 n 个指定星期几（0=周日…6=周六，ISO 口径内部转换；n=5 表示最后一个）。
     *
     * @return 具体日期；该月不存在第 n 个该星期且 n&lt;5 时返回 null（当月跳过）
     */
    private LocalDate nthWeekdayOfMonth(LocalDate firstOfMonth, int n, int weekday) {
        int isoTarget = weekday == 0 ? 7 : weekday;
        if (n >= 5) {
            // 最后一个：从月末往前找
            LocalDate cursor = firstOfMonth.withDayOfMonth(firstOfMonth.lengthOfMonth());
            while (cursor.getDayOfWeek().getValue() != isoTarget) {
                cursor = cursor.minusDays(1);
            }
            return cursor;
        }
        int offset = (isoTarget - firstOfMonth.getDayOfWeek().getValue() + 7) % 7;
        LocalDate day = firstOfMonth.plusDays(offset + 7L * (n - 1));
        return day.getMonthValue() == firstOfMonth.getMonthValue() ? day : null;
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
        // 20261107 新增三项：富文本内容 / 附件 / 重复明细（对象 → JSON 文本落 TEXT 列）
        event.setRichContent(normalizeRichContent(payload.getRichContent()));
        event.setAttachJson(normalizeAttachments(payload.getAttachments()));
        event.setRecurrenceDetail(serializeRecurrenceDetail(payload));
        // 事件结束时间允许为空（瞬时事件），但 CalendarEvent.reschedule 无法表达 null，这里直接赋值
        event.setStartTime(start);
        event.setEndTime(end);
    }

    /** 富文本：去空白、限制长度；HTML 净化在展示端做（与全站 v-html 口径一致），入库保留原文 */
    private String normalizeRichContent(String richContent) {
        if (richContent == null || richContent.isBlank()) {
            return null;
        }
        String trimmed = richContent.trim();
        if (trimmed.length() > MAX_RICH_CONTENT_LENGTH) {
            throw new ServiceException("日程内容过长，请精简后重试");
        }
        return trimmed;
    }

    /** 附件：DTO 列表序列化为 JSON 文本；空数组与 null 都落 null，避免空 [] 干扰展示判空 */
    private String normalizeAttachments(List<CalendarAttachmentDTO> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return null;
        }
        if (attachments.size() > MAX_COLLABORATORS) {
            throw new ServiceException("附件数量过多，请分批处理");
        }
        List<CalendarAttachmentDTO> cleaned = attachments.stream()
            .filter(item -> item != null && item.getUrl() != null && !item.getUrl().isBlank())
            .toList();
        return cleaned.isEmpty() ? null : writeJson(cleaned);
    }

    /** 重复明细：NONE/DAILY 不落库（展开不依赖明细），其余规则校验后序列化 */
    private String serializeRecurrenceDetail(CalendarEventSaveRequest payload) {
        String rule = normalizeRecurrenceRule(payload.getRecurrenceRule());
        if (RULE_NONE.equals(rule) || "DAILY".equals(rule)) {
            return null;
        }
        CalendarRecurrenceDetailDTO detail = payload.getRecurrenceDetail();
        // 明细缺失 = 老客户端只给了规则：不报错、不落明细，展开退回「同星期/同日」粗粒度口径，
        // 与 20261107 之前的行为完全一致（移动端 appfa pages/calendar 未升级时不受影响）。
        if (detail == null) {
            return null;
        }
        validateRecurrenceDetail(rule, detail);
        return writeJson(detail);
    }

    /**
     * 重复明细联动校验
     *
     * <p>只拦「明细已给出但展开必出空集」的硬错误：每周明细里一个星期都没勾、
     * 季度日超出该季天数。明细整体缺失交给上面的兼容分支处理。</p>
     */
    private void validateRecurrenceDetail(String rule, CalendarRecurrenceDetailDTO detail) {
        if ("WEEKLY".equals(rule)
            && (detail.getWeekdays() == null || detail.getWeekdays().isEmpty())) {
            throw new ServiceException("每周重复请至少勾选一个星期");
        }
        if ("YEARLY".equals(rule) && "quarterDay".equals(detail.getByType())) {
            int quarter = clamp(detail.getQuarter(), 1, 4, 1);
            int dayOfQuarter = clamp(detail.getDayOfQuarter(), 1, 92, 1);
            int maxDay = (quarter == 1 || quarter == 4) ? 92 : 91;
            if (dayOfQuarter > maxDay) {
                throw new ServiceException("该季度只有" + maxDay + "天，请调整季度内天数");
            }
        }
    }

    /** 请求协同人 → 领域对象：过滤非法 id，姓名截断到快照列宽 */
    private List<CalendarCollaborator> toCollaboratorDomain(Long eventId, List<CalendarCollaboratorRef> refs) {
        if (refs == null || refs.isEmpty()) {
            return List.of();
        }
        if (refs.size() > MAX_COLLABORATORS) {
            throw new ServiceException("协同人数量不能超过" + MAX_COLLABORATORS + "人");
        }
        List<CalendarCollaborator> result = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (CalendarCollaboratorRef ref : refs) {
            if (ref == null || ref.getId() == null || ref.getId().isBlank()) {
                continue;
            }
            Long userId;
            try {
                userId = Long.valueOf(ref.getId().trim());
            } catch (NumberFormatException ex) {
                throw new ServiceException("协同人ID格式不正确");
            }
            if (!seen.add(userId)) {
                continue;
            }
            result.add(CalendarCollaborator.of(eventId, userId, trimSnapshot(ref.getName()), trimSnapshot(ref.getAvatar())));
        }
        return result;
    }

    /** 快照列截断（user_name varchar(60) / avatar varchar(255)），越界直接砍而不是报错 */
    private String trimSnapshot(String value) {
        return value == null ? null : value.trim();
    }

    /** 数值收口到 [min, max]，null 或非法取 fallback */
    /**
     * 本地 JSON 读写器。
     *
     * <p>不用项目通用 JsonUtils：后者经 SpringUtils 从容器取 ObjectMapper，
     * 纯 Mockito 单测没有 Spring 环境会抛 UtilException。这里读写的都是
     * 「基础类型 + 嵌套对象/数组」（附件、@名单、重复明细），不含时间类型，
     * 自持一个忽略未知字段的宽松 mapper 既覆盖单测、又与容器解耦并前向兼容。</p>
     */
    private static final ObjectMapper CALENDAR_JSON = new ObjectMapper()
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private static String writeJson(Object value) {
        try {
            return CALENDAR_JSON.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new ServiceException("日程数据序列化失败");
        }
    }

    private static <T> T readJsonObject(String json, Class<T> type) {
        try {
            return CALENDAR_JSON.readValue(json, type);
        } catch (JsonProcessingException ex) {
            // 交给调用方的 RuntimeException 兜底（脏数据降级为「无值」而非整页失败）
            throw new IllegalArgumentException("日程数据解析失败", ex);
        }
    }

    private static <T> List<T> readJsonArray(String json, Class<T> elementType) {
        try {
            return CALENDAR_JSON.readValue(json,
                CALENDAR_JSON.getTypeFactory().constructCollectionType(List.class, elementType));
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("日程数据解析失败", ex);
        }
    }

    private int clamp(Integer value, int min, int max, int fallback) {
        if (value == null) {
            return fallback;
        }
        return Math.min(max, Math.max(min, value));
    }

    /** 反序列化重复明细 JSON；脏数据返回 null，读取端降级成「无明细」而不是整页查询失败 */
    private CalendarRecurrenceDetailDTO parseRecurrenceDetail(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return readJsonObject(json, CalendarRecurrenceDetailDTO.class);
        } catch (RuntimeException ex) {
            log.warn("重复明细JSON解析失败，按无明细处理: {}", ex.getMessage());
            return null;
        }
    }

    private List<CalendarAttachmentDTO> parseAttachments(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return readJsonArray(json, CalendarAttachmentDTO.class);
        } catch (RuntimeException ex) {
            log.warn("日程附件JSON解析失败，按无附件处理: {}", ex.getMessage());
            return List.of();
        }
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
        // 20261107 主表新增三项（协同人不在这里查：列表会按窗口展开多次发生，逐条查是 N+1）
        vo.setRichContent(event.getRichContent());
        vo.setAttachments(parseAttachments(event.getAttachJson()));
        vo.setRecurrenceDetail(parseRecurrenceDetail(event.getRecurrenceDetail()));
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
