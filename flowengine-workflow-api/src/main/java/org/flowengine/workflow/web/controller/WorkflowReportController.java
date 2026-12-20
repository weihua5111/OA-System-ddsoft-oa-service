package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.application.workflow.service.WorkflowReportApplicationService;
import org.flowengine.workflow.domain.model.report.WorkflowReportQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 审批业务报表控制器。
 *
 * <p>：新增「工作流 → 业务报表」页面所需的一组只读聚合接口。</p>
 *
 * <p><b>为什么不复用旧路径</b>：{@code WorkflowStatisticsController} 已经映射了
 * {@code /workflow/report} 且自带 {@code /by-category}、{@code /by-dept} 两个方法，
 * 新接口若直接挂在 {@code /workflow/report} 下会与它产生「同一路径两个方法」的启动期
 * 歧义。因此本控制器统一挂在 {@code /workflow/report/analysis} 下，
 * 旧接口行为完全不变。</p>
 *
 * <p><b>权限</b>：与旧统计接口保持一致，不加 {@code @SaCheckPermission}。
 * 菜单可见性由前端路由/菜单控制；报表本身只读，不做任何写操作。</p>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/report/analysis")
@Tag(name = "审批业务报表", description = "流程运营报表（量/时效/结构）")
@SaCheckLogin
public class WorkflowReportController {

    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final WorkflowReportApplicationService reportService;

    /**
     * KPI 汇总：发起量、办结量、办结率、平均办结时长、超时率、当前积压。
     */
    @GetMapping("/summary")
    @Operation(summary = "报表 KPI 汇总")
    public R<Map<String, Object>> summary(ReportRequest req) {
        return R.ok(reportService.summary(prepare(req)));
    }

    /**
     * 发起/办结趋势 + 平均办结时长。
     */
    @GetMapping("/trend")
    @Operation(summary = "报表趋势")
    public R<List<Map<String, Object>>> trend(ReportRequest req) {
        return R.ok(reportService.trend(prepare(req)));
    }

    /**
     * 按流程维度 Top N。
     */
    @GetMapping("/by-category")
    @Operation(summary = "按流程统计")
    public R<List<Map<String, Object>>> byCategory(ReportRequest req) {
        return R.ok(reportService.byCategory(prepare(req)));
    }

    /**
     * 按发起人所属部门 Top N。
     */
    @GetMapping("/by-dept")
    @Operation(summary = "按部门统计")
    public R<List<Map<String, Object>>> byDept(ReportRequest req) {
        return R.ok(reportService.byDept(prepare(req)));
    }

    /**
     * 办结时长分布。
     */
    @GetMapping("/duration-distribution")
    @Operation(summary = "办结时长分布")
    public R<List<Map<String, Object>>> durationDistribution(ReportRequest req) {
        return R.ok(reportService.durationDistribution(prepare(req)));
    }

    /**
     * 报表明细分页。
     */
    @GetMapping("/instances")
    @Operation(summary = "报表明细分页")
    public R<Map<String, Object>> instances(ReportRequest req) {
        return R.ok(reportService.instances(prepare(req), req.getPage(), req.getSize(),
                req.getSortField(), req.getSortOrder()));
    }

    /**
     * 导出当前筛选条件下的明细为 CSV（UTF-8 BOM，Excel 可直接打开）。
     */
    @GetMapping("/export")
    @Operation(summary = "导出报表明细 CSV")
    public void export(ReportRequest req, HttpServletResponse response) throws IOException {
        List<Map<String, Object>> rows = reportService.exportRows(prepare(req));

        String fileName = URLEncoder.encode("审批业务报表_" + LocalDate.now() + ".csv", StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + fileName);

        // UTF-8 BOM：没有 BOM 时 Excel 会把中文按 GBK 解析成乱码
        PrintWriter writer = response.getWriter();
        writer.write('\uFEFF');
        writer.println("流水号,标题,流程名称,发起人,发起部门,发起时间,办结时间,总历时(小时),当前节点,状态,是否超时");
        for (Map<String, Object> row : rows) {
            writer.println(String.join(",",
                    csv(row.get("sn")),
                    csv(row.get("title")),
                    csv(row.get("processName")),
                    csv(row.get("starterName")),
                    csv(row.get("deptName")),
                    csv(formatDateTime(row.get("startTime"))),
                    csv(formatDateTime(row.get("endTime"))),
                    csv(row.get("durationHours")),
                    csv(row.get("currentStepName")),
                    csv(statusText(row.get("status"))),
                    csv(toLong(row.get("timeOutStatus")) == 1 ? "是" : "否")));
        }
        writer.flush();
    }

    // ==================== 内部工具 ====================

    /** 前端参数 → Mapper 查询对象（时间区间、数据范围都在服务层归一化） */
    private WorkflowReportQuery prepare(ReportRequest req) {
        WorkflowReportQuery query = reportService.prepare(req.getStart(), req.getEnd(), req.getProcKeys(),
                req.getCategoryId(), req.getDeptId(), req.getScope(), req.getGranularity());
        // 分组条数由前端可选传入，服务层会再做一次 1-50 的收敛
        query.setLimit(req.getLimit());
        return query;
    }

    /** CSV 转义：含逗号/引号/换行的字段用双引号包裹，内部引号翻倍 */
    private String csv(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        if (text.indexOf(',') >= 0 || text.indexOf('"') >= 0
                || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }

    /** 统一时间格式；JDBC 返回 Timestamp 或 LocalDateTime 都能处理 */
    private String formatDateTime(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DATE_TIME_FORMAT);
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DATE_TIME_FORMAT);
        }
        return String.valueOf(value);
    }

    /** 实例状态中文名，与前端列表口径保持一致 */
    private String statusText(Object value) {
        return switch ((int) toLong(value)) {
            case 1 -> "申请中";
            case 2 -> "执行中";
            case 3 -> "已办结";
            default -> "已结束";
        };
    }

    private long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    /**
     * 报表查询参数（GET query 参数直接绑定）。
     *
     * <p>所有字段都可空：为空时服务层套默认值（近 30 天 / 不限流程 / 不限部门）。</p>
     */
    @Data
    public static class ReportRequest {
        /** 起始时间：yyyy-MM-dd / yyyy-MM-dd HH:mm[:ss] / ISO */
        private String start;
        /** 结束时间：只传日期时包含当天 */
        private String end;
        /** 流程 key，多个用英文逗号分隔 */
        private String procKeys;
        /** 流程分类 ID */
        private String categoryId;
        /** 发起部门 ID（含子部门） */
        private String deptId;
        /** 数据范围：all / self / dept */
        private String scope;
        /** 趋势粒度：day / week / month（为空自动） */
        private String granularity;
        /** 分组返回条数（默认 10，上限 50） */
        private Integer limit;
        /** 明细页码，从 1 开始 */
        private Integer page;
        /** 明细每页条数 */
        private Integer size;
        /** 明细排序字段：startTime / durationHours */
        private String sortField;
        /** 明细排序方向：asc / desc */
        private String sortOrder;
    }
}
