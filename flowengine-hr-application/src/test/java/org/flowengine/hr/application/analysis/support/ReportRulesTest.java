package org.flowengine.hr.application.analysis.support;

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
import org.flowengine.hr.application.core.support.HrJsonTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261117-chenweihua：B4-T1 ReportRules 六报表列对账 + 行投影 + 掩码钉死
 * （逐字对照前端真源 D:\dev\oa-web\src\views\hr\analysis\report\definitions.ts
 * REPORT_COLUMNS L74-140 / 各 buildXxxRows / reportMonths L260 / maskReportRows L293）。
 * 列键/列题/salary 标记逐字一致；手机恒掩码、身份证/银行卡/住址整列不进报表；
 * 薪资列无 SALARY_VIEW 固定 ****（null 保持空串）；薪酬汇总仅 paid/archived。
 * 改任一列定义或投影口径本类对应用例必红。
 */
@Tag("dev")
class ReportRulesTest {

    /** JsonUtils 静态初始化需 ObjectMapper Bean（B0-T7 HrJsonTestSupport 先例，不改生产代码） */
    @BeforeAll
    static void initJson() {
        HrJsonTestSupport.ensureInitialized();
    }

    private static ReportRules.ReportData data(List<HrEmployeeView> employees, List<HrDeptView> depts,
                                               List<HrPostView> posts, List<HrJobLevel> levels,
                                               List<HrTransfer> transfers, List<HrAttendanceMonthly> monthly,
                                               List<HrPayrollRun> runs, List<HrPayrollDetail> details,
                                               List<HrCandidate> candidates, List<HrTrainingEnrollment> enrollments,
                                               List<HrCourse> courses) {
        return new ReportRules.ReportData(employees, depts, posts, levels, transfers, monthly,
                runs, details, candidates, enrollments, courses);
    }

    private static ReportRules.ReportData empty() {
        return data(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of());
    }

    private static HrEmployeeView emp(long id, String no, String name, Long deptId, Long postId, Long levelId) {
        HrEmployeeView e = new HrEmployeeView();
        e.setUserId(id);
        e.setEmployeeNo(no);
        e.setNickName(name);
        e.setDeptId(deptId);
        e.setPostId(postId);
        e.setLevelId(levelId);
        e.setEmpStatus("regular");
        return e;
    }

    private static void assertColumns(String key, String[][] expected) {
        List<ReportRules.ColumnDef> cols = ReportRules.REPORT_COLUMNS.get(key);
        assertEquals(expected.length, cols.size(), key + " 列数");
        for (int i = 0; i < expected.length; i += 1) {
            assertEquals(expected[i][0], cols.get(i).key(), key + " 列键序 " + i);
            assertEquals(expected[i][1], cols.get(i).title(), key + " 列题序 " + i);
            assertEquals(expected[i][2].equals("salary"), cols.get(i).salary(), key + " salary 标记 " + i);
        }
    }

    // ===== 列定义对账（definitions.ts REPORT_COLUMNS 逐字） =====

    @Test
    void reportColumns_六报表列键列题salary标记逐字() {
        assertColumns("roster", new String[][]{
                {"employeeNo", "工号", ""}, {"name", "姓名", ""}, {"deptName", "部门", ""},
                {"postName", "岗位", ""}, {"levelName", "职级", ""}, {"statusText", "状态", ""},
                {"entryDate", "入职日期", ""}, {"education", "学历", ""}, {"phone", "手机号", ""}});
        assertColumns("transfer", new String[][]{
                {"employeeNo", "工号", ""}, {"userName", "姓名", ""}, {"typesText", "异动类型", ""},
                {"beforeDept", "原部门", ""}, {"afterDept", "新部门", ""}, {"beforePost", "原岗位", ""},
                {"afterPost", "新岗位", ""}, {"effectDate", "生效日期", ""}, {"statusText", "状态", ""},
                {"salaryBefore", "原薪资", "salary"}, {"salaryAfter", "新薪资", "salary"}});
        assertColumns("attendance", new String[][]{
                {"employeeNo", "工号", ""}, {"userName", "姓名", ""}, {"deptName", "部门", ""},
                {"month", "月份", ""}, {"shouldDays", "应出勤", ""}, {"actualDays", "实出勤", ""},
                {"lateCount", "迟到", ""}, {"earlyCount", "早退", ""}, {"absentCount", "旷工", ""},
                {"leaveHours", "请假(h)", ""}, {"overtimeHours", "加班(h)", ""}, {"lockedText", "锁定", ""}});
        assertColumns("payroll", new String[][]{
                {"deptName", "部门", ""}, {"headcount", "人数", ""}, {"gross", "应发", "salary"},
                {"socialPersonal", "社保个人", "salary"}, {"housingFundPersonal", "公积金个人", "salary"},
                {"tax", "个税", "salary"}, {"net", "实发", "salary"}});
        assertColumns("recruit", new String[][]{
                {"name", "姓名", ""}, {"phone", "手机号", ""}, {"email", "邮箱", ""},
                {"channel", "渠道", ""}, {"tagsText", "标签", ""}, {"blacklistText", "黑名单", ""},
                {"createTime", "创建时间", ""}});
        assertColumns("training", new String[][]{
                {"employeeNo", "工号", ""}, {"userName", "姓名", ""}, {"deptName", "部门", ""},
                {"courseName", "课程", ""}, {"statusText", "状态", ""}, {"score", "成绩", ""},
                {"credits", "学分", ""}});
        assertEquals(java.util.Set.of("roster", "transfer", "attendance", "payroll", "recruit", "training"),
                ReportRules.REPORTS.keySet(), "白名单 6 值");
    }

    // ===== roster：全档案口径/手机恒掩码/敏感整列剔除 =====

    @Test
    void roster_含离职退休_手机掩码_身份证银行卡住址不进报表() {
        HrEmployeeView regular = emp(1, "20260001", "张三", 10L, 20L, 100L);
        regular.setPhonenumber("13812345678");
        regular.setEducation("本科");
        regular.setEntryDate(LocalDate.parse("2026-01-05"));
        regular.setIdCard("110101199001011234");
        regular.setBankCard("6222021234567890");
        regular.setAddress("某住址");
        HrEmployeeView left = emp(2, "20260002", "李四", 10L, 20L, 100L);
        left.setEmpStatus("left");
        HrDeptView dept = new HrDeptView();
        dept.setDeptId(10L);
        dept.setDeptName("研发部");
        HrPostView post = new HrPostView();
        post.setPostId(20L);
        post.setPostName("工程师");
        HrJobLevel level = new HrJobLevel();
        level.setId(100L);
        level.setName("P5");
        ReportRules.BuiltReport built = ReportRules.buildReport(new ReportRules.BuildArgs("roster", "",
                data(List.of(regular, left), List.of(dept), List.of(post), List.of(level),
                        List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of())));
        assertEquals(2, built.rows().size(), "花名册全量档案口径含离职");
        Map<String, Object> r0 = built.rows().get(0);
        assertEquals("138****5678", r0.get("phone"));
        assertEquals("正式", r0.get("statusText"));
        assertEquals("研发部", r0.get("deptName"));
        assertEquals("工程师", r0.get("postName"));
        assertEquals("P5", r0.get("levelName"));
        assertEquals("2026-01-05", r0.get("entryDate"));
        assertTrue(r0.keySet().stream().noneMatch(k -> k.equals("idCard") || k.equals("bankCard")
                || k.equals("address")), "身份证/银行卡/住址整列剔除");
        assertEquals("离职", built.rows().get(1).get("statusText"));
    }

    // ===== transfer：生效月过滤/类型中文/快照投影/缺档案占位 =====

    @Test
    void transfer_按生效月过滤_类型join_薪资列投影_缺档案userId占位() {
        HrTransfer in = new HrTransfer();
        in.setId(5L);
        in.setUserId(1L);
        in.setTypes("[\"dept\",\"salary\"]");
        in.setBeforeData("{\"deptId\":\"10\",\"postId\":\"20\",\"salary\":8000}");
        in.setAfterData("{\"deptId\":\"11\",\"postId\":\"21\",\"salary\":9500.5}");
        in.setEffectDate(LocalDate.parse("2026-11-10"));
        in.setApprovalStatus("effected");
        HrTransfer otherMonth = new HrTransfer();
        otherMonth.setId(6L);
        otherMonth.setUserId(1L);
        otherMonth.setTypes("[\"post\"]");
        otherMonth.setEffectDate(LocalDate.parse("2026-10-01"));
        otherMonth.setApprovalStatus("effected");
        HrTransfer orphan = new HrTransfer();
        orphan.setId(7L);
        orphan.setUserId(999L);
        orphan.setTypes("[\"level\"]");
        orphan.setBeforeData(null);
        orphan.setAfterData("{bad json");
        orphan.setEffectDate(LocalDate.parse("2026-11-20"));
        orphan.setApprovalStatus("pending");
        HrDeptView d10 = new HrDeptView();
        d10.setDeptId(10L);
        d10.setDeptName("研发部");
        HrDeptView d11 = new HrDeptView();
        d11.setDeptId(11L);
        d11.setDeptName("产品部");
        HrPostView p20 = new HrPostView();
        p20.setPostId(20L);
        p20.setPostName("工程师");
        HrPostView p21 = new HrPostView();
        p21.setPostId(21L);
        p21.setPostName("产品工程师");
        ReportRules.BuiltReport built = ReportRules.buildReport(new ReportRules.BuildArgs("transfer", "2026-11",
                data(List.of(emp(1, "20260001", "张三", 10L, 20L, 100L)), List.of(d10, d11),
                        List.of(p20, p21), List.of(), List.of(in, otherMonth, orphan), List.of(),
                        List.of(), List.of(), List.of(), List.of(), List.of())));
        assertEquals(2, built.rows().size(), "跨月异动不落本月");
        Map<String, Object> r0 = built.rows().get(0);
        assertEquals("部门/薪资", r0.get("typesText"));
        assertEquals("研发部", r0.get("beforeDept"));
        assertEquals("产品部", r0.get("afterDept"));
        assertEquals("工程师", r0.get("beforePost"));
        assertEquals("产品工程师", r0.get("afterPost"));
        assertEquals("已生效", r0.get("statusText"));
        assertEquals(0, new BigDecimal("8000").compareTo((BigDecimal) r0.get("salaryBefore")));
        assertEquals(0, new BigDecimal("9500.5").compareTo((BigDecimal) r0.get("salaryAfter")));
        Map<String, Object> r1 = built.rows().get(1);
        assertEquals("999", r1.get("userName"), "缺档案姓名以 userId 占位");
        assertEquals("", r1.get("employeeNo"));
        assertEquals("", r1.get("beforeDept"), "脏快照容错落空投影不阻断整表");
        assertEquals("待审批", r1.get("statusText"));
    }

    // ===== attendance：月过滤/锁定文本 =====

    @Test
    void attendance_按月过滤_锁定文本_缺档案部门空串() {
        HrAttendanceMonthly locked = new HrAttendanceMonthly();
        locked.setId(1L);
        locked.setUserId(1L);
        locked.setMonth("2026-11");
        locked.setShouldDays(new BigDecimal("21"));
        locked.setActualDays(new BigDecimal("20.5"));
        locked.setLateCount(1);
        locked.setEarlyCount(0);
        locked.setAbsentCount(0);
        locked.setLeaveHours(new BigDecimal("4"));
        locked.setOvertimeHours(new BigDecimal("6"));
        locked.setLocked(true);
        HrAttendanceMonthly other = new HrAttendanceMonthly();
        other.setId(2L);
        other.setUserId(1L);
        other.setMonth("2026-10");
        other.setLocked(false);
        ReportRules.BuiltReport built = ReportRules.buildReport(new ReportRules.BuildArgs("attendance", "2026-11",
                data(List.of(emp(1, "20260001", "张三", 10L, 20L, 100L)), List.of(), List.of(), List.of(),
                        List.of(), List.of(locked, other), List.of(), List.of(), List.of(), List.of(), List.of())));
        assertEquals(1, built.rows().size());
        assertEquals("已锁定", built.rows().get(0).get("lockedText"));
        assertEquals("20260001", built.rows().get(0).get("employeeNo"));
        assertEquals("", built.rows().get(0).get("deptName"), "部门主数据缺投影落空串");
    }

    // ===== payroll：paid/archived 门/部门桶 =====

    @Test
    void payroll_仅paid与archived核算计入_部门桶金额投影() {
        HrPayrollRun paid = new HrPayrollRun();
        paid.setId(1L);
        paid.setMonth("2026-11");
        paid.setStatus("paid");
        HrPayrollRun draft = new HrPayrollRun();
        draft.setId(2L);
        draft.setMonth("2026-11");
        draft.setStatus("draft");
        HrPayrollDetail d1 = new HrPayrollDetail();
        d1.setRunId(1L);
        d1.setUserId(1L);
        d1.setGross(new BigDecimal("10000"));
        d1.setNet(new BigDecimal("8500"));
        d1.setSocialPersonal(new BigDecimal("800"));
        d1.setHousingFundPersonal(new BigDecimal("500"));
        d1.setTax(new BigDecimal("200"));
        HrPayrollDetail d2 = new HrPayrollDetail();
        d2.setRunId(2L);
        d2.setUserId(1L);
        d2.setGross(new BigDecimal("99999"));
        d2.setNet(new BigDecimal("99999"));
        HrDeptView dept = new HrDeptView();
        dept.setDeptId(10L);
        dept.setDeptName("研发部");
        ReportRules.BuiltReport built = ReportRules.buildReport(new ReportRules.BuildArgs("payroll", "2026-11",
                data(List.of(emp(1, "20260001", "张三", 10L, 20L, 100L)), List.of(dept), List.of(), List.of(),
                        List.of(), List.of(), List.of(paid, draft), List.of(d1, d2), List.of(), List.of(), List.of())));
        assertEquals(1, built.rows().size());
        Map<String, Object> r = built.rows().get(0);
        assertEquals("研发部", r.get("deptName"));
        assertEquals(1, r.get("headcount"));
        assertEquals(0, new BigDecimal("10000").compareTo((BigDecimal) r.get("gross")), "draft 明细不计入");
        assertEquals(0, new BigDecimal("8500").compareTo((BigDecimal) r.get("net")));
    }

    // ===== recruit：手机掩码/tags/黑名单/创建时间 =====

    @Test
    void recruit_手机掩码_tags_join_黑名单是否() {
        HrCandidate c = new HrCandidate();
        c.setId(1L);
        c.setName("候选甲");
        c.setPhone("13912345678");
        c.setEmail("a@b.com");
        c.setChannel("内推");
        c.setTags("[\"Java\",\"后端\"]");
        c.setBlacklistHit(true);
        c.setCreateTime(LocalDateTime.parse("2026-11-01T09:30:00"));
        HrCandidate c2 = new HrCandidate();
        c2.setId(2L);
        c2.setName("候选乙");
        c2.setPhone(null);
        c2.setTags(null);
        c2.setBlacklistHit(false);
        ReportRules.BuiltReport built = ReportRules.buildReport(new ReportRules.BuildArgs("recruit", "",
                data(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                        List.of(), List.of(), List.of(c, c2), List.of(), List.of())));
        Map<String, Object> r0 = built.rows().get(0);
        assertEquals("139****5678", r0.get("phone"));
        assertEquals("Java/后端", r0.get("tagsText"));
        assertEquals("是", r0.get("blacklistText"));
        assertEquals("2026-11-01 09:30:00", r0.get("createTime"));
        Map<String, Object> r1 = built.rows().get(1);
        assertEquals("", r1.get("phone"), "空手机保持空串");
        assertEquals("", r1.get("tagsText"));
        assertEquals("否", r1.get("blacklistText"));
        assertEquals("", r1.get("createTime"));
    }

    // ===== training：课程缺投影占位/状态文本 =====

    @Test
    void training_课程缺投影courseId占位_状态文本() {
        HrTrainingEnrollment t = new HrTrainingEnrollment();
        t.setId(1L);
        t.setUserId(1L);
        t.setCourseId(77L);
        t.setStatus("completed");
        t.setScore(new BigDecimal("92"));
        t.setCredits(new BigDecimal("3"));
        HrTrainingEnrollment t2 = new HrTrainingEnrollment();
        t2.setId(2L);
        t2.setUserId(1L);
        t2.setCourseId(88L);
        t2.setStatus("cancelled");
        HrCourse course = new HrCourse();
        course.setId(77L);
        course.setName("Java 进阶");
        ReportRules.BuiltReport built = ReportRules.buildReport(new ReportRules.BuildArgs("training", "",
                data(List.of(emp(1, "20260001", "张三", 10L, 20L, 100L)), List.of(), List.of(), List.of(),
                        List.of(), List.of(), List.of(), List.of(), List.of(), List.of(t, t2), List.of(course))));
        assertEquals("Java 进阶", built.rows().get(0).get("courseName"));
        assertEquals("已完成", built.rows().get(0).get("statusText"));
        assertEquals("88", built.rows().get(1).get("courseName"), "课程缺投影以 courseId 占位");
        assertEquals("已取消", built.rows().get(1).get("statusText"));
    }

    // ===== reportMonths：倒序去重/paid与archived月轴/台账无月轴 =====

    @Test
    void reportMonths_倒序去重_薪酬仅paid与archived_台账无月轴() {
        HrTransfer t1 = new HrTransfer();
        t1.setEffectDate(LocalDate.parse("2026-09-10"));
        HrTransfer t2 = new HrTransfer();
        t2.setEffectDate(LocalDate.parse("2026-11-01"));
        HrTransfer t3 = new HrTransfer();
        t3.setEffectDate(LocalDate.parse("2026-11-20"));
        assertEquals(List.of("2026-11", "2026-09"), ReportRules.reportMonths("transfer",
                data(List.of(), List.of(), List.of(), List.of(), List.of(t1, t2, t3), List.of(),
                        List.of(), List.of(), List.of(), List.of(), List.of())));
        HrPayrollRun paid = new HrPayrollRun();
        paid.setMonth("2026-10");
        paid.setStatus("paid");
        HrPayrollRun archived = new HrPayrollRun();
        archived.setMonth("2026-09");
        archived.setStatus("archived");
        HrPayrollRun draft = new HrPayrollRun();
        draft.setMonth("2026-11");
        draft.setStatus("draft");
        assertEquals(List.of("2026-10", "2026-09"), ReportRules.reportMonths("payroll",
                data(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                        List.of(paid, archived, draft), List.of(), List.of(), List.of(), List.of())));
        assertTrue(ReportRules.reportMonths("roster", empty()).isEmpty(), "全量台账无月轴");
        assertTrue(ReportRules.reportMonths("recruit", empty()).isEmpty());
        assertTrue(ReportRules.reportMonths("training", empty()).isEmpty());
    }

    // ===== maskReportRows：有码透传/无码****/null空串/非薪资列不受影响 =====

    @Test
    void maskReportRows_有码原样透传_无码薪资列固定星号_null保持空串() {
        List<ReportRules.ColumnDef> cols = ReportRules.REPORT_COLUMNS.get("transfer");
        Map<String, Object> row = new java.util.LinkedHashMap<>();
        row.put("employeeNo", "20260001");
        row.put("salaryBefore", new BigDecimal("8000"));
        row.put("salaryAfter", null);
        List<Map<String, Object>> rows = List.of(row);
        assertSame(rows, ReportRules.maskReportRows(cols, rows, true), "有码同一引用透传");
        List<Map<String, Object>> masked = ReportRules.maskReportRows(cols, rows, false);
        assertEquals("****", masked.get(0).get("salaryBefore"), "R49 固定串量级不外泄");
        assertEquals("", masked.get(0).get("salaryAfter"), "null 保持空串不伪装成有值");
        assertEquals("20260001", masked.get(0).get("employeeNo"), "非薪资列不受影响");
        assertEquals(0, new BigDecimal("8000").compareTo((BigDecimal) row.get("salaryBefore")), "原行不被修改");
    }

    @Test
    void maskReportRows_无薪资列报表原样透传() {
        List<Map<String, Object>> rows = List.of(Map.of("name", "张三"));
        assertSame(rows, ReportRules.maskReportRows(ReportRules.REPORT_COLUMNS.get("roster"), rows, false));
    }

    // ===== maskPhone：slice 语义边界 =====

    @Test
    void maskPhone_空串保持_短串slice收敛不抛异常() {
        assertEquals("", ReportRules.maskPhone(null));
        assertEquals("", ReportRules.maskPhone(""));
        assertEquals("138****5678", ReportRules.maskPhone("13812345678"));
        assertEquals("12****12", ReportRules.maskPhone("12"), "JS slice 越界收敛同口径");
    }

    // ===== 空数据各报表落空列表不塌陷 =====

    @Test
    void buildReport_空数据六报表均落空列表() {
        for (String key : ReportRules.REPORTS.keySet()) {
            ReportRules.BuiltReport built = ReportRules.buildReport(new ReportRules.BuildArgs(key, "2026-11", empty()));
            assertTrue(built.rows().isEmpty(), key + " 空态不塌陷");
            assertEquals(ReportRules.REPORT_COLUMNS.get(key), built.columns());
        }
    }
}
