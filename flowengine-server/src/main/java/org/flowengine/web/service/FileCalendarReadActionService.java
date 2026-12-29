package org.flowengine.web.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.oa.project.dto.CalendarEventQueryDTO;
import org.flowengine.admin.application.oa.project.dto.CalendarEventVO;
import org.flowengine.admin.application.oa.project.service.OaCalendarAppService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.flowengine.system.service.impl.D2ActionSupport;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 文件管理 / 个人日历只读 Action 领域服务（20261226-chenweihua）：
 * - file.list / file.detail 走 FeFileQueryService（权限口径与经典详情接口一致：本人 / 公开 / 读授权）；
 * - calendar.event.list 走 OaCalendarAppService.listEvents（与 /fe/oa/calendar/events 同口径）。
 * 不直写业务表、不吞异常、不伪造成功。
 */
@Service
@RequiredArgsConstructor
public class FileCalendarReadActionService implements FileCalendarReadActionPort {

    private static final String PERM_FILE_READ = "workbench:file:list";
    private static final String PERM_CALENDAR_READ = "task:schedule:edit";
    private static final String OBJECT_FILE_RECORD = "FileRecord";
    private static final String METRIC_FILE_COUNT = "filemanager.file_count";
    private static final String METRIC_STORAGE_TOTAL = "filemanager.storage_total_bytes";
    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 30;

    private final FeFileQueryService fileQueryService;
    private final FeFileAuthShareService fileAuthShareService;
    private final OaCalendarAppService calendarAppService;
    private final D2ActionSupport support;

    @Override
    public Map<String, Object> listFiles(String keyword, Integer limit) {
        support.requirePermission(PERM_FILE_READ);
        String userId = String.valueOf(support.actorId());
        int lim = clampLimit(limit);
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        // 复用全局搜索的可见范围（本人创建 / 公开 / 显式授权），关键字为空时等价于可见文件列表
        Map<String, Object> page = fileQueryService.searchAllFiles(kw, null, userId, 1, lim);
        List<Map<String, Object>> rows = mapList(page == null ? null : page.get("list"));
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            items.add(briefFile(row));
        }
        long total = page != null && page.get("total") instanceof Number n ? n.longValue() : items.size();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", total);
        out.put("items", items);
        // 20261228-chenweihua：4.0 查询可溯源，数字口径绑定已登记指标，空结果不编造来源引用
        out.put("dataReady", !items.isEmpty());
        out.put("sourceRefs", fileSourceRefs(items));
        out.put("metricRefs", List.of(METRIC_FILE_COUNT, METRIC_STORAGE_TOTAL));
        if (items.isEmpty()) {
            out.put("notice", "当前范围内未查询到可见文件，可前往传统视图上传或新建文件夹。");
        }
        return out;
    }

    @Override
    public Map<String, Object> getFileDetail(Long id) {
        support.requirePermission(PERM_FILE_READ);
        if (id == null) {
            throw new ServiceException("[FILE_PARAM_REQUIRED] 缺少必填参数: id");
        }
        String userId = String.valueOf(support.actorId());
        Map<String, Object> detail = fileQueryService.findById(id);
        if (detail == null) {
            throw new ServiceException("[FILE_NOT_FOUND] 文件不存在: " + id);
        }
        // 与经典详情接口同口径：本人创建 / 公开 / 显式读授权，三者皆无则拒绝，避免越权读取
        boolean isOwner = userId.equals(String.valueOf(detail.get("createBy")));
        boolean isPublic = "1".equals(String.valueOf(detail.get("isPublic")));
        Map<String, String> auth = fileAuthShareService.checkFileAuth(id, userId);
        boolean hasRead = auth != null && "1".equals(String.valueOf(auth.get("read")));
        if (!isOwner && !isPublic && !hasRead) {
            throw new ServiceException("[FILE_FORBIDDEN] 无权查看该文件详情: " + id);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("fileId", String.valueOf(detail.get("id")));
        out.put("fileName", detail.get("fileName"));
        out.put("fileSize", detail.get("fileSize"));
        out.put("fileType", detail.get("fileType"));
        out.put("suffix", detail.get("fileSuffix"));
        out.put("href", detail.get("fileHref"));
        // 剔除服务器物理路径（filePath），只暴露文件所在父目录，避免目录结构泄露
        out.put("path", detail.get("fileParentPath"));
        out.put("description", detail.get("description"));
        out.put("tags", detail.get("tags"));
        out.put("public", isPublic);
        out.put("downloads", detail.get("download"));
        out.put("browseCount", detail.get("browseCount"));
        out.put("createBy", detail.get("createBy"));
        out.put("createTime", detail.get("createTime"));
        out.put("dataReady", true);
        List<Map<String, Object>> refs = new ArrayList<>();
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("type", OBJECT_FILE_RECORD);
        ref.put("id", String.valueOf(detail.get("id")));
        ref.put("title", detail.get("fileName"));
        refs.add(ref);
        out.put("sourceRefs", refs);
        return out;
    }

    @Override
    public Map<String, Object> listCalendarEvents(String startDate, String endDate, Integer limit) {
        support.requirePermission(PERM_CALENDAR_READ);
        int lim = clampLimit(limit);
        CalendarEventQueryDTO query = new CalendarEventQueryDTO();
        query.setStartTime(toDayStart(startDate));
        query.setEndTime(toDayEnd(endDate));
        List<CalendarEventVO> events = calendarAppService.listEvents(support.actorId(), query);
        List<Map<String, Object>> items = new ArrayList<>();
        if (events != null) {
            for (CalendarEventVO event : events) {
                if (event == null) {
                    continue;
                }
                if (items.size() >= lim) {
                    break;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("eventId", event.getId());
                item.put("title", event.getTitle());
                item.put("content", event.getContent());
                item.put("startTime", event.getStartTime());
                item.put("endTime", event.getEndTime());
                item.put("eventType", event.getEventType());
                item.put("location", event.getLocation());
                item.put("allDay", event.getAllDay());
                items.add(item);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("count", items.size());
        out.put("items", items);
        return out;
    }

    // ==================== 内部工具 ====================

    private static int clampLimit(Integer limit) {
        if (limit == null || limit < 1) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    /** 文件列表摘要：仅取列表需要的展示字段，不返回物理路径等敏感列。 */
    private static Map<String, Object> briefFile(Map<String, Object> row) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("fileId", row.get("id") == null ? null : String.valueOf(row.get("id")));
        item.put("fileName", row.get("fileName"));
        item.put("fileSize", row.get("fileSize"));
        item.put("fileType", row.get("fileType"));
        item.put("suffix", row.get("fileSuffix"));
        item.put("path", row.get("fileParentPath"));
        if (row.containsKey("isPublic")) {
            item.put("public", "1".equals(String.valueOf(row.get("isPublic"))));
        }
        item.put("createBy", row.get("createBy"));
        item.put("updateTime", row.get("updateTime"));
        return item;
    }

    /** 从真实文件行构造 sourceRefs：只引用本次返回的文件 ID，不生成占位对象。 */
    private static List<Map<String, Object>> fileSourceRefs(List<Map<String, Object>> items) {
        List<Map<String, Object>> refs = new ArrayList<>();
        for (Map<String, Object> item : items) {
            Object fileId = item.get("fileId");
            if (fileId == null) {
                continue;
            }
            Map<String, Object> ref = new LinkedHashMap<>();
            ref.put("type", OBJECT_FILE_RECORD);
            ref.put("id", String.valueOf(fileId));
            ref.put("title", item.get("fileName"));
            ref.put("metricKey", METRIC_FILE_COUNT);
            refs.add(ref);
        }
        return refs;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                rows.add((Map<String, Object>) map);
            }
        }
        return rows;
    }

    /** 起始日期 yyyy-MM-dd → 当天 00:00:00；空值交给领域服务按自然月兜底。 */
    private static String toDayStart(String date) {
        if (date == null || date.isBlank()) {
            return null;
        }
        String day = parseDay(date);
        return day + " 00:00:00";
    }

    /** 结束日期 yyyy-MM-dd → 当天 23:59:59，保证日期为闭区间语义。 */
    private static String toDayEnd(String date) {
        if (date == null || date.isBlank()) {
            return null;
        }
        String day = parseDay(date);
        return day + " 23:59:59";
    }

    private static String parseDay(String date) {
        String trimmed = date.trim();
        try {
            return LocalDate.parse(trimmed).toString();
        } catch (DateTimeParseException e) {
            throw new ServiceException("[CALENDAR_PARAM_INVALID] 日期格式必须为 yyyy-MM-dd: " + date);
        }
    }
}
