package org.flowengine.oaproject.task.application.service.impl;

import com.alibaba.excel.EasyExcel;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.oaproject.task.application.dto.OaTaskCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskQueryDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskVO;
import org.flowengine.oaproject.task.application.service.OaTaskExcelService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.OutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 任务 Excel 导入导出实现（P2-04）
 *
 * <p>导出走分页查询（服务端数据范围+字段脱敏生效），上限 10000 行；
 * 导入按表头映射逐行创建，单行失败不中断，错误明细随行号返回。
 *
 */
@Service
public class OaTaskExcelServiceImpl implements OaTaskExcelService {

    private static final List<String> HEADERS = List.of(
            "标题", "描述", "类型", "优先级(1低2中3高4紧急)", "状态(1-9)",
            "计划开始(yyyy-MM-dd)", "计划截止(yyyy-MM-dd)", "预估工时", "负责人ID", "标签(逗号分隔)");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final int EXPORT_LIMIT = 10000;

    private final OaTaskService taskService;

    public OaTaskExcelServiceImpl(OaTaskService taskService) {
        this.taskService = taskService;
    }

    private List<List<String>> head() {
        List<List<String>> head = new ArrayList<>();
        for (String h : HEADERS) {
            head.add(List.of(h));
        }
        return head;
    }

    @Override
    public void export(OaTaskQueryDTO query, Long userId, OutputStream out) {
        OaTaskQueryDTO q = new OaTaskQueryDTO(1, EXPORT_LIMIT,
                query == null ? null : query.keyword(),
                query == null ? null : query.status(),
                query == null ? null : query.priority(),
                query == null ? null : query.projectId(),
                query == null ? null : query.ownerId(),
                query == null ? null : query.creatorId(),
                query == null ? null : query.dueStart(),
                query == null ? null : query.dueEnd(),
                query == null ? null : query.tag(),
                query == null ? null : query.overdueOnly(),
                query == null ? null : query.blockedOnly(),
                query == null ? null : query.riskOnly(),
                query == null ? null : query.type(),
                query == null ? null : query.parentId(),
                query == null ? null : query.orderBy(),
                query == null ? null : query.orderDir(),
                query == null ? null : query.bizType(),
                query == null ? null : query.bizId(),
                query == null ? null : query.source());
        List<OaTaskVO> tasks = taskService.queryTaskPage(q).getRecords();
        List<List<Object>> rows = new ArrayList<>();
        for (OaTaskVO t : tasks) {
            List<Object> row = new ArrayList<>();
            row.add(t.title());
            row.add(t.description() == null ? "" : t.description().replaceAll("<[^>]+>", " "));
            row.add(t.type());
            row.add(t.priority());
            row.add(t.status());
            row.add(t.planStart() == null ? "" : t.planStart().toLocalDate().format(DATE_FMT));
            row.add(t.planEnd() == null ? "" : t.planEnd().toLocalDate().format(DATE_FMT));
            row.add(t.estHours());
            row.add(t.ownerId());
            row.add(t.tags() == null ? "" : String.join(",", t.tags()));
            rows.add(row);
        }
        EasyExcel.write(out).head(head()).sheet("任务").doWrite(rows);
    }

    @Override
    public void template(OutputStream out) {
        EasyExcel.write(out).head(head()).sheet("任务导入模板").doWrite(List.of());
    }

    @Override
    public Map<String, Object> importExcel(MultipartFile file, Long userId, String userName) {
        List<Map<Integer, String>> rows;
        try {
            rows = EasyExcel.read(file.getInputStream()).sheet().headRowNumber(1).doReadSync();
        } catch (Exception e) {
            throw new ServiceException("Excel 解析失败：" + e.getMessage());
        }
        int success = 0;
        List<Map<String, Object>> errors = new ArrayList<>();
        int rowNum = 1;
        for (Map<Integer, String> row : rows) {
            rowNum++;
            try {
                String title = cell(row, 0);
                if (title == null || title.isBlank()) {
                    throw new IllegalArgumentException("标题必填");
                }
                OaTaskCreateDTO dto = new OaTaskCreateDTO(
                        title,
                        cell(row, 1),
                        cell(row, 2),
                        null,
                        parseInt(cell(row, 3), 2),
                        null, null, null, null,
                        parseDate(cell(row, 5)),
                        parseDate(cell(row, 6)),
                        parseDate(cell(row, 6)),
                        parseInt(cell(row, 7), 0),
                        1,
                        // 故事点：Excel 导入模板不含该列，保持默认空值
                        null,
                        null,
                        splitTags(cell(row, 9)),
                        null, null,
                        parseInt(cell(row, 4), OaTaskStatus.PENDING),
                        parseLong(cell(row, 8)),
                        null, null, null, null,
                        null, null, null);
                taskService.createTask(dto, userId, userName);
                success++;
            } catch (Exception e) {
                Map<String, Object> err = new HashMap<>();
                err.put("row", rowNum);
                err.put("message", e.getMessage());
                errors.add(err);
            }
        }
        Map<String, Object> result = new HashMap<>();
        result.put("total", rows.size());
        result.put("success", success);
        result.put("failed", errors.size());
        result.put("errors", errors);
        return result;
    }

    private String cell(Map<Integer, String> row, int idx) {
        String v = row.get(idx);
        return v == null ? null : v.trim();
    }

    private Integer parseInt(String v, int def) {
        if (v == null || v.isBlank()) {
            return def;
        }
        return Integer.valueOf(v);
    }

    private Long parseLong(String v) {
        return v == null || v.isBlank() ? null : Long.valueOf(v);
    }

    private LocalDateTime parseDate(String v) {
        return v == null || v.isBlank() ? null : LocalDateTime.parse(v + "T00:00:00");
    }

    private List<String> splitTags(String v) {
        if (v == null || v.isBlank()) {
            return null;
        }
        return List.of(v.split("[,，]"));
    }
}