package org.flowengine.pm.domain.model.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 项目实体纯规则测试：立项四态门禁文案逐字、必填缺项聚合顺序、
 * 评审结论映射、编号尾缀脏数据兜底、创建缺省。
 */
@Tag("dev")
class PmProjectTest {

    private PmProject project(String status) {
        PmProject p = new PmProject();
        p.setStatus(status);
        return p;
    }

    /** 必填项齐全 */
    private PmProject full() {
        PmProject p = project("draft");
        p.setName("示例项目");
        p.setTypeId(10L);
        p.setSponsorId(2L);
        p.setManagerId(1L);
        p.setObjectives("提升交付效率");
        p.setPlannedStart(LocalDate.of(2026, 12, 1));
        p.setPlannedEnd(LocalDate.of(2026, 12, 31));
        p.setBudgetTotal(new BigDecimal("100000"));
        return p;
    }

    private String messageOf(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getMessage();
    }

    // ---------- 状态门禁 ----------

    @Test
    void 提交评审_草稿与已驳回放行其余拒绝() {
        project("draft").requireSubmittable();
        project("rejected").requireSubmittable();
        assertEquals("只有草稿或已驳回状态可提交评审", messageOf(() -> project("active").requireSubmittable()));
        assertEquals("只有草稿或已驳回状态可提交评审", messageOf(() -> project("pending_review").requireSubmittable()));
    }

    @Test
    void 评审_待评审与评审中放行其余拒绝() {
        project("pending_review").requireReviewable();
        project("reviewing").requireReviewable();
        assertEquals("当前状态不可评审", messageOf(() -> project("draft").requireReviewable()));
    }

    @Test
    void 启动_仅已立项放行() {
        project("approved").requireStartable();
        assertEquals("只有已立项项目可启动", messageOf(() -> project("draft").requireStartable()));
    }

    @Test
    void 取消_草稿与待评审放行其余拒绝() {
        project("draft").requireCancellable();
        project("pending_review").requireCancellable();
        assertEquals("只有草稿或待评审项目可取消", messageOf(() -> project("active").requireCancellable()));
    }

    @Test
    void 归档_进行中可归档已归档可还原() {
        project("active").requireArchivable(false);
        project("archived").requireArchivable(true);
        assertEquals("只有进行中项目可归档", messageOf(() -> project("draft").requireArchivable(false)));
        assertEquals("只有已归档项目可取消归档", messageOf(() -> project("active").requireArchivable(true)));
    }

    // ---------- 必填门禁 ----------

    @Test
    void 必填_全缺按固定顺序聚合() {
        PmProject p = project("draft");
        assertEquals("提交评审前必须填写：项目名称、项目类型、发起人、拟任负责人、目标与成功标准、计划起止日期、概算预算",
                messageOf(p::requireReviewReady));
    }

    @Test
    void 必填_部分缺项保持相对顺序() {
        PmProject p = full();
        p.setObjectives(null);
        p.setBudgetTotal(null);
        assertEquals("提交评审前必须填写：目标与成功标准、概算预算", messageOf(p::requireReviewReady));
    }

    @Test
    void 必填_零预算视同未填() {
        PmProject p = full();
        p.setBudgetTotal(BigDecimal.ZERO);
        assertEquals("提交评审前必须填写：概算预算", messageOf(p::requireReviewReady));
    }

    @Test
    void 必填_齐全后查日期顺序() {
        full().requireReviewReady();
        PmProject p = full();
        p.setPlannedEnd(p.getPlannedStart().minusDays(1));
        assertEquals("计划结束日期不能早于开始日期", messageOf(p::requireReviewReady));
    }

    // ---------- 评审结论 ----------

    @Test
    void 评审结论_三值映射hold为评审中() {
        assertEquals("approved", PmProject.reviewNextStatus("approved"));
        assertEquals("rejected", PmProject.reviewNextStatus("rejected"));
        assertEquals("reviewing", PmProject.reviewNextStatus("hold"));
    }

    @Test
    void 评审结论_未知与空拒绝() {
        assertEquals("评审结论只能是 approved/rejected/hold", messageOf(() -> PmProject.reviewNextStatus("maybe")));
        assertEquals("评审结论只能是 approved/rejected/hold", messageOf(() -> PmProject.reviewNextStatus(null)));
    }

    @Test
    void 评审_驳回必须填意见通过不要求() {
        PmProject.requireReviewNote("approved", null);
        PmProject.requireReviewNote("rejected", "数据不实");
        assertEquals("驳回必须填写意见", messageOf(() -> PmProject.requireReviewNote("rejected", " ")));
        assertEquals("驳回必须填写意见", messageOf(() -> PmProject.requireReviewNote("rejected", null)));
    }

    // ---------- 创建缺省 ----------

    @Test
    void 创建缺省_草稿私有P2绿健康零计数() {
        PmProject p = new PmProject();
        p.applyCreateDefaults();
        assertEquals("draft", p.getStatus());
        assertEquals("private", p.getVisibility());
        assertEquals("P2", p.getPriority());
        assertEquals("green", p.getHealth());
        assertEquals("0", p.getHealthManual());
        assertEquals(0, p.getProgress());
        assertEquals(0, p.getTaskSeq());
        assertEquals(0, p.getVersion());
    }

    @Test
    void 创建缺省_显式可见性与优先级保留() {
        PmProject p = new PmProject();
        p.setVisibility("public");
        p.setPriority("P0");
        p.applyCreateDefaults();
        assertEquals("public", p.getVisibility());
        assertEquals("P0", p.getPriority());
    }

    // ---------- 编号尾缀 ----------

    @Test
    void 编号尾缀_正常取数() {
        assertEquals(3, PmProject.numericSuffix("SW-2026-0003", "SW-2026-"));
        assertEquals(12, PmProject.numericSuffix("SW12", "SW"));
    }

    @Test
    void 编号尾缀_脏数据按零兜底() {
        assertEquals(0, PmProject.numericSuffix(null, "SW-2026-"));
        assertEquals(0, PmProject.numericSuffix("XX-2026-0003", "SW-2026-"));
        assertEquals(0, PmProject.numericSuffix("SW-2026-", "SW-2026-"));
        assertEquals(0, PmProject.numericSuffix("SW-2026-abc", "SW-2026-"));
        assertEquals(0, PmProject.numericSuffix("SW-2026-99999999999999999999", "SW-2026-"));
    }
}