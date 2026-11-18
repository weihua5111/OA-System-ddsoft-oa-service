package org.flowengine.hr.application.core.service;

import org.flowengine.common.json.config.JacksonConfig;
import org.flowengine.hr.application.attendance.vo.HrAttRequestVo;
import org.flowengine.hr.application.core.vo.HrBlacklistVo;
import org.flowengine.hr.application.core.vo.HrContractVo;
import org.flowengine.hr.application.core.vo.HrOffboardingVo;
import org.flowengine.hr.application.core.vo.HrOnboardingVo;
import org.flowengine.hr.application.core.vo.HrRegularizationVo;
import org.flowengine.hr.application.core.vo.HrRewardPunishmentVo;
import org.flowengine.hr.application.core.vo.HrTransferVo;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.core.entity.HrBlacklist;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.entity.HrOffboarding;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.entity.HrRegularization;
import org.flowengine.hr.domain.core.entity.HrRewardPunishment;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261117-chenweihua B4-T4：审计公共列 VO 承接钉死（照 B2 HrPayrollRunVo / B3 HrRecruitDemandVo 先例）。
 * 冻结 DTO HrDocBase/HrBlacklist 期望 createBy/createTime 出参，实体公共列 @JsonIgnore，必须经 VO 显式回填。
 * 应用 ObjectMapper 口径：VO 序列化含 createBy/createTime（createTime yyyy-MM-dd HH:mm:ss）+ status（单据），
 * 不含 approvalStatus 内部键。request.vue createTime 排序 / blacklist.vue 录入人时间列消费由此保障。
 */
@Tag("dev")
class HrAuditVoContractTest {

    private static JsonMapper mapper;
    private static final LocalDateTime T = LocalDateTime.of(2026, 11, 17, 10, 30, 0);

    @BeforeAll
    static void buildApplicationMapper() {
        JsonMapper.Builder builder = JsonMapper.builder();
        new JacksonConfig().jackson3JavaTimeCustomizer().customize(builder);
        mapper = builder.build();
    }

    private JsonNode tree(Object o) {
        return mapper.readTree(mapper.writeValueAsString(o));
    }

    private void assertAudit(JsonNode n, boolean withStatus) {
        assertTrue(n.has("createBy"), "契约 createBy 必须经 VO 出参");
        assertTrue(n.has("createTime"), "契约 createTime 必须经 VO 出参");
        assertEquals("1001", n.get("createBy").asText());
        assertEquals("2026-11-17 10:30:00", n.get("createTime").asText(), "createTime 全局 yyyy-MM-dd HH:mm:ss 格式");
        if (withStatus) {
            assertTrue(n.has("status"), "HrDocBase.status 必须出参");
            assertFalse(n.has("approvalStatus"), "内部 approvalStatus 键不得泄漏");
            assertEquals("draft", n.get("status").asText());
        }
    }

    @Test
    void 合同VO_回填createBy_createTime_status() {
        HrContract e = new HrContract().setId(1L).setApprovalStatus("draft").setCreateBy("1001").setCreateTime(T);
        assertAudit(tree(HrContractVo.from(e)), true);
    }

    @Test
    void 入职VO_回填createBy_createTime_status() {
        HrOnboarding e = new HrOnboarding().setId(1L).setApprovalStatus("draft").setCreateBy("1001").setCreateTime(T);
        assertAudit(tree(HrOnboardingVo.from(e)), true);
    }

    @Test
    void 转正VO_回填createBy_createTime_status() {
        HrRegularization e = new HrRegularization().setId(1L).setApprovalStatus("draft").setCreateBy("1001").setCreateTime(T);
        assertAudit(tree(HrRegularizationVo.from(e)), true);
    }

    @Test
    void 异动VO_回填createBy_createTime_status_before_after() {
        HrTransfer e = new HrTransfer().setId(1L).setApprovalStatus("draft").setCreateBy("1001").setCreateTime(T)
                .setBeforeData("{\"deptId\":\"1\"}").setAfterData("{\"deptId\":\"2\"}");
        JsonNode n = tree(HrTransferVo.from(e));
        assertAudit(n, true);
        assertTrue(n.has("before") && n.get("before").isObject(), "before 快照整块出参");
        assertTrue(n.has("after") && n.get("after").isObject(), "after 快照整块出参");
    }

    @Test
    void 离职VO_回填createBy_createTime_status() {
        HrOffboarding e = new HrOffboarding().setId(1L).setApprovalStatus("draft").setCreateBy("1001").setCreateTime(T);
        assertAudit(tree(HrOffboardingVo.from(e)), true);
    }

    @Test
    void 奖惩VO_回填createBy_createTime_status() {
        HrRewardPunishment e = new HrRewardPunishment().setId(1L).setApprovalStatus("draft").setCreateBy("1001").setCreateTime(T);
        assertAudit(tree(HrRewardPunishmentVo.from(e)), true);
    }

    @Test
    void 假勤VO_回填createBy_createTime_status() {
        HrAttRequest e = new HrAttRequest().setId(1L).setApprovalStatus("draft").setCreateBy("1001").setCreateTime(T)
                .setStartTime(T).setEndTime(T);
        JsonNode n = tree(HrAttRequestVo.from(e));
        assertAudit(n, true);
        assertEquals("2026-11-17 10:30:00", n.get("startTime").asText(), "startTime 契约字符串格式");
    }

    @Test
    void 黑名单VO_回填createBy_createTime_无status() {
        HrBlacklist e = new HrBlacklist().setId(1L).setName("张三").setCreateBy("1001").setCreateTime(T);
        JsonNode n = tree(HrBlacklistVo.from(e));
        assertAudit(n, false);
        assertFalse(n.has("status"), "HrBlacklist 契约无 status 字段，不扩字段");
    }

    @Test
    void createTime为空_VO出参null不炸() {
        HrContract e = new HrContract().setId(1L).setApprovalStatus("draft").setCreateBy("1001");
        JsonNode n = tree(HrContractVo.from(e));
        assertTrue(n.has("createBy"));
        assertTrue(n.get("createTime").isNull(), "createTime null 安全出参（前端空态）");
    }
}