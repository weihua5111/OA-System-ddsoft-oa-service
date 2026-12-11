package org.flowengine.okr.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.enums.ObjectiveStatusEnum;
import org.flowengine.okr.domain.enums.ObjectiveVisibilityEnum;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 目标实体的领域规则测试。
 *
 * <p>这些规则原先散在 ObjectiveApplicationService 的 create/update/abandon 里，
 * 实体只是数据袋。搬进实体后，任何入口改这个实体都过同一套校验。
 * 本测试锁住搬迁后的行为与搬迁前逐字一致——包括异常文案，
 * 因为前端可能按文案提示，改字等于改对外表现。
 */
@Tag("dev")
class FeOkrObjectiveTest {

    private FeOkrObjective objective() {
        return new FeOkrObjective().setTitle("提升交付质量").setOwnerId(1001L).setCycleId(10L);
    }

    // ---------- requireIdentity ----------

    @Test
    void 标题与负责人齐备时通过() {
        assertDoesNotThrow(() -> objective().requireIdentity());
    }

    @Test
    void 标题为空或空白均拒绝() {
        assertThrows(ServiceException.class, () -> objective().setTitle(null).requireIdentity());
        assertThrows(ServiceException.class, () -> objective().setTitle("").requireIdentity());
        assertThrows(ServiceException.class, () -> objective().setTitle("   ").requireIdentity());
    }

    @Test
    void 负责人为空拒绝() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> objective().setOwnerId(null).requireIdentity());
        assertEquals("目标负责人不能为空", ex.getMessage());
    }

    @Test
    void 标题缺失的文案与搬迁前一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> objective().setTitle(null).requireIdentity());
        assertEquals("目标标题不能为空", ex.getMessage());
    }

    // ---------- requireMutable ----------

    @Test
    void 已放弃的目标不可修改() {
        FeOkrObjective o = objective().setStatus(ObjectiveStatusEnum.ABANDONED.getCode());
        ServiceException ex = assertThrows(ServiceException.class, o::requireMutable);
        assertEquals("目标已放弃，不能再修改", ex.getMessage());
    }

    @Test
    void 进行中与已完成的状态可修改() {
        assertDoesNotThrow(() -> objective().setStatus(ObjectiveStatusEnum.ACTIVE.getCode()).requireMutable());
        assertDoesNotThrow(() -> objective().setStatus(null).requireMutable());
    }

    // ---------- alignToParent ----------

    @Test
    void 无父目标时归一为顶层且层级为1() {
        FeOkrObjective o = objective().setParentId(null);
        o.alignToParent(null);
        assertEquals(0L, o.getParentId(), "null 必须归一为 0，避免库里两种顶层表示并存");
        assertEquals(1, o.getLevel());
    }

    @Test
    void 显式传0同样视为顶层() {
        FeOkrObjective o = objective().setParentId(0L);
        o.alignToParent(null);
        assertEquals(1, o.getLevel());
    }

    @Test
    void 有父目标时层级为父级加1() {
        FeOkrObjective parent = objective().setId(5L).setLevel(3);
        FeOkrObjective child = objective().setParentId(5L);
        child.alignToParent(parent);
        assertEquals(4, child.getLevel());
    }

    @Test
    void 父级层级缺失时按2兜底() {
        FeOkrObjective parent = objective().setId(5L).setLevel(null);
        FeOkrObjective child = objective().setParentId(5L);
        child.alignToParent(parent);
        assertEquals(2, child.getLevel(), "历史脏数据不应让新建失败");
    }

    @Test
    void 父目标不存在时拒绝() {
        FeOkrObjective o = objective().setParentId(99L);
        ServiceException ex = assertThrows(ServiceException.class, () -> o.alignToParent(null));
        assertEquals("父目标不存在或已删除", ex.getMessage());
    }

    @Test
    void 跨周期对齐被拒绝() {
        FeOkrObjective parent = objective().setId(5L).setCycleId(20L).setLevel(1);
        FeOkrObjective child = objective().setParentId(5L).setCycleId(10L);
        ServiceException ex = assertThrows(ServiceException.class, () -> child.alignToParent(parent));
        assertEquals("父目标与当前目标不属于同一周期，不能建立对齐关系", ex.getMessage());
    }

    // ---------- initForCreate ----------

    @Test
    void 创建缺省值只补空不覆盖显式值() {
        FeOkrObjective o = objective();
        o.initForCreate();
        assertEquals(ObjectiveStatusEnum.ACTIVE.getCode(), o.getStatus());
        assertEquals("0", o.getDelFlag());
        assertEquals(0, o.getProgress());

        FeOkrObjective explicit = objective()
                .setStatus(ObjectiveStatusEnum.ABANDONED.getCode()).setProgress(60);
        explicit.initForCreate();
        assertEquals(ObjectiveStatusEnum.ABANDONED.getCode(), explicit.getStatus(), "显式状态不被覆盖");
        assertEquals(60, explicit.getProgress(), "显式进度不被覆盖");
    }

    // ---------- abandonWith ----------

    @Test
    void 放弃必须填原因() {
        FeOkrObjective o = objective();
        assertEquals("放弃目标必须填写原因",
                assertThrows(ServiceException.class, () -> o.abandonWith(null)).getMessage());
        assertThrows(ServiceException.class, () -> o.abandonWith("  "));
    }

    @Test
    void 放弃时状态与原因一起落() {
        FeOkrObjective o = objective();
        o.abandonWith("资源不足，本周期不再推进");
        assertEquals(ObjectiveStatusEnum.ABANDONED.getCode(), o.getStatus());
        assertEquals("资源不足，本周期不再推进", o.getAbandonReason());
    }

    @Test
    void 放弃失败时不留半状态() {
        FeOkrObjective o = objective().setStatus(ObjectiveStatusEnum.ACTIVE.getCode());
        assertThrows(ServiceException.class, () -> o.abandonWith(""));
        assertEquals(ObjectiveStatusEnum.ACTIVE.getCode(), o.getStatus(), "校验失败不得改状态");
        assertEquals(null, o.getAbandonReason());
    }

    // ---------- isAuthor ----------

    @Test
    void 负责人与创建人都算作者() {
        FeOkrObjective o = objective().setOwnerId(1001L).setCreateBy(2002L);
        assertTrue(o.isAuthor(1001L), "负责人是作者");
        assertTrue(o.isAuthor(2002L), "创建人也是作者");
        assertFalse(o.isAuthor(3003L));
        assertFalse(o.isAuthor(null), "null 一律不是作者，不能因为 equals 反向调用而 NPE 或误判");
    }

    @Test
    void 负责人为空时创建人仍可判定() {
        FeOkrObjective o = objective().setOwnerId(null).setCreateBy(2002L);
        assertTrue(o.isAuthor(2002L));
        assertFalse(o.isAuthor(1001L));
    }

    // ---------- isPublicWall / applyVisibility ----------

    @Test
    void 公开墙标记只认字符串1() {
        assertFalse(objective().setIsPublic(null).isPublicWall());
        assertFalse(objective().setIsPublic("0").isPublicWall());
        assertFalse(objective().setIsPublic("true").isPublicWall());
        assertTrue(objective().setIsPublic("1").isPublicWall());
    }

    /**
     * 档位与 is_public 必须同源：公开墙列表按 is_public 取数、详情页按档位显示文案，
     * 两者不一致会让同一条目标在两处说法不一。
     */
    @Test
    void 落档位时同步反推公开墙标记() {
        FeOkrObjective o = objective();
        o.applyVisibility(ObjectiveVisibilityEnum.PUBLIC_WALL);
        assertEquals(ObjectiveVisibilityEnum.PUBLIC_WALL.getCode(), o.getVisibility());
        assertEquals("1", o.getIsPublic());

        o.applyVisibility(ObjectiveVisibilityEnum.DEFAULT);
        assertEquals(ObjectiveVisibilityEnum.DEFAULT.getCode(), o.getVisibility());
        assertEquals("0", o.getIsPublic(), "非公开墙档位必须把 is_public 置 0，否则摘不下墙");
    }

    @Test
    void 每个档位都与其公开墙属性一致() {
        for (ObjectiveVisibilityEnum v : ObjectiveVisibilityEnum.values()) {
            FeOkrObjective o = objective();
            o.applyVisibility(v);
            assertEquals(v.getCode(), o.getVisibility());
            assertEquals(v.isPublicWall() ? "1" : "0", o.getIsPublic(),
                    "档位 " + v + " 的 is_public 必须由 isPublicWall() 反推");
        }
    }
}
