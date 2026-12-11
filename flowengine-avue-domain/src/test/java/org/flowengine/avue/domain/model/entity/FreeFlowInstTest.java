package org.flowengine.avue.domain.model.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 自由流实例实体单元测试（avue-domain 首批）。
 * 锁定发起校验顺序与文案、创建缺省、指针/撤回守卫、接班人解析口径。
 */
@Tag("dev")
@Tag("local")
class FreeFlowInstTest {

    // ==================== normalizeUsers ====================

    @Test
    void 用户归一化_null与空列表落空() {
        assertEquals(List.of(), FreeFlowInst.normalizeUsers(null));
        assertEquals(List.of(), FreeFlowInst.normalizeUsers(List.of()));
    }

    @Test
    void 用户归一化_trim去空白去重保序() {
        assertEquals(List.of("u2", "u1"),
                FreeFlowInst.normalizeUsers(Arrays.asList(" u2 ", "u1", "u2", null, "  ", "u1")));
    }

    @Test
    void 用户归一化_全空白落空() {
        assertEquals(List.of(), FreeFlowInst.normalizeUsers(Arrays.asList(null, " ", "")));
    }

    // ==================== initForCreate：校验顺序与缺省 ====================

    @Test
    void 发起校验_登录用户缺失先于配置ID() {
        assertEquals("无法获取当前登录用户", assertThrows(ServiceException.class,
                () -> FreeFlowInst.initForCreate(null, "bt", "9", "t", null, List.of("u1"))).getMessage());
        assertEquals("无法获取当前登录用户", assertThrows(ServiceException.class,
                () -> FreeFlowInst.initForCreate(7L, "bt", "9", "t", "  ", List.of("u1"))).getMessage());
    }

    @Test
    void 发起校验_配置ID先于业务定位() {
        assertEquals("配置ID不能为空", assertThrows(ServiceException.class,
                () -> FreeFlowInst.initForCreate(null, " ", "9", "t", "U1", List.of("u1"))).getMessage());
    }

    @Test
    void 发起校验_业务表或业务ID缺失同文案() {
        assertEquals("业务数据定位信息缺失", assertThrows(ServiceException.class,
                () -> FreeFlowInst.initForCreate(7L, " ", "9", "t", "U1", List.of("u1"))).getMessage());
        assertEquals("业务数据定位信息缺失", assertThrows(ServiceException.class,
                () -> FreeFlowInst.initForCreate(7L, "bt", null, "t", "U1", List.of("u1"))).getMessage());
    }

    @Test
    void 发起校验_业务定位先于收件人() {
        assertEquals("业务数据定位信息缺失", assertThrows(ServiceException.class,
                () -> FreeFlowInst.initForCreate(7L, null, "9", "t", "U1", null)).getMessage());
    }

    @Test
    void 发起校验_收件人null或空拒绝() {
        assertEquals("收件人至少选择 1 人", assertThrows(ServiceException.class,
                () -> FreeFlowInst.initForCreate(7L, "bt", "9", "t", "U1", null)).getMessage());
        assertEquals("收件人至少选择 1 人", assertThrows(ServiceException.class,
                () -> FreeFlowInst.initForCreate(7L, "bt", "9", "t", "U1", List.of())).getMessage());
    }

    @Test
    void 创建缺省_status为open且seq水位线等于收件人数() {
        FreeFlowInst inst = FreeFlowInst.initForCreate(7L, "bt", "9", "标题", "U1", List.of("u1", "u2"));
        assertEquals(7L, inst.getConfigId());
        assertEquals("bt", inst.getBizTable());
        assertEquals("9", inst.getBizId());
        assertEquals("标题", inst.getTitle());
        assertEquals("U1", inst.getStarter());
        assertEquals("open", inst.getStatus());
        assertEquals(2, inst.getSeq());
        // starterName 由应用层从登录上下文回填，实体不碰登录态
        assertNull(inst.getStarterName());
        assertNull(inst.getCurrentTaskId());
    }

    // ==================== 状态谓词 ====================

    @Test
    void 状态判定_仅open为真() {
        assertTrue(new FreeFlowInst().setStatus("open").isOpen());
        assertFalse(new FreeFlowInst().setStatus("done").isOpen());
        assertFalse(new FreeFlowInst().setStatus("cancel").isOpen());
        assertFalse(new FreeFlowInst().setStatus("recalled").isOpen());
        assertFalse(new FreeFlowInst().isOpen());
    }

    @Test
    void 发起人判定_等值比较与null入参NPE语义() {
        FreeFlowInst inst = new FreeFlowInst().setStarter("U1");
        assertTrue(inst.isStarter("U1"));
        assertFalse(inst.isStarter("U2"));
        // 原式 me.equals(starter)：me 为 null 抛 NPE，逐字保留
        assertThrows(NullPointerException.class, () -> inst.isStarter(null));
    }

    // ==================== requireCurrentTask ====================

    @Test
    void 指针守卫_指向该棒通过() {
        FreeFlowInst inst = new FreeFlowInst().setCurrentTaskId(10L);
        assertDoesNotThrow(() -> inst.requireCurrentTask(10L));
    }

    @Test
    void 指针守卫_未指向该棒拒绝文案() {
        FreeFlowInst inst = new FreeFlowInst().setCurrentTaskId(99L);
        assertEquals("尚未轮到您处理", assertThrows(ServiceException.class,
                () -> inst.requireCurrentTask(10L)).getMessage());
        assertEquals("尚未轮到您处理", assertThrows(ServiceException.class,
                () -> new FreeFlowInst().requireCurrentTask(10L)).getMessage());
    }

    // ==================== requireRecallable ====================

    @Test
    void 撤回守卫_非发起人先于状态拒绝() {
        FreeFlowInst inst = new FreeFlowInst().setStarter("U1").setStatus("done").setCurrentTaskId(10L);
        assertEquals("只有发起人可以撤回该流程", assertThrows(ServiceException.class,
                () -> inst.requireRecallable("U2")).getMessage());
    }

    @Test
    void 撤回守卫_非open拒绝文案() {
        FreeFlowInst inst = new FreeFlowInst().setStarter("U1").setStatus("done").setCurrentTaskId(10L);
        assertEquals("流程已结束，无法撤回", assertThrows(ServiceException.class,
                () -> inst.requireRecallable("U1")).getMessage());
    }

    @Test
    void 撤回守卫_open但指针为空防御性拒绝() {
        FreeFlowInst inst = new FreeFlowInst().setStarter("U1").setStatus("open");
        assertEquals("流程已结束，无法撤回", assertThrows(ServiceException.class,
                () -> inst.requireRecallable("U1")).getMessage());
    }

    @Test
    void 撤回守卫_发起人open且有指针通过() {
        FreeFlowInst inst = new FreeFlowInst().setStarter("U1").setStatus("open").setCurrentTaskId(10L);
        assertDoesNotThrow(() -> inst.requireRecallable("U1"));
    }

    // ==================== resolveSuccessors ====================

    @Test
    void 接班人_退回恒为发起人且忽略入参() {
        FreeFlowInst inst = new FreeFlowInst().setStarter("U9");
        assertEquals(List.of("U9"), inst.resolveSuccessors("returned", List.of("zz")));
        assertEquals(List.of("U9"), inst.resolveSuccessors("returned", null));
    }

    @Test
    void 接班人_转交走归一化() {
        FreeFlowInst inst = new FreeFlowInst().setStarter("U9");
        assertEquals(List.of("u2", "u3"),
                inst.resolveSuccessors("transferred", Arrays.asList(" u2 ", "u2", "u3")));
    }

    @Test
    void 接班人_转交空名单拒绝文案() {
        FreeFlowInst inst = new FreeFlowInst().setStarter("U9");
        assertEquals("转交必须指定接棒人", assertThrows(ServiceException.class,
                () -> inst.resolveSuccessors("transferred", List.of(" "))).getMessage());
        assertEquals("转交必须指定接棒人", assertThrows(ServiceException.class,
                () -> inst.resolveSuccessors("transferred", null)).getMessage());
    }
}