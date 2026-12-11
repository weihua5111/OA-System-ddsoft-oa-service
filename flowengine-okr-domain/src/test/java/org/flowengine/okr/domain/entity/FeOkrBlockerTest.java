package org.flowengine.okr.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.enums.BlockerStatusEnum;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 阻塞项实体的领域规则测试。
 *
 * <p>这些规则原先散在 BlockerApplicationService 的 raise/escalate/resolve/close 里。
 * 本测试锁住搬迁后的行为与搬迁前逐字一致——包括异常文案、
 * 「escalated 一旦置位不回落」的历史语义、以及 markResolving 对未知状态码的拒绝口径。
 */
@Tag("dev")
class FeOkrBlockerTest {

    private FeOkrBlocker blocker() {
        return new FeOkrBlocker().setKeyResultId(1L).setTitle("依赖方接口未就绪")
                .setStatus(BlockerStatusEnum.OPEN.getCode());
    }

    private FeOkrKeyResult kr() {
        return new FeOkrKeyResult().setId(1L).setObjectiveId(10L).setCycleId(88L)
                .setOwnerId(1001L).setDeptId(5L);
    }

    // ---------- requireIdentity / validateSeverity ----------

    @Test
    void 必须挂KR且标题非空() {
        assertEquals("阻塞项必须关联关键结果",
                assertThrows(ServiceException.class,
                        () -> blocker().setKeyResultId(null).requireIdentity()).getMessage());
        assertEquals("阻塞项标题不能为空",
                assertThrows(ServiceException.class,
                        () -> blocker().setTitle("  ").requireIdentity()).getMessage());
        assertDoesNotThrow(() -> blocker().requireIdentity());
    }

    @Test
    void 严重程度白名单校验空值放行() {
        assertDoesNotThrow(() -> blocker().setSeverity(null).validateSeverity());
        for (String s : new String[]{"low", "medium", "high", "critical"}) {
            assertDoesNotThrow(() -> blocker().setSeverity(s).validateSeverity());
        }
        assertEquals("非法严重程度：urgent",
                assertThrows(ServiceException.class,
                        () -> blocker().setSeverity("urgent").validateSeverity()).getMessage());
    }

    // ---------- inheritFrom / initForRaise ----------

    @Test
    void 归属继承自KR且缺省只补空() {
        FeOkrBlocker b = blocker().setObjectiveId(999L).setCycleId(999L)
                .setOwnerId(null).setDeptId(null)
                .setStatus(null).setEscalated(null).setSeverity(null);
        b.inheritFrom(kr());
        b.initForRaise();
        assertEquals(10L, b.getObjectiveId(), "归属由 KR 决定，调用方传入的其它目标要被覆盖");
        assertEquals(88L, b.getCycleId());
        assertEquals(1001L, b.getOwnerId());
        assertEquals(5L, b.getDeptId());
        assertEquals(BlockerStatusEnum.OPEN.getCode(), b.getStatus());
        assertEquals("0", b.getEscalated(), "escalated 初始必为 '0'，null 会让历史查询三态化");
        assertEquals("medium", b.getSeverity());
        assertEquals("0", b.getDelFlag());
    }

    @Test
    void 显式传入的缺省字段不被覆盖() {
        FeOkrBlocker b = blocker().setOwnerId(2002L).setDeptId(7L)
                .setStatus(BlockerStatusEnum.RESOLVING.getCode()).setEscalated("1").setSeverity("high");
        b.inheritFrom(kr());
        b.initForRaise();
        assertEquals(2002L, b.getOwnerId());
        assertEquals(7L, b.getDeptId());
        assertEquals(BlockerStatusEnum.RESOLVING.getCode(), b.getStatus());
        assertEquals("1", b.getEscalated());
        assertEquals("high", b.getSeverity());
    }

    // ---------- applyEscalation / withdrawEscalation ----------

    @Test
    void 已解决或已关闭不能升级() {
        assertEquals("阻塞项已解决，不能升级",
                assertThrows(ServiceException.class,
                        () -> blocker().setStatus(BlockerStatusEnum.RESOLVED.getCode()).applyEscalation(2L)).getMessage());
        assertEquals("阻塞项已关闭，不能升级",
                assertThrows(ServiceException.class,
                        () -> blocker().setStatus(BlockerStatusEnum.CLOSED.getCode()).applyEscalation(2L)).getMessage());
    }

    @Test
    void 升级三字段一起写并返回旧对象() {
        FeOkrBlocker b = blocker().setEscalateTo(1L);
        Long before = b.applyEscalation(2L);
        assertEquals(1L, before);
        assertEquals("1", b.getEscalated());
        assertEquals(2L, b.getEscalateTo());
        assertNotNull(b.getEscalateTime());
    }

    @Test
    void 撤回升级只清对象与时间而历史标记不回落() {
        FeOkrBlocker b = blocker();
        b.applyEscalation(2L);
        Long before = b.withdrawEscalation();
        assertEquals(2L, before);
        assertNull(b.getEscalateTo());
        assertNull(b.getEscalateTime());
        assertEquals("1", b.getEscalated(), "「曾经升级过」是事实，撤回的是动作而非历史");
    }

    // ---------- resolveWith / markResolving / closeWith ----------

    @Test
    void 解决必须填说明且已关闭不能再解决() {
        assertEquals("解决阻塞项必须填写解决说明",
                assertThrows(ServiceException.class, () -> blocker().resolveWith("  ")).getMessage());
        assertEquals("阻塞项已关闭，不能再解决",
                assertThrows(ServiceException.class,
                        () -> blocker().setStatus(BlockerStatusEnum.CLOSED.getCode()).resolveWith("已处理")).getMessage());
    }

    @Test
    void 解决时状态与说明一起落并返回旧状态() {
        FeOkrBlocker b = blocker();
        String before = b.resolveWith("依赖方已交付接口");
        assertEquals(BlockerStatusEnum.OPEN.getCode(), before);
        assertEquals(BlockerStatusEnum.RESOLVED.getCode(), b.getStatus());
        assertEquals("依赖方已交付接口", b.getResolveDesc());
    }

    @Test
    void 只有open可以标记处理中() {
        FeOkrBlocker b = blocker();
        assertEquals(BlockerStatusEnum.OPEN.getCode(), b.markResolving());
        assertEquals(BlockerStatusEnum.RESOLVING.getCode(), b.getStatus());
        assertEquals("只有未解决的阻塞项可以标记为处理中",
                assertThrows(ServiceException.class, b::markResolving).getMessage());
    }

    @Test
    void 未知状态码不得被当作open放行() {
        // ofCode 对未知码兜底 OPEN；markResolving 必须用字符串相等拒绝脏状态，
        // 否则脏数据会被误判为「未解决」而放行——这是与 ofCode 口径刻意不同的地方
        FeOkrBlocker b = blocker().setStatus("unknown");
        assertThrows(ServiceException.class, b::markResolving);
    }

    @Test
    void 关闭必须填原因且原因落resolveDesc() {
        assertEquals("关闭阻塞项必须填写原因",
                assertThrows(ServiceException.class, () -> blocker().closeWith(null)).getMessage());
        FeOkrBlocker b = blocker().setStatus(BlockerStatusEnum.RESOLVING.getCode());
        String before = b.closeWith("本季度不再处理，转下季度");
        assertEquals(BlockerStatusEnum.RESOLVING.getCode(), before);
        assertEquals(BlockerStatusEnum.CLOSED.getCode(), b.getStatus());
        assertEquals("本季度不再处理，转下季度", b.getResolveDesc());
    }
}