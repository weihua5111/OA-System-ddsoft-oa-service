package org.flowengine.hr.application.analysis.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.analysis.service.ReportService;
import org.flowengine.hr.application.analysis.support.AnalysisPages;
import org.flowengine.hr.application.analysis.support.AnalysisScope;
import org.flowengine.hr.application.analysis.support.ReportRules;
import org.flowengine.hr.application.analysis.vo.ReportExportVo;
import org.flowengine.hr.application.analysis.vo.ReportVo;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceMonthlyRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrJobLevel;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.projection.HrPostView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrJobLevelRepository;
import org.flowengine.hr.domain.core.repository.HrTransferRepository;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.hr.domain.payroll.repository.HrPayrollDetailRepository;
import org.flowengine.hr.domain.payroll.repository.HrPayrollRunRepository;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.entity.HrCourse;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;
import org.flowengine.hr.domain.talent.repository.HrCandidateRepository;
import org.flowengine.hr.domain.talent.repository.HrCourseRepository;
import org.flowengine.hr.domain.talent.repository.HrInterviewRepository;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.flowengine.hr.domain.talent.repository.HrOfferRepository;
import org.flowengine.hr.domain.talent.repository.HrRecruitDemandRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingEnrollmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.regex.Pattern;

/**
 * 报表中心应用服务实现（B4-T1，六标准报表）。
 * 20261117-chenweihua：逐字承接前端 report.vue 页面侧编排——deptManager 本部门子树
 * （AnalysisScope，L26-58）、候选人链路归口（L60-70）、主数据全量透传事实集合先过滤
 * （L71-85）、月轴缺省/失效回最新月（L96-103）、预览/导出/留痕共用同一掩码投影
 * （L107-110）、导出只投影勾选列 + 留痕只落报表类型/月份/行数（L134-156，
 * 薪资金额明文不入台账）。聚合取数经 AnalysisPages 突破列表 500 页界；
 * 仓储只读消费不改既有域代码。导出+留痕同事务（失败即零留痕可重试）。
 */
@Service("hrReportService")
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private final HrEmployeeProjectionRepository employeeProjectionRepository;
    private final HrJobLevelRepository jobLevelRepository;
    private final HrTransferRepository transferRepository;
    private final HrAttendanceMonthlyRepository attendanceMonthlyRepository;
    private final HrPayrollRunRepository payrollRunRepository;
    private final HrPayrollDetailRepository payrollDetailRepository;
    private final HrRecruitDemandRepository recruitDemandRepository;
    private final HrJobPostingRepository jobPostingRepository;
    private final HrInterviewRepository interviewRepository;
    private final HrOfferRepository offerRepository;
    private final HrCandidateRepository candidateRepository;
    private final HrTrainingEnrollmentRepository trainingEnrollmentRepository;
    private final HrCourseRepository courseRepository;
    private final HrPermissionGate gate;
    private final AnalysisScope analysisScope;
    private final HrChangeLogService changeLogService;

    /** 留痕实体类型（前端 logChange entity='hrReport' 逐字） */
    private static final String ENTITY_REPORT = "hrReport";
    /**
     * 留痕 entityId 占位 0：hr_change_log.entity_id 是 Long 列，前端契约 entityId=reportKey
     * 字符串在此落 sourceDoc（报表 key 追溯不丢），entityName 落报表中文名。
     */
    private static final Long REPORT_ENTITY_ID = 0L;
    private static final String FIELD_EXPORT = "报表导出";
    /** CSV BOM：Excel 直接打开 UTF-8 不乱码 */
    private static final String CSV_BOM = "\uFEFF";
    /** 纯负数（-123/-1.5）不属公式，- 前缀防护豁免口径（BigDecimal.toPlainString 无科学计数法） */
    private static final Pattern NEGATIVE_NUMBER = Pattern.compile("-\\d+(\\.\\d+)?");

    @Override
    public ReportVo report(String key, String month) {
        Built built = build(key, month);
        ReportVo vo = new ReportVo();
        vo.setKey(built.key());
        vo.setLabel(built.label());
        vo.setMonth(built.month());
        vo.setMonths(built.months());
        vo.setColumns(built.columns());
        vo.setRows(built.rows());
        vo.setDeptScoped(built.deptScoped());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReportExportVo export(String key, String month, String cols) {
        Built built = build(key, month);
        // 勾选列投影（report.vue L112 checkedColumns）：按列定义序过滤，未知列键拒绝
        List<ReportRules.ColumnDef> checked = checkedColumns(built.columns(), cols);
        if (checked.isEmpty()) {
            throw new ServiceException("请至少勾选一个导出列");
        }
        // 空数据拒绝（report.vue L140-143）：零导出零留痕，不得留「已导出」幻影台账
        if (built.rows().isEmpty()) {
            throw new ServiceException("当前报表无数据，无可导出记录");
        }
        String content = csv(checked, built.rows());
        // 留痕只落报表类型/月份/行数，不落行内容——薪资金额明文不得入台账
        // （deptManager 可见台账，bank-export T5 C1 口径）；operator/IP/时间服务端取值防伪造
        HrChangeLogCmd cmd = new HrChangeLogCmd();
        cmd.setEntity(ENTITY_REPORT);
        cmd.setEntityId(REPORT_ENTITY_ID);
        cmd.setEntityName(built.label());
        cmd.setField(FIELD_EXPORT);
        cmd.setBefore("");
        cmd.setAfter((built.month().isEmpty() ? "" : built.month() + " ") + "导出 " + built.rows().size() + " 行");
        cmd.setSourceDoc(built.key());
        changeLogService.append(cmd);

        ReportExportVo vo = new ReportExportVo();
        vo.setKey(built.key());
        vo.setLabel(built.label());
        vo.setMonth(built.month());
        vo.setFileName(built.label() + (built.month().isEmpty() ? "" : "-" + built.month()) + ".csv");
        vo.setCount(built.rows().size());
        vo.setContent(content);
        return vo;
    }

    /** 构建产物（掩码后行投影，预览/导出共用保证口径一致） */
    private record Built(String key, String label, String month, List<String> months,
                         List<ReportRules.ColumnDef> columns, List<Map<String, Object>> rows, boolean deptScoped) {
    }

    /**
     * 取数+子树过滤+构建+掩码：key 白名单校验；月报类 month 缺省/失效回最新可选月
     * （report.vue L96-103 watch 口径）；预览/导出共用此投影（无「预览掩码导出明文」旁路）。
     */
    private Built build(String key, String rawMonth) {
        if (key == null || !ReportRules.REPORTS.containsKey(key)) {
            throw new ServiceException("未知报表类型：" + key);
        }
        String month = rawMonth == null ? "" : rawMonth.trim();
        if (!month.isEmpty()) {
            try {
                YearMonth.parse(month);
            } catch (DateTimeParseException e) {
                throw new ServiceException("月份格式非法：" + month);
            }
        }
        List<HrEmployeeView> employees = AnalysisPages.fetchAll(
                (n, s) -> employeeProjectionRepository.selectEmployeePage(n, s, null, null, null));
        List<HrDeptView> depts = employeeProjectionRepository.selectDeptList(null, null);
        AnalysisScope.Scope scope = analysisScope.resolve(depts, employees);
        ReportRules.ReportData data = loadData(key, scope, depts);
        List<String> months = ReportRules.reportMonths(key, data);
        if (ReportRules.MONTH_SCOPED.contains(key)) {
            // 缺省月落最新可选月；旧月失效即回最新月（月轴空落空串，预览空态承接）
            if (month.isEmpty() || !months.contains(month)) {
                month = months.isEmpty() ? "" : months.get(0);
            }
        } else {
            month = "";
        }
        ReportRules.BuiltReport built = ReportRules.buildReport(new ReportRules.BuildArgs(key, month, data));
        boolean canSalary = gate.has(HrPermissionGate.SALARY_VIEW);
        List<Map<String, Object>> rows = ReportRules.maskReportRows(built.columns(), built.rows(), canSalary);
        return new Built(key, ReportRules.REPORTS.get(key), month, months, built.columns(), rows, !scope.manageAll());
    }

    /**
     * 按报表取数（只取本报所需集合，避免全量六域加载）：主数据全量透传供名称投影，
     * 事实集合按数据权限先过滤再喂构建器（report.vue L71-85 scopedData 口径）；
     * runs 是全公司核算单，部门成本=其明细子集聚合（monthlyCost 承担）。
     */
    private ReportRules.ReportData loadData(String key, AnalysisScope.Scope scope, List<HrDeptView> depts) {
        List<HrPostView> posts = List.of();
        List<HrJobLevel> levels = List.of();
        List<HrTransfer> transfers = List.of();
        List<HrAttendanceMonthly> monthly = List.of();
        List<HrPayrollRun> runs = List.of();
        List<HrPayrollDetail> details = List.of();
        List<HrCandidate> candidates = List.of();
        List<HrTrainingEnrollment> enrollments = List.of();
        List<HrCourse> courses = List.of();
        switch (key) {
            case "roster" -> {
                posts = employeeProjectionRepository.selectPostList(null, null);
                levels = all((n, s) -> jobLevelRepository.selectPage(n, s, null));
            }
            case "transfer" -> {
                posts = employeeProjectionRepository.selectPostList(null, null);
                transfers = scope.byUser(all((n, s) -> transferRepository.selectPage(n, s, null)),
                        HrTransfer::getUserId);
            }
            case "attendance" -> monthly = scope.byUser(
                    all((n, s) -> attendanceMonthlyRepository.selectPage(n, s, null)), HrAttendanceMonthly::getUserId);
            case "payroll" -> {
                levels = all((n, s) -> jobLevelRepository.selectPage(n, s, null));
                runs = all((n, s) -> payrollRunRepository.selectPage(n, s, null));
                details = scope.byUser(all((n, s) -> payrollDetailRepository.selectPage(n, s, null)),
                        HrPayrollDetail::getUserId);
            }
            case "recruit" -> {
                List<HrRecruitDemand> demands = all((n, s) -> recruitDemandRepository.selectPage(n, s, null));
                List<HrJobPosting> postings = all((n, s) -> jobPostingRepository.selectPage(n, s, null));
                List<HrInterview> interviews = all((n, s) -> interviewRepository.selectPage(n, s, null));
                List<HrOffer> offers = all((n, s) -> offerRepository.selectPage(n, s, null));
                candidates = analysisScope.scopedCandidates(scope, new AnalysisScope.CandidateChainArgs(
                        demands, postings, interviews, offers,
                        all((n, s) -> candidateRepository.selectPage(n, s, null))));
            }
            case "training" -> {
                enrollments = scope.byUser(all((n, s) -> trainingEnrollmentRepository.selectPage(n, s, null)),
                        HrTrainingEnrollment::getUserId);
                courses = all((n, s) -> courseRepository.selectPage(n, s, null));
            }
            default -> throw new ServiceException("未知报表类型：" + key);
        }
        return new ReportRules.ReportData(scope.employees(), depts, posts, levels, transfers, monthly,
                runs, details, candidates, enrollments, courses);
    }

    /** 勾选列解析：缺省全列；逗号分隔列键白名单校验（未知列拒绝），按列定义序投影 */
    private List<ReportRules.ColumnDef> checkedColumns(List<ReportRules.ColumnDef> columns, String cols) {
        if (cols == null || cols.isBlank()) {
            return columns;
        }
        Set<String> selected = new LinkedHashSet<>();
        Set<String> known = new LinkedHashSet<>();
        for (ReportRules.ColumnDef c : columns) {
            known.add(c.key());
        }
        for (String part : cols.split(",")) {
            String k = part.trim();
            if (k.isEmpty()) {
                continue;
            }
            if (!known.contains(k)) {
                throw new ServiceException("导出列不存在：" + k);
            }
            selected.add(k);
        }
        return columns.stream().filter(c -> selected.contains(c.key())).toList();
    }

    /**
     * CSV 构建（前端 exportRows 口径：只投影声明列、null 落空串）：
     * 首行列标题；公式注入前缀防护（OWASP）后含逗号/引号/换行的值双引号包裹转义（RFC 4180）。
     */
    private String csv(List<ReportRules.ColumnDef> columns, List<Map<String, Object>> rows) {
        StringBuilder sb = new StringBuilder(CSV_BOM);
        List<String> headers = new ArrayList<>();
        for (ReportRules.ColumnDef c : columns) {
            headers.add(csvCell(c.title()));
        }
        sb.append(String.join(",", headers)).append("\r\n");
        for (Map<String, Object> r : rows) {
            List<String> cells = new ArrayList<>();
            for (ReportRules.ColumnDef c : columns) {
                Object v = r.get(c.key());
                cells.add(csvCell(v == null ? "" : v instanceof BigDecimal bd ? bd.toPlainString() : String.valueOf(v)));
            }
            sb.append(String.join(",", cells)).append("\r\n");
        }
        return sb.toString();
    }

    /**
     * 单元格转义（R1 修复，CWE-1236 CSV 公式注入）：候选人 name/email/channel/tags 等
     * 外部可控值以 =、+、@、\t、\r 开头（或 - 开头且非纯负数，如 -1+1 仍是 Excel 公式）
     * 时 Excel 会当公式执行（外带数据/DDE）——先前置单引号 ' 中和（OWASP 口径），
     * 再走 RFC 4180 引号转义。纯数字负数（如 -123、-1.5）不防护，正常数值落文件。
     */
    private String csvCell(String v) {
        if (!v.isEmpty()) {
            char first = v.charAt(0);
            boolean formula = first == '=' || first == '+' || first == '@' || first == '\t' || first == '\r'
                    || (first == '-' && !NEGATIVE_NUMBER.matcher(v).matches());
            if (formula) {
                v = "'" + v;
            }
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    /** 实体仓储全量取数（condition=null 不过滤，AnalysisPages 循环翻页突破 500 页界） */
    private <T> List<T> all(BiFunction<Integer, Integer, PageResult<T>> pageFn) {
        return AnalysisPages.fetchAll(pageFn);
    }
}
