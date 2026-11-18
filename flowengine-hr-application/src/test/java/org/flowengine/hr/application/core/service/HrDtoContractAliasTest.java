package org.flowengine.hr.application.core.service;

import org.flowengine.common.json.config.JacksonConfig;
import org.flowengine.hr.application.core.cmd.HrEmployeeProfileCmd;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.attendance.entity.HrPunchRecord;
import org.flowengine.hr.domain.attendance.entity.HrSchedule;
import org.flowengine.hr.domain.core.entity.HrChangeLog;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.entity.HrOffboarding;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.entity.HrRegularization;
import org.flowengine.hr.domain.core.entity.HrReminder;
import org.flowengine.hr.domain.core.entity.HrRewardPunishment;
import org.flowengine.hr.domain.core.entity.HrTalentFollow;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.projection.HrPostView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261117-chenweihua B4-T4：全量 DTO 契约保留字改名出参别名钉死（照 B3 HrInterviewTimeContractTest 先例）。
 * 应用 ObjectMapper 口径（JacksonConfig jackson3JavaTimeCustomizer 同一构建，非裸 mapper）：
 * 每个改名字段——序列化实体→JSON 含冻结 DTO 键且不含内部旧键；反序列化 DTO 形状 payload→字段落值；往返闭合。
 * 删任一 @JsonProperty 别名本用例必红。覆盖 attendance.ts/core.ts 冻结 DTO 与后端实体/投影/ Cmd 的键名缝隙。
 */
@Tag("dev")
class HrDtoContractAliasTest {

    private static JsonMapper mapper;

    @BeforeAll
    static void buildApplicationMapper() {
        JsonMapper.Builder builder = JsonMapper.builder();
        new JacksonConfig().jackson3JavaTimeCustomizer().customize(builder);
        mapper = builder.build();
    }

    private JsonNode tree(Object o) {
        return mapper.readTree(mapper.writeValueAsString(o));
    }

    // ==================== attendance.ts 保留字 time/date ====================

    @Test
    void 打卡_punchTime出参time键_入参time落punchTime_往返闭合() {
        HrPunchRecord e = new HrPunchRecord().setId(1L).setUserId(2L)
                .setPunchTime(LocalDateTime.of(2026, 11, 17, 8, 30, 0)).setSource("manual");
        JsonNode n = tree(e);
        assertTrue(n.has("time"), "attendance.ts HrPunchRecord.time 必须出参（punch.vue b.time 消费）");
        assertFalse(n.has("punchTime"), "内部列名不得泄漏");
        assertEquals("2026-11-17 08:30:00", n.get("time").asText());
        HrPunchRecord in = mapper.readValue("{\"time\":\"2026-11-17 08:30:00\"}", HrPunchRecord.class);
        assertEquals(LocalDateTime.of(2026, 11, 17, 8, 30, 0), in.getPunchTime());
        HrPunchRecord back = mapper.readValue(mapper.writeValueAsString(e), HrPunchRecord.class);
        assertEquals(e.getPunchTime(), back.getPunchTime());
    }

    @Test
    void 排班_workDate出参date键_入参date落workDate() {
        HrSchedule e = new HrSchedule().setId(1L).setUserId(2L).setWorkDate(LocalDate.of(2026, 11, 17)).setShiftId(3L);
        JsonNode n = tree(e);
        assertTrue(n.has("date"), "attendance.ts HrSchedule.date 必须出参");
        assertFalse(n.has("workDate"));
        assertEquals("2026-11-17", n.get("date").asText());
        HrSchedule in = mapper.readValue("{\"date\":\"2026-11-17\"}", HrSchedule.class);
        assertEquals(LocalDate.of(2026, 11, 17), in.getWorkDate());
        assertEquals(e.getWorkDate(), mapper.readValue(mapper.writeValueAsString(e), HrSchedule.class).getWorkDate());
    }

    @Test
    void 日汇总_workDate出参date键_入参date落workDate() {
        HrAttendanceDaily e = new HrAttendanceDaily().setId(1L).setUserId(2L).setWorkDate(LocalDate.of(2026, 11, 17)).setStatus("normal");
        JsonNode n = tree(e);
        assertTrue(n.has("date"), "attendance.ts HrAttendanceDaily.date 必须出参");
        assertFalse(n.has("workDate"));
        HrAttendanceDaily in = mapper.readValue("{\"date\":\"2026-11-17\"}", HrAttendanceDaily.class);
        assertEquals(LocalDate.of(2026, 11, 17), in.getWorkDate());
    }

    @Test
    void 余额流水_logTime出参time键_入参time落logTime() {
        HrLeaveBalanceLog e = new HrLeaveBalanceLog().setId(1L).setBalanceId(2L).setKind("grant")
                .setLogTime(LocalDateTime.of(2026, 11, 17, 9, 0, 0));
        JsonNode n = tree(e);
        assertTrue(n.has("time"), "attendance.ts HrLeaveBalanceLog.time 必须出参");
        assertFalse(n.has("logTime"));
        HrLeaveBalanceLog in = mapper.readValue("{\"time\":\"2026-11-17 09:00:00\"}", HrLeaveBalanceLog.class);
        assertEquals(LocalDateTime.of(2026, 11, 17, 9, 0, 0), in.getLogTime());
    }

    // ==================== core.ts 保留字 before/after/time/text/by ====================

    @Test
    void 变更台账_beforeValue_afterValue_createTime出参before_after_time键() {
        HrChangeLog e = new HrChangeLog().setId(1L).setEntity("employee").setField("phonenumber")
                .setBeforeValue("138*****678").setAfterValue("139*****999").setOperator("HR")
                .setCreateTime(LocalDateTime.of(2026, 11, 17, 10, 0, 0));
        JsonNode n = tree(e);
        assertTrue(n.has("before"), "core.ts HrChangeLog.before 必须出参（change-log.vue 消费）");
        assertTrue(n.has("after"), "core.ts HrChangeLog.after 必须出参");
        assertTrue(n.has("time"), "core.ts HrChangeLog.time 必须出参（change-log.vue l.time.slice 消费）");
        assertFalse(n.has("beforeValue"));
        assertFalse(n.has("afterValue"));
        assertFalse(n.has("createTime"), "createTime 在本资源即业务 time，不得以 createTime 键泄漏");
        assertEquals("138*****678", n.get("before").asText());
        assertEquals("2026-11-17 10:00:00", n.get("time").asText());
        HrChangeLog in = mapper.readValue("{\"before\":\"a\",\"after\":\"b\",\"time\":\"2026-11-17 10:00:00\"}", HrChangeLog.class);
        assertEquals("a", in.getBeforeValue());
        assertEquals("b", in.getAfterValue());
        assertEquals(LocalDateTime.of(2026, 11, 17, 10, 0, 0), in.getCreateTime());
    }

    @Test
    void 提醒_content出参text键_入参text落content() {
        HrReminder e = new HrReminder().setId(1L).setKind("birthday").setUserName("张三").setContent("生日提醒");
        JsonNode n = tree(e);
        assertTrue(n.has("text"), "core.ts HrReminder.text 必须出参（reminder.vue row.text 消费）");
        assertFalse(n.has("content"));
        assertEquals("生日提醒", n.get("text").asText());
        HrReminder in = mapper.readValue("{\"text\":\"生日提醒\"}", HrReminder.class);
        assertEquals("生日提醒", in.getContent());
    }

    @Test
    void 异动_beforeData_afterData_approvalStatus出参before_after_status键() {
        HrTransfer e = new HrTransfer().setId(1L).setUserId(2L).setTypes("[\"dept\"]")
                .setBeforeData("{\"deptId\":\"1\"}").setAfterData("{\"deptId\":\"2\"}").setApprovalStatus("draft");
        JsonNode n = tree(e);
        assertTrue(n.has("before"), "core.ts HrTransfer.before 必须出参（report definitions t.before.deptId 消费）");
        assertTrue(n.has("after"), "core.ts HrTransfer.after 必须出参");
        assertTrue(n.has("status"), "core.ts HrDocBase.status 必须出参");
        assertFalse(n.has("beforeData"));
        assertFalse(n.has("afterData"));
        assertFalse(n.has("approvalStatus"));
        assertTrue(n.get("before").isObject(), "before JSON 整块嵌入为对象");
        assertEquals("1", n.get("before").get("deptId").asText());
        HrTransfer in = mapper.readValue("{\"before\":{\"deptId\":\"1\"},\"after\":{\"deptId\":\"2\"},\"status\":\"draft\"}", HrTransfer.class);
        assertTrue(in.getBeforeData().contains("deptId"), "before 对象反序列化落 beforeData JSON 文本");
        assertEquals("draft", in.getApprovalStatus());
    }

    @Test
    void 人才跟进_followTime_content_followBy出参time_text_by键() {
        HrTalentFollow e = new HrTalentFollow().setId(1L).setTalentId(2L)
                .setFollowTime(LocalDateTime.of(2026, 11, 17, 11, 0, 0)).setContent("电话沟通").setFollowBy("HR");
        JsonNode n = tree(e);
        assertTrue(n.has("time"), "core.ts HrTalent.follows[].time 必须出参");
        assertTrue(n.has("text"), "core.ts HrTalent.follows[].text 必须出参");
        assertTrue(n.has("by"), "core.ts HrTalent.follows[].by 必须出参");
        assertFalse(n.has("followTime"));
        assertFalse(n.has("content"));
        assertFalse(n.has("followBy"));
        HrTalentFollow in = mapper.readValue("{\"time\":\"2026-11-17 11:00:00\",\"text\":\"电话沟通\",\"by\":\"HR\"}", HrTalentFollow.class);
        assertEquals(LocalDateTime.of(2026, 11, 17, 11, 0, 0), in.getFollowTime());
        assertEquals("电话沟通", in.getContent());
        assertEquals("HR", in.getFollowBy());
    }

    // ==================== HrDocBase.status（approvalStatus→status）七单据 ====================

    @Test
    void 七单据_approvalStatus出参status键_不含approvalStatus() {
        assertTrue(tree(new HrContract().setApprovalStatus("draft")).has("status"));
        assertFalse(tree(new HrContract().setApprovalStatus("draft")).has("approvalStatus"));
        assertTrue(tree(new HrOnboarding().setApprovalStatus("pending")).has("status"));
        assertFalse(tree(new HrOnboarding().setApprovalStatus("pending")).has("approvalStatus"));
        assertTrue(tree(new HrRegularization().setApprovalStatus("approved")).has("status"));
        assertTrue(tree(new HrOffboarding().setApprovalStatus("effected")).has("status"));
        assertTrue(tree(new HrRewardPunishment().setApprovalStatus("rejected")).has("status"));
        assertTrue(tree(new HrAttRequest().setApprovalStatus("cancelled")).has("status"));
        assertFalse(tree(new HrAttRequest().setApprovalStatus("cancelled")).has("approvalStatus"));
        assertEquals("draft", mapper.readValue("{\"status\":\"draft\"}", HrContract.class).getApprovalStatus());
        assertEquals("pending", mapper.readValue("{\"status\":\"pending\"}", HrAttRequest.class).getApprovalStatus());
    }

    // ==================== 主数据投影 id/name/phone/code/sort ====================

    @Test
    void 员工投影_userId_nickName_phonenumber出参id_name_phone键() {
        HrEmployeeView v = new HrEmployeeView().setUserId(5L).setNickName("张三").setPhonenumber("13800000000").setDeptId(1L);
        JsonNode n = tree(v);
        assertTrue(n.has("id"), "core.ts HrEmployee.id 必须出参（roster.vue row.id 消费）");
        assertTrue(n.has("name"), "core.ts HrEmployee.name 必须出参");
        assertTrue(n.has("phone"), "core.ts HrEmployee.phone 必须出参");
        assertFalse(n.has("userId"));
        assertFalse(n.has("nickName"));
        assertFalse(n.has("phonenumber"));
        assertEquals("5", n.get("id").asText());
        assertEquals("张三", n.get("name").asText());
    }

    @Test
    void 部门投影_deptId_deptName出参id_name键() {
        HrDeptView v = new HrDeptView().setDeptId(1L).setDeptName("技术部").setParentId(0L);
        JsonNode n = tree(v);
        assertTrue(n.has("id"), "core.ts HrDept.id 必须出参");
        assertTrue(n.has("name"), "core.ts HrDept.name 必须出参");
        assertFalse(n.has("deptId"));
        assertFalse(n.has("deptName"));
    }

    @Test
    void 岗位投影_postId_postCode_postName_postSort出参id_code_name_sort键() {
        HrPostView v = new HrPostView().setPostId(1L).setPostCode("P01").setPostName("工程师").setPostSort(3);
        JsonNode n = tree(v);
        assertTrue(n.has("id"), "core.ts HrPost.id 必须出参");
        assertTrue(n.has("code"), "core.ts HrPost.code 必须出参");
        assertTrue(n.has("name"), "core.ts HrPost.name 必须出参");
        assertTrue(n.has("sort"), "core.ts HrPost.sort 必须出参");
        assertFalse(n.has("postId"));
        assertFalse(n.has("postCode"));
        assertFalse(n.has("postName"));
        assertFalse(n.has("postSort"));
    }

    @Test
    void 员工资料Cmd_id_name_phone入参映射userId_nickName_phonenumber() {
        HrEmployeeProfileCmd cmd = mapper.readValue("{\"id\":\"5\",\"name\":\"李四\",\"phone\":\"13900000000\"}", HrEmployeeProfileCmd.class);
        assertEquals(5L, cmd.getUserId(), "前端冻结 DTO 行 id 键必须落 userId（profile.vue {...emp} 提交）");
        assertEquals("李四", cmd.getNickName());
        assertEquals("13900000000", cmd.getPhonenumber());
    }
}