package org.flowengine.hr.application.analysis.support;

import cn.hutool.core.lang.Dict;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.support.HrMasks;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.core.entity.HrJobLevel;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.projection.HrPostView;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.entity.HrCourse;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * 报表中心标准报表纯构建器（B4-T1，静态无状态）。
 * 20261117-chenweihua：逐字移植前端真源
 * D:\dev\oa-web\src\views\hr\analysis\report\definitions.ts（REPORT_COLUMNS L74 六报表列定义 /
 * buildRosterRows L150 / buildTransferRows L165 / buildAttendanceRows L186 / buildPayrollRows L209 /
 * buildRecruitRows L229 / buildTrainingRows L241 / reportMonths L260 / buildReport L270 /
 * maskReportRows L293）。口径：数据权限由服务侧先过滤再喂入（本部门子树，AnalysisScope），
 * 本层只做投影不承担数据权限过滤；手机号/身份证明文不进报表（手机按位掩码 maskPhone
 * logic.ts L83 本地移植，身份证/银行卡/住址整列剔除）；薪资列标 salary=true，
 * 无 SALARY_VIEW 时固定串 ****（R49 量级不外泄，HrMasks.salary 同源）；
 * 薪酬汇总仅 paid/archived 计入（消费 DashboardRules.monthlyCost 冻结口径不建第二份）。
 * 空数据各报表落空列表不塌陷。
 */
public final class ReportRules {

    private ReportRules() {
    }

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 报表列定义（ReportColumn L16）：salary 标记列在无 SALARY_VIEW 时掩码（手机列恒掩码） */
    public record ColumnDef(String key, String title, boolean salary) {
    }

    /** 六报表清单（REPORTS L36，key 白名单真源） */
    public static final Map<String, String> REPORTS;

    /** 列定义冻结（REPORT_COLUMNS L74，导出列与预览列同源）；salary 标记仅薪酬/异动的金额列 */
    public static final Map<String, List<ColumnDef>> REPORT_COLUMNS;

    static {
        Map<String, String> reports = new LinkedHashMap<>();
        reports.put("roster", "员工花名册");
        reports.put("transfer", "异动月报");
        reports.put("attendance", "考勤月报");
        reports.put("payroll", "薪酬汇总");
        reports.put("recruit", "招聘台账");
        reports.put("training", "培训台账");
        REPORTS = Map.copyOf(reports);

        Map<String, List<ColumnDef>> cols = new LinkedHashMap<>();
        cols.put("roster", List.of(
                new ColumnDef("employeeNo", "工号", false),
                new ColumnDef("name", "姓名", false),
                new ColumnDef("deptName", "部门", false),
                new ColumnDef("postName", "岗位", false),
                new ColumnDef("levelName", "职级", false),
                new ColumnDef("statusText", "状态", false),
                new ColumnDef("entryDate", "入职日期", false),
                new ColumnDef("education", "学历", false),
                new ColumnDef("phone", "手机号", false)));
        cols.put("transfer", List.of(
                new ColumnDef("employeeNo", "工号", false),
                new ColumnDef("userName", "姓名", false),
                new ColumnDef("typesText", "异动类型", false),
                new ColumnDef("beforeDept", "原部门", false),
                new ColumnDef("afterDept", "新部门", false),
                new ColumnDef("beforePost", "原岗位", false),
                new ColumnDef("afterPost", "新岗位", false),
                new ColumnDef("effectDate", "生效日期", false),
                new ColumnDef("statusText", "状态", false),
                new ColumnDef("salaryBefore", "原薪资", true),
                new ColumnDef("salaryAfter", "新薪资", true)));
        cols.put("attendance", List.of(
                new ColumnDef("employeeNo", "工号", false),
                new ColumnDef("userName", "姓名", false),
                new ColumnDef("deptName", "部门", false),
                new ColumnDef("month", "月份", false),
                new ColumnDef("shouldDays", "应出勤", false),
                new ColumnDef("actualDays", "实出勤", false),
                new ColumnDef("lateCount", "迟到", false),
                new ColumnDef("earlyCount", "早退", false),
                new ColumnDef("absentCount", "旷工", false),
                new ColumnDef("leaveHours", "请假(h)", false),
                new ColumnDef("overtimeHours", "加班(h)", false),
                new ColumnDef("lockedText", "锁定", false)));
        cols.put("payroll", List.of(
                new ColumnDef("deptName", "部门", false),
                new ColumnDef("headcount", "人数", false),
                new ColumnDef("gross", "应发", true),
                new ColumnDef("socialPersonal", "社保个人", true),
                new ColumnDef("housingFundPersonal", "公积金个人", true),
                new ColumnDef("tax", "个税", true),
                new ColumnDef("net", "实发", true)));
        cols.put("recruit", List.of(
                new ColumnDef("name", "姓名", false),
                new ColumnDef("phone", "手机号", false),
                new ColumnDef("email", "邮箱", false),
                new ColumnDef("channel", "渠道", false),
                new ColumnDef("tagsText", "标签", false),
                new ColumnDef("blacklistText", "黑名单", false),
                new ColumnDef("createTime", "创建时间", false)));
        cols.put("training", List.of(
                new ColumnDef("employeeNo", "工号", false),
                new ColumnDef("userName", "姓名", false),
                new ColumnDef("deptName", "部门", false),
                new ColumnDef("courseName", "课程", false),
                new ColumnDef("statusText", "状态", false),
                new ColumnDef("score", "成绩", false),
                new ColumnDef("credits", "学分", false)));
        REPORT_COLUMNS = Map.copyOf(cols);
    }

    /** 月轴报表集（report.vue L93 MONTH_SCOPED）：异动按生效月/考勤按月报月/薪酬按核算月 */
    public static final List<String> MONTH_SCOPED = List.of("transfer", "attendance", "payroll");

    private static final Map<String, String> EMP_STATUS_TEXT = Map.of(
            "probation", "试用", "regular", "正式", "left", "离职", "retired", "退休");
    private static final Map<String, String> DOC_STATUS_TEXT = Map.of(
            "draft", "草稿", "pending", "待审批", "approved", "已审批",
            "rejected", "已驳回", "cancelled", "已取消", "effected", "已生效");
    private static final Map<String, String> TRANSFER_TYPE_TEXT = Map.of(
            "dept", "部门", "post", "岗位", "level", "职级", "salary", "薪资", "otherPost", "兼岗");
    private static final Map<String, String> ENROLL_STATUS_TEXT = Map.of(
            "enrolled", "已报名", "attended", "已参训", "completed", "已完成", "cancelled", "已取消");

    /** 报表数据集（ReportData L22）：事实集合由服务侧按数据权限先过滤，主数据全量透传供名称投影 */
    public record ReportData(List<HrEmployeeView> employees, List<HrDeptView> depts, List<HrPostView> posts,
                             List<HrJobLevel> levels, List<HrTransfer> transfers,
                             List<HrAttendanceMonthly> attendanceMonthly, List<HrPayrollRun> payrollRuns,
                             List<HrPayrollDetail> payrollDetails, List<HrCandidate> candidates,
                             List<HrTrainingEnrollment> trainingEnrollments, List<HrCourse> courses) {
    }

    /** 构建产物（buildReport L270）：rows 含 id 键（字符串雪花）+ 列键，LinkedHashMap 保列序 */
    public record BuiltReport(List<ColumnDef> columns, List<Map<String, Object>> rows) {
    }

    public record BuildArgs(String key, String month, ReportData data) {
    }

    /**
     * 构建报表（buildReport L270）：lookups 名称投影缺归属落空串（前端 ?? ''），
     * 缺员工档案姓名以 userId 字符串占位（前端 ?? t.userId）。
     */
    public static BuiltReport buildReport(BuildArgs args) {
        String key = args.key();
        String month = args.month() == null ? "" : args.month();
        ReportData data = args.data();
        Map<Long, HrEmployeeView> empMap = new LinkedHashMap<>();
        for (HrEmployeeView e : data.employees()) {
            empMap.put(e.getUserId(), e);
        }
        List<Map<String, Object>> rows = switch (key) {
            case "roster" -> buildRosterRows(data, empMap);
            case "transfer" -> buildTransferRows(month, data, empMap);
            case "attendance" -> buildAttendanceRows(month, data, empMap);
            case "payroll" -> buildPayrollRows(month, data);
            case "recruit" -> buildRecruitRows(data);
            case "training" -> buildTrainingRows(data, empMap);
            default -> List.of();
        };
        return new BuiltReport(REPORT_COLUMNS.getOrDefault(key, List.of()), rows);
    }

    /** 花名册（L150）：全量档案口径（含离职/退休，区别于驾驶舱在职口径）；手机恒掩码 */
    private static List<Map<String, Object>> buildRosterRows(ReportData data, Map<Long, HrEmployeeView> empMap) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (HrEmployeeView e : data.employees()) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", str(e.getUserId()));
            r.put("employeeNo", nullToEmpty(e.getEmployeeNo()));
            r.put("name", nullToEmpty(e.getNickName()));
            r.put("deptName", deptName(data, e.getDeptId()));
            r.put("postName", postName(data, e.getPostId()));
            r.put("levelName", levelName(data, e.getLevelId()));
            r.put("statusText", EMP_STATUS_TEXT.getOrDefault(e.getEmpStatus(), ""));
            r.put("entryDate", e.getEntryDate() == null ? "" : e.getEntryDate().toString());
            r.put("education", nullToEmpty(e.getEducation()));
            r.put("phone", maskPhone(e.getPhonenumber()));
            rows.add(r);
        }
        return rows;
    }

    /**
     * 异动月报（L165）：按 effectDate 落月（生效日期是异动事实口径）；薪资列标 salary
     * 由掩码层统一处理。before/after 快照 JSON 解析容错（脏快照落空投影不阻断整表——
     * 严格校验是生效服务 TransferEffectServiceImpl 的职责，报表只读投影）。
     */
    private static List<Map<String, Object>> buildTransferRows(String month, ReportData data,
                                                               Map<Long, HrEmployeeView> empMap) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (HrTransfer t : data.transfers()) {
            if (t.getEffectDate() == null || !t.getEffectDate().toString().substring(0, 7).equals(month)) {
                continue;
            }
            HrEmployeeView e = t.getUserId() == null ? null : empMap.get(t.getUserId());
            Dict before = parseSnapshot(t.getBeforeData());
            Dict after = parseSnapshot(t.getAfterData());
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", str(t.getId()));
            r.put("employeeNo", e == null ? "" : nullToEmpty(e.getEmployeeNo()));
            r.put("userName", e == null ? str(t.getUserId()) : nullToEmpty(e.getNickName()));
            r.put("typesText", typesText(t.getTypes()));
            r.put("beforeDept", deptName(data, snapshotLong(before, "deptId")));
            r.put("afterDept", deptName(data, snapshotLong(after, "deptId")));
            r.put("beforePost", postName(data, snapshotLong(before, "postId")));
            r.put("afterPost", postName(data, snapshotLong(after, "postId")));
            r.put("effectDate", t.getEffectDate().toString());
            r.put("statusText", DOC_STATUS_TEXT.getOrDefault(t.getApprovalStatus(), ""));
            r.put("salaryBefore", snapshotSalary(before));
            r.put("salaryAfter", snapshotSalary(after));
            rows.add(r);
        }
        return rows;
    }

    /** 考勤月报（L186）：按月报月过滤；locked null 视同未锁定 */
    private static List<Map<String, Object>> buildAttendanceRows(String month, ReportData data,
                                                                 Map<Long, HrEmployeeView> empMap) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (HrAttendanceMonthly m : data.attendanceMonthly()) {
            if (!month.equals(m.getMonth())) {
                continue;
            }
            HrEmployeeView e = m.getUserId() == null ? null : empMap.get(m.getUserId());
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", str(m.getId()));
            r.put("employeeNo", e == null ? "" : nullToEmpty(e.getEmployeeNo()));
            r.put("userName", e == null ? str(m.getUserId()) : nullToEmpty(e.getNickName()));
            r.put("deptName", deptName(data, e == null ? null : e.getDeptId()));
            r.put("month", m.getMonth());
            r.put("shouldDays", m.getShouldDays());
            r.put("actualDays", m.getActualDays());
            r.put("lateCount", m.getLateCount());
            r.put("earlyCount", m.getEarlyCount());
            r.put("absentCount", m.getAbsentCount());
            r.put("leaveHours", m.getLeaveHours());
            r.put("overtimeHours", m.getOvertimeHours());
            r.put("lockedText", Boolean.TRUE.equals(m.getLocked()) ? "已锁定" : "未锁定");
            rows.add(r);
        }
        return rows;
    }

    /** 薪酬汇总（L209）：消费 monthlyCost 部门桶（仅 paid/archived 计入，冻结口径不重建） */
    private static List<Map<String, Object>> buildPayrollRows(String month, ReportData data) {
        DashboardRules.MonthlyCostReport cost = DashboardRules.monthlyCost(new DashboardRules.MonthlyCostArgs(
                month, data.payrollRuns(), data.payrollDetails(), data.employees(), data.depts(), data.levels()));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (DashboardRules.CostBucket b : cost.byDept()) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", b.key());
            r.put("deptName", b.name());
            r.put("headcount", b.headcount());
            r.put("gross", b.gross());
            r.put("socialPersonal", b.socialPersonal());
            r.put("housingFundPersonal", b.housingFundPersonal());
            r.put("tax", b.tax());
            r.put("net", b.net());
            rows.add(r);
        }
        return rows;
    }

    /** 招聘台账（L229）：手机恒掩码；tags JSON 数组 join '/'；黑名单命中 是/否 */
    private static List<Map<String, Object>> buildRecruitRows(ReportData data) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (HrCandidate c : data.candidates()) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", str(c.getId()));
            r.put("name", nullToEmpty(c.getName()));
            r.put("phone", maskPhone(c.getPhone()));
            r.put("email", nullToEmpty(c.getEmail()));
            r.put("channel", nullToEmpty(c.getChannel()));
            r.put("tagsText", String.join("/", parseTags(c.getTags())));
            r.put("blacklistText", Boolean.TRUE.equals(c.getBlacklistHit()) ? "是" : "否");
            r.put("createTime", c.getCreateTime() == null ? "" : c.getCreateTime().format(DATETIME));
            rows.add(r);
        }
        return rows;
    }

    /** 培训台账（L241）：课程缺投影以 courseId 字符串占位（前端 ?? t.courseId） */
    private static List<Map<String, Object>> buildTrainingRows(ReportData data, Map<Long, HrEmployeeView> empMap) {
        Map<Long, HrCourse> courseMap = new LinkedHashMap<>();
        for (HrCourse c : data.courses()) {
            courseMap.put(c.getId(), c);
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (HrTrainingEnrollment t : data.trainingEnrollments()) {
            HrEmployeeView e = t.getUserId() == null ? null : empMap.get(t.getUserId());
            HrCourse course = t.getCourseId() == null ? null : courseMap.get(t.getCourseId());
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", str(t.getId()));
            r.put("employeeNo", e == null ? "" : nullToEmpty(e.getEmployeeNo()));
            r.put("userName", e == null ? str(t.getUserId()) : nullToEmpty(e.getNickName()));
            r.put("deptName", deptName(data, e == null ? null : e.getDeptId()));
            r.put("courseName", course == null ? str(t.getCourseId()) : nullToEmpty(course.getName()));
            r.put("statusText", ENROLL_STATUS_TEXT.getOrDefault(t.getStatus(), ""));
            r.put("score", t.getScore());
            r.put("credits", t.getCredits());
            rows.add(r);
        }
        return rows;
    }

    /**
     * 月轴（reportMonths L260）：仅月报类报表有可选月，倒序最新在前；
     * 花名册/招聘/培训是全量台账无月轴。空数据落空列表（页面默认月落空串，预览空态不塌陷）。
     */
    public static List<String> reportMonths(String key, ReportData data) {
        TreeSet<String> months = new TreeSet<>();
        if ("transfer".equals(key)) {
            for (HrTransfer t : data.transfers()) {
                if (t.getEffectDate() != null) {
                    months.add(t.getEffectDate().toString().substring(0, 7));
                }
            }
        } else if ("attendance".equals(key)) {
            for (HrAttendanceMonthly m : data.attendanceMonthly()) {
                if (m.getMonth() != null && !m.getMonth().isEmpty()) {
                    months.add(m.getMonth());
                }
            }
        } else if ("payroll".equals(key)) {
            for (HrPayrollRun r : data.payrollRuns()) {
                if (("paid".equals(r.getStatus()) || "archived".equals(r.getStatus()))
                        && r.getMonth() != null && !r.getMonth().isEmpty()) {
                    months.add(r.getMonth());
                }
            }
        }
        List<String> rows = new ArrayList<>(months);
        Collections.reverse(rows);
        return rows;
    }

    /**
     * 字段权限掩码（maskReportRows L293）：无 SALARY_VIEW 时把 salary 标记列固定串 ****
     * （HrMasks.salary 同源，量级不外泄，null 保持空串不伪装成有值）；有码原样透传
     * （预览/导出/留痕三处共用此投影保证口径一致）。非薪资列与手机恒掩码不受此层影响。
     */
    public static List<Map<String, Object>> maskReportRows(List<ColumnDef> columns,
                                                           List<Map<String, Object>> rows, boolean canSalary) {
        if (canSalary) {
            return rows;
        }
        List<String> salaryKeys = columns.stream().filter(ColumnDef::salary).map(ColumnDef::key).toList();
        if (salaryKeys.isEmpty()) {
            return rows;
        }
        List<Map<String, Object>> masked = new ArrayList<>(rows.size());
        for (Map<String, Object> r : rows) {
            Map<String, Object> copy = new LinkedHashMap<>(r);
            for (String k : salaryKeys) {
                copy.put(k, HrMasks.salary((BigDecimal) copy.get(k)));
            }
            masked.add(copy);
        }
        return masked;
    }

    // ==================== 投影助手 ====================

    /** 手机按位掩码（logic.ts L83 maskPhone 逐字）：前 3 + **** + 后 4；空值保持空串 */
    public static String maskPhone(String v) {
        if (v == null || v.isEmpty()) {
            return "";
        }
        // slice 语义：长度不足时前段取全串、后段取全串（JS slice 越界收敛，不抛异常）
        String head = v.substring(0, Math.min(3, v.length()));
        String tail = v.substring(Math.max(0, v.length() - 4));
        return head + "****" + tail;
    }

    private static String str(Long id) {
        return id == null ? "" : String.valueOf(id);
    }

    private static String nullToEmpty(String v) {
        return v == null ? "" : v;
    }

    private static String deptName(ReportData data, Long deptId) {
        if (deptId == null) {
            return "";
        }
        return data.depts().stream().filter(d -> deptId.equals(d.getDeptId()))
                .map(HrDeptView::getDeptName).findFirst().orElse("");
    }

    private static String postName(ReportData data, Long postId) {
        if (postId == null) {
            return "";
        }
        return data.posts().stream().filter(p -> postId.equals(p.getPostId()))
                .map(HrPostView::getPostName).findFirst().orElse("");
    }

    private static String levelName(ReportData data, Long levelId) {
        if (levelId == null) {
            return "";
        }
        return data.levels().stream().filter(l -> levelId.equals(l.getId()))
                .map(HrJobLevel::getName).findFirst().orElse("");
    }

    /** 异动类型数组 JSON → 中文 join '/'（L174）；空/非法落空串不阻断整表 */
    private static String typesText(String typesJson) {
        List<String> types = parseTags(typesJson);
        List<String> texts = new ArrayList<>();
        for (String t : types) {
            texts.add(TRANSFER_TYPE_TEXT.getOrDefault(t, t));
        }
        return String.join("/", texts);
    }

    /** JSON 字符串数组解析（tags/types 共用）：空/非法落空列表（报表投影容错） */
    private static List<String> parseTags(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<String> items = JsonUtils.parseArray(json, String.class);
            return items == null ? List.of() : items;
        } catch (Exception e) {
            return List.of();
        }
    }

    /** 异动快照 JSON 解析：空/非法落空 Dict（报表投影容错，生效服务侧才严格校验） */
    private static Dict parseSnapshot(String json) {
        if (json == null || json.isBlank()) {
            return new Dict();
        }
        try {
            Dict dict = JsonUtils.parseMap(json);
            return dict == null ? new Dict() : dict;
        } catch (Exception e) {
            return new Dict();
        }
    }

    /** 快照 id 取值：契约字符串雪花兼容数字；空串/null/非法 → null（名称投影落空串） */
    private static Long snapshotLong(Dict snapshot, String field) {
        Object value = snapshot.get(field);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        String raw = value.toString().trim();
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 快照薪资取值：空串/null/非法 → null（掩码层 null 落空串，不伪装成有值） */
    private static BigDecimal snapshotSalary(Dict snapshot) {
        Object value = snapshot.get("salary");
        if (value == null) {
            return null;
        }
        String raw = value.toString().trim();
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
