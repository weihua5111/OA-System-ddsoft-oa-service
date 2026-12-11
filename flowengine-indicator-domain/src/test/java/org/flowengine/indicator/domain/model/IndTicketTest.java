package org.flowengine.indicator.domain.model;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 工单实体的领域规则测试。
 *
 * <p>新建装配/状态机守卫/状态迁移原先散在 OpsWriteService 的
 * createTicket/checkTicketState/ticketAction 里，搬进实体后任何入口共用同一状态机。
 * 异常抛出顺序与文案逐字锁住——前端可能按文案提示，改字等于改对外表现。
 */
@Tag("dev")
class IndTicketTest {

    private IndTicketDraft draft() {
        IndTicketDraft draft = new IndTicketDraft();
        draft.setType("数据异常");
        draft.setIndicatorId("IND-001");
        draft.setIndicatorName("售电量");
        draft.setUnitId("U-1");
        draft.setUnitName("某单位");
        draft.setTitle("六月数据缺口");
        draft.setInitiator("张明");
        draft.setLevel("warn");
        return draft;
    }

    private IndTicket created() {
        IndTicket ticket = new IndTicket();
        ticket.initForCreate(draft(), "WO20261001", "2026-12-12 10:00");
        return ticket;
    }

    /** 造一张已审批、处理中的工单 */
    private IndTicket processing() {
        IndTicket ticket = created();
        ticket.checkAction("approve");
        ticket.transition("approve", null, "2026-12-12 11:00");
        return ticket;
    }

    /** 造一张已反馈、待确认的工单 */
    private IndTicket awaitConfirm() {
        IndTicket ticket = processing();
        ticket.checkAction("feedback");
        ticket.transition("feedback", "已补齐。", "2026-12-12 12:00");
        return ticket;
    }

    // ---------- initForCreate ----------

    @Test
    void 新建落待处理且反馈空串不待确认() {
        IndTicket ticket = created();
        assertEquals("WO20261001", ticket.getId());
        assertEquals("数据异常", ticket.getType());
        assertEquals("IND-001", ticket.getIndicatorId());
        assertEquals("售电量", ticket.getIndicatorName());
        assertEquals("U-1", ticket.getUnitId());
        assertEquals("某单位", ticket.getUnitName());
        assertEquals("六月数据缺口", ticket.getTitle());
        assertEquals("张明", ticket.getInitiator());
        assertEquals("warn", ticket.getLevel());
        assertEquals("2026-12-12 10:00", ticket.getCreatedAt());
        assertEquals("待处理", ticket.getStatus());
        assertEquals("", ticket.getFeedback());
        assertFalse(ticket.getAwaitConfirm());
    }

    @Test
    void 新建铺四步流转仅首步完成() {
        IndTicket ticket = created();
        assertEquals(4, ticket.getFlow().size());
        assertEquals("运监发起", ticket.getFlow().get(0).getStep());
        assertEquals("张明", ticket.getFlow().get(0).getActor());
        assertEquals("2026-12-12 10:00", ticket.getFlow().get(0).getTime());
        assertTrue(ticket.getFlow().get(0).getDone());
        assertEquals("运监主管审批", ticket.getFlow().get(1).getStep());
        assertEquals("王强", ticket.getFlow().get(1).getActor());
        assertEquals("责任人处理反馈", ticket.getFlow().get(2).getStep());
        assertEquals("陈莉", ticket.getFlow().get(2).getActor());
        assertEquals("运监确认", ticket.getFlow().get(3).getStep());
        assertEquals("张明", ticket.getFlow().get(3).getActor());
        for (int i = 1; i < 4; i++) {
            assertFalse(ticket.getFlow().get(i).getDone());
            assertEquals("", ticket.getFlow().get(i).getTime());
        }
    }

    // ---------- checkAction ----------

    @Test
    void 未知动作拒绝且文案与400一致() {
        IndTicket ticket = created();
        ServiceException ex = assertThrows(ServiceException.class, () -> ticket.checkAction("delay"));
        assertEquals("未知工单操作：delay", ex.getMessage());
        assertEquals(400, ex.getCode());
        ServiceException nullEx = assertThrows(ServiceException.class, () -> ticket.checkAction(null));
        assertEquals("未知工单操作：", nullEx.getMessage());
        assertEquals(400, nullEx.getCode());
    }

    @Test
    void 审批与驳回仅待处理可执行() {
        IndTicket ticket = created();
        assertDoesNotThrow(() -> ticket.checkAction("approve"));
        assertDoesNotThrow(() -> ticket.checkAction("reject"));
        ticket.setStatus("处理中");
        for (String action : new String[]{"approve", "reject"}) {
            ServiceException ex = assertThrows(ServiceException.class, () -> ticket.checkAction(action));
            assertEquals("工单当前状态「处理中」不允许执行「" + action + "」操作", ex.getMessage());
            assertEquals(409, ex.getCode());
        }
    }

    @Test
    void 反馈须处理中且审批步已完成() {
        IndTicket ticket = created();
        ServiceException notProcessing = assertThrows(ServiceException.class, () -> ticket.checkAction("feedback"));
        assertEquals("工单当前状态「待处理」不允许执行「feedback」操作", notProcessing.getMessage());
        assertEquals(409, notProcessing.getCode());
        // 处理中但审批步未完成：仍 409
        ticket.setStatus("处理中");
        ServiceException notApproved = assertThrows(ServiceException.class, () -> ticket.checkAction("feedback"));
        assertEquals("工单当前状态「处理中」不允许执行「feedback」操作", notApproved.getMessage());
        assertEquals(409, notApproved.getCode());
        assertDoesNotThrow(() -> processing().checkAction("feedback"));
    }

    @Test
    void 确认与退回须待确认标记() {
        IndTicket ticket = created();
        for (String action : new String[]{"confirm", "return"}) {
            ServiceException ex = assertThrows(ServiceException.class, () -> ticket.checkAction(action));
            assertEquals("工单当前状态「待处理」不允许执行「" + action + "」操作", ex.getMessage());
            assertEquals(409, ex.getCode());
        }
        IndTicket awaiting = awaitConfirm();
        assertDoesNotThrow(() -> awaiting.checkAction("confirm"));
        assertDoesNotThrow(() -> awaiting.checkAction("return"));
    }

    @Test
    void 状态合法但流转数据不完整报500() {
        IndTicket ticket = created();
        ticket.setFlow(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> ticket.checkAction("approve"));
        assertEquals("工单流转数据不完整", ex.getMessage());
        assertEquals(500, ex.getCode());
        IndTicket shortFlow = created();
        shortFlow.getFlow().remove(3);
        ServiceException shortEx = assertThrows(ServiceException.class, () -> shortFlow.checkAction("approve"));
        assertEquals("工单流转数据不完整", shortEx.getMessage());
        assertEquals(500, shortEx.getCode());
    }

    @Test
    void 状态守卫先于流转完整性检查() {
        // 与原 ticketAction 顺序一致：状态非法先 409，不因 flow 缺失改报 500
        IndTicket ticket = created();
        ticket.setStatus("处理完成");
        ticket.setFlow(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> ticket.checkAction("approve"));
        assertEquals("工单当前状态「处理完成」不允许执行「approve」操作", ex.getMessage());
        assertEquals(409, ex.getCode());
    }

    // ---------- transition ----------

    @Test
    void 审批通过写审批步时间并转处理中() {
        IndTicket ticket = created();
        ticket.transition("approve", null, "2026-12-12 11:00");
        assertTrue(ticket.getFlow().get(1).getDone());
        assertEquals("2026-12-12 11:00", ticket.getFlow().get(1).getTime());
        assertEquals("处理中", ticket.getStatus());
    }

    @Test
    void 驳回回退审批步且不写时间() {
        IndTicket ticket = created();
        ticket.getFlow().get(1).setDone(true);
        ticket.transition("reject", "材料不全", "2026-12-12 11:00");
        assertTrue(ticket.getFlow().get(0).getDone());
        assertFalse(ticket.getFlow().get(1).getDone());
        assertEquals("", ticket.getFlow().get(1).getTime());
        assertEquals("待处理", ticket.getStatus());
    }

    @Test
    void 反馈写反馈步并进入待确认() {
        IndTicket ticket = processing();
        ticket.transition("feedback", "已补齐。", "2026-12-12 12:00");
        assertTrue(ticket.getFlow().get(2).getDone());
        assertEquals("2026-12-12 12:00", ticket.getFlow().get(2).getTime());
        assertEquals("已补齐。", ticket.getFeedback());
        assertEquals("处理中", ticket.getStatus());
        assertTrue(ticket.getAwaitConfirm());
    }

    @Test
    void 反馈备注空或空白落缺省已处理() {
        for (String remark : new String[]{null, "", "   "}) {
            IndTicket ticket = processing();
            ticket.transition("feedback", remark, "2026-12-12 12:00");
            assertEquals("已处理。", ticket.getFeedback());
        }
    }

    @Test
    void 确认完成关待确认标记() {
        IndTicket ticket = awaitConfirm();
        ticket.transition("confirm", null, "2026-12-12 13:00");
        assertTrue(ticket.getFlow().get(3).getDone());
        assertEquals("2026-12-12 13:00", ticket.getFlow().get(3).getTime());
        assertEquals("处理完成", ticket.getStatus());
        assertFalse(ticket.getAwaitConfirm());
    }

    @Test
    void 退回重开反馈步回到处理中() {
        IndTicket ticket = awaitConfirm();
        ticket.transition("return", "数据仍不对", "2026-12-12 13:00");
        assertFalse(ticket.getFlow().get(2).getDone());
        assertFalse(ticket.getAwaitConfirm());
        assertEquals("处理中", ticket.getStatus());
    }

    @Test
    void 全链路审批反馈退回再反馈确认() {
        IndTicket ticket = created();
        ticket.checkAction("approve");
        ticket.transition("approve", null, "t1");
        ticket.checkAction("feedback");
        ticket.transition("feedback", "第一次处理", "t2");
        ticket.checkAction("return");
        ticket.transition("return", "退回", "t3");
        ticket.checkAction("feedback");
        ticket.transition("feedback", "第二次处理", "t4");
        ticket.checkAction("confirm");
        ticket.transition("confirm", null, "t5");
        assertEquals("处理完成", ticket.getStatus());
        assertEquals("第二次处理", ticket.getFeedback());
        assertFalse(ticket.getAwaitConfirm());
    }
}