package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerServiceTicketCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketLinkKnowledgeCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketRateCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketReopenCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketResolveCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketRespondCmd;
import org.flowengine.partner.application.service.impl.FePartnerServiceTicketServiceImpl;
import org.flowengine.partner.application.support.PartnerJsonText;
import org.flowengine.partner.application.support.ServiceCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerKnowledge;
import org.flowengine.partner.domain.entity.FePartnerServiceTicket;
import org.flowengine.partner.domain.entity.PartnerTicketSatisfaction;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerKnowledgeRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerServiceTicketRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 服务工单应用服务契约口径测试（契约 05 卷 §5.4 / 附录 A.100.11，真源 demo/service.ts）。
 * 20261116-chenweihua：钉住新建 issues 收集外壳与缺省值、八个动作的状态守卫序与成功文案逐字、
 * 重开清空解决/关闭时刻保留方案、低分回访原因必填与整数性严格校验、知识库引用去重、
 * 列表 SLA 派生字段（截止/超时旗标/剩余小时/sla 三态）、分页归一、乐观锁冲突文案。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerServiceTicketServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private static final ObjectMapper JSON = new ObjectMapper();

    private final FakeTicketRepository ticketRepo = new FakeTicketRepository();
    private final FakeKnowledgeRepository knowledgeRepo = new FakeKnowledgeRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerServiceTicketServiceImpl service =
            new FePartnerServiceTicketServiceImpl(ticketRepo, knowledgeRepo, partnerRepo);

    // ==================== ① 新建工单 ====================

    @Test
    void 新建工单_issues收集外壳与缺省值() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("工单信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("工单创建被拦截：请选择伙伴；请选择工单分类；请选择工单优先级；请填写工单标题；请填写问题描述",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerServiceTicketCmd())).getMessage(),
                    "issues 序＝伙伴→分类→优先级→标题→描述");

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            assertEquals("工单创建被拦截：请选择伙伴",
                    assertThrows(ServiceException.class,
                            () -> service.create(createCmd(999999L, "quality", "urgent", "标题", "描述"))).getMessage());
            assertEquals("工单创建被拦截：请选择工单分类",
                    assertThrows(ServiceException.class,
                            () -> service.create(createCmd(partnerId, "bad", "urgent", "标题", "描述"))).getMessage());
            assertEquals("工单创建被拦截：请选择工单优先级",
                    assertThrows(ServiceException.class,
                            () -> service.create(createCmd(partnerId, "quality", "bad", "标题", "描述"))).getMessage());
            assertEquals("工单创建被拦截：请填写工单标题",
                    assertThrows(ServiceException.class,
                            () -> service.create(createCmd(partnerId, "quality", "urgent", " ", "描述"))).getMessage());
            assertEquals("工单创建被拦截：请填写问题描述",
                    assertThrows(ServiceException.class,
                            () -> service.create(createCmd(partnerId, "quality", "urgent", "标题", " "))).getMessage());
            assertEquals("工单创建被拦截：请选择工单分类；请填写工单标题",
                    assertThrows(ServiceException.class,
                            () -> service.create(createCmd(partnerId, "bad", "urgent", " ", "描述"))).getMessage(),
                    "多条原因用；拼接");

            Long id = service.create(createCmd(partnerId, "quality", "urgent", " 伺服电机异响 ", " 批次问题描述 "));
            FePartnerServiceTicket e = ticketRepo.selectById(id);
            assertEquals("open", e.getStatus(), "create 强制 open");
            assertEquals("伺服电机异响", e.getTitle(), "title trim");
            assertEquals("批次问题描述", e.getDesc(), "desc trim");
            assertEquals(partnerId, e.getPartnerId());
            assertEquals("quality", e.getCategory());
            assertEquals("urgent", e.getPriority());
            assertTrue(e.getTicketNo().startsWith("TK-" + LocalDate.now().getYear() + "-"), "编号前缀+年份+雪花");
            assertNotNull(ServiceCalc.parseMinute(e.getCreatedAt()), "createdAt 分钟精度可解析");
            assertEquals("[]", e.getKbIds());
            assertNull(e.getSatisfaction());
            assertNull(e.getAssignee());
            assertNull(e.getRespondedAt());
            assertNull(e.getResolvedAt());
            assertNull(e.getClosedAt());
            assertNull(e.getResolution());
            assertNull(e.getReopenNote());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy());
        }
    }

    // ==================== ② 受理 ====================

    @Test
    void 受理_守卫序与成功文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.respond(null)).getMessage());
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.respond(new PartnerServiceTicketRespondCmd())).getMessage());
            assertEquals("工单不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.respond(respondCmd(999999L, "张处理"))).getMessage());

            Long processing = seedTicket("urgent", "processing", hoursAgo(1), null, null);
            assertEquals("只有待受理的工单可以受理",
                    assertThrows(ServiceException.class, () -> service.respond(respondCmd(processing, "张处理"))).getMessage());

            Long id = seedTicket("urgent", "open", hoursAgo(1), null, null);
            assertEquals("请填写处理人，责任到人才能追溯",
                    assertThrows(ServiceException.class, () -> service.respond(respondCmd(id, " "))).getMessage());

            String msg = service.respond(respondCmd(id, " 张处理 "));
            FePartnerServiceTicket e = ticketRepo.selectById(id);
            assertEquals("工单 " + e.getTicketNo() + " 已受理，处理人 张处理", msg);
            assertEquals("processing", e.getStatus());
            assertEquals("张处理", e.getAssignee(), "assignee trim");
            assertNotNull(ServiceCalc.parseMinute(e.getRespondedAt()), "respondedAt 分钟精度");
            assertEquals(2, e.getVersion());

            Long conflictId = seedTicket("urgent", "open", hoursAgo(1), null, null);
            ticketRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.respond(respondCmd(conflictId, "张处理"))).getMessage());
        }
    }

    // ==================== ③ 转待反馈与恢复 ====================

    @Test
    void 转待反馈与恢复_状态守卫与往返() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.feedback(null)).getMessage());
            assertEquals("工单不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.feedback(999999L)).getMessage());
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.resume(null)).getMessage());
            assertEquals("工单不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.resume(999999L)).getMessage());

            Long open = seedTicket("high", "open", hoursAgo(1), null, null);
            assertEquals("只有处理中的工单可以转待伙伴反馈",
                    assertThrows(ServiceException.class, () -> service.feedback(open)).getMessage());
            assertEquals("只有待伙伴反馈的工单可以恢复处理",
                    assertThrows(ServiceException.class, () -> service.resume(open)).getMessage());

            Long id = seedTicket("high", "processing", hoursAgo(3), hoursAgo(2), null);
            String feedbackMsg = service.feedback(id);
            FePartnerServiceTicket e = ticketRepo.selectById(id);
            assertEquals("工单 " + e.getTicketNo() + " 已转待伙伴反馈（解决计时不暂停）", feedbackMsg);
            assertEquals("pending", e.getStatus());

            String resumeMsg = service.resume(id);
            e = ticketRepo.selectById(id);
            assertEquals("工单 " + e.getTicketNo() + " 已恢复处理", resumeMsg);
            assertEquals("processing", e.getStatus());
            assertEquals(3, e.getVersion(), "两次动作版本 +2");

            Long conflictId = seedTicket("high", "processing", hoursAgo(3), hoursAgo(2), null);
            ticketRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.feedback(conflictId)).getMessage());
        }
    }

    // ==================== ④ 解决与关闭 ====================

    @Test
    void 解决与关闭_守卫序与成功文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.resolve(null)).getMessage());
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.resolve(new PartnerServiceTicketResolveCmd())).getMessage());
            assertEquals("工单不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.resolve(resolveCmd(999999L, "方案"))).getMessage());
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.close(null)).getMessage());
            assertEquals("工单不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.close(999999L)).getMessage());

            Long open = seedTicket("medium", "open", hoursAgo(1), null, null);
            assertEquals("只有处理中或待反馈的工单可以标记解决",
                    assertThrows(ServiceException.class, () -> service.resolve(resolveCmd(open, "方案"))).getMessage());
            assertEquals("只有已解决的工单可以关闭",
                    assertThrows(ServiceException.class, () -> service.close(open)).getMessage());

            Long id = seedTicket("medium", "processing", hoursAgo(5), hoursAgo(4), null);
            assertEquals("请填写解决方案，没有方案的解决无法回访",
                    assertThrows(ServiceException.class, () -> service.resolve(resolveCmd(id, " "))).getMessage());

            String resolveMsg = service.resolve(resolveCmd(id, " 更换轴承批次 "));
            FePartnerServiceTicket e = ticketRepo.selectById(id);
            assertEquals("工单 " + e.getTicketNo() + " 已解决，等待伙伴回访评价", resolveMsg);
            assertEquals("resolved", e.getStatus());
            assertEquals("更换轴承批次", e.getResolution(), "resolution trim");
            assertNotNull(ServiceCalc.parseMinute(e.getResolvedAt()));

            Long pending = seedTicket("medium", "pending", hoursAgo(5), hoursAgo(4), null);
            service.resolve(resolveCmd(pending, "待反馈期间给出方案"));
            assertEquals("resolved", ticketRepo.selectById(pending).getStatus(), "待反馈也可解决");

            String closeMsg = service.close(id);
            e = ticketRepo.selectById(id);
            assertEquals("工单 " + e.getTicketNo() + " 已关闭", closeMsg);
            assertEquals("closed", e.getStatus());
            assertNotNull(ServiceCalc.parseMinute(e.getClosedAt()));

            Long conflictId = seedTicket("medium", "processing", hoursAgo(5), hoursAgo(4), null);
            ticketRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.resolve(resolveCmd(conflictId, "方案"))).getMessage());
        }
    }

    // ==================== ⑤ 重开 ====================

    @Test
    void 重开_清空解决关闭时刻保留方案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.reopen(null)).getMessage());
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.reopen(new PartnerServiceTicketReopenCmd())).getMessage());
            assertEquals("工单不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.reopen(reopenCmd(999999L, "原因"))).getMessage());

            Long resolved = seedTicket("low", "resolved", hoursAgo(40), hoursAgo(39), hoursAgo(2));
            assertEquals("只有已关闭的工单可以重开",
                    assertThrows(ServiceException.class, () -> service.reopen(reopenCmd(resolved, "原因"))).getMessage());

            Long id = seedTicket("low", "closed", hoursAgo(40), hoursAgo(39), hoursAgo(2));
            FePartnerServiceTicket before = ticketRepo.selectById(id);
            before.setResolution("原解决方案");
            before.setClosedAt(hoursAgo(1));
            ticketRepo.update(before);

            assertEquals("请填写重开原因",
                    assertThrows(ServiceException.class, () -> service.reopen(reopenCmd(id, " "))).getMessage());

            String msg = service.reopen(reopenCmd(id, " 问题复发 "));
            FePartnerServiceTicket e = ticketRepo.selectById(id);
            assertEquals("工单 " + e.getTicketNo() + " 已重开，继续处理", msg);
            assertEquals("processing", e.getStatus());
            assertEquals("问题复发", e.getReopenNote(), "reopenNote trim");
            assertNull(e.getResolvedAt(), "重开清空解决时刻");
            assertNull(e.getClosedAt(), "重开清空关闭时刻");
            assertEquals("原解决方案", e.getResolution(), "保留原方案供追溯");
            assertNotNull(e.getRespondedAt(), "受理时刻保留");

            Long conflictId = seedTicket("low", "closed", hoursAgo(40), hoursAgo(39), hoursAgo(2));
            ticketRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.reopen(reopenCmd(conflictId, "原因"))).getMessage());
        }
    }

    // ==================== ⑥ 回访评价 ====================

    @Test
    void 回访评价_守卫序与低分原因必填() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.rate(null)).getMessage());
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.rate(new PartnerServiceTicketRateCmd())).getMessage());
            assertEquals("工单不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.rate(rateCmd(999999L, "5", "好"))).getMessage());

            Long processing = seedTicket("high", "processing", hoursAgo(10), hoursAgo(9), null);
            assertEquals("只有已解决或已关闭的工单可以回访评价",
                    assertThrows(ServiceException.class, () -> service.rate(rateCmd(processing, "5", "好"))).getMessage());

            Long id = seedTicket("high", "resolved", hoursAgo(10), hoursAgo(9), hoursAgo(1));
            assertEquals("满意度评分必须是 1–5 的整数",
                    assertThrows(ServiceException.class, () -> service.rate(rateCmd(id, null, "好"))).getMessage());
            assertEquals("满意度评分必须是 1–5 的整数",
                    assertThrows(ServiceException.class, () -> service.rate(rateCmd(id, "0", "好"))).getMessage());
            assertEquals("满意度评分必须是 1–5 的整数",
                    assertThrows(ServiceException.class, () -> service.rate(rateCmd(id, "6", "好"))).getMessage());
            assertEquals("满意度评分必须是 1–5 的整数",
                    assertThrows(ServiceException.class, () -> service.rate(rateCmd(id, "3.5", "好"))).getMessage(),
                    "BigDecimal 严格校验整数性，不静默截断");
            assertEquals("低分回访（≤3 分）必须填写原因，便于改进",
                    assertThrows(ServiceException.class, () -> service.rate(rateCmd(id, "3", " "))).getMessage());

            String lowMsg = service.rate(rateCmd(id, "3", " 响应太慢 "));
            FePartnerServiceTicket e = ticketRepo.selectById(id);
            assertEquals("工单 " + e.getTicketNo() + " 回访完成：3 分", lowMsg);
            PartnerTicketSatisfaction satisfaction = JSON.readValue(e.getSatisfaction(), PartnerTicketSatisfaction.class);
            assertEquals(3, satisfaction.getScore());
            assertEquals("响应太慢", satisfaction.getComment(), "comment trim");
            assertNotNull(ServiceCalc.parseMinute(satisfaction.getAt()), "at 分钟精度");

            assertEquals("该工单已完成回访，不能重复评价",
                    assertThrows(ServiceException.class, () -> service.rate(rateCmd(id, "5", "改好评"))).getMessage());

            Long closed = seedTicket("high", "closed", hoursAgo(10), hoursAgo(9), hoursAgo(2));
            String okMsg = service.rate(rateCmd(closed, "4", null));
            assertEquals("工单 " + ticketRepo.selectById(closed).getTicketNo() + " 回访完成：4 分", okMsg);
            PartnerTicketSatisfaction ok = JSON.readValue(ticketRepo.selectById(closed).getSatisfaction(), PartnerTicketSatisfaction.class);
            assertEquals(4, ok.getScore());
            assertEquals("", ok.getComment(), "非低分意见缺省空串");

            Long conflictId = seedTicket("high", "resolved", hoursAgo(10), hoursAgo(9), hoursAgo(1));
            ticketRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.rate(rateCmd(conflictId, "5", "好"))).getMessage());
        }
    }

    // ==================== ⑦ 关联知识库 ====================

    @Test
    void 关联知识库_存在守卫与去重() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.linkKnowledge(null)).getMessage());
            assertEquals("工单 id 不能为空",
                    assertThrows(ServiceException.class,
                            () -> service.linkKnowledge(new PartnerServiceTicketLinkKnowledgeCmd())).getMessage());

            Long kbId = knowledgeRepo.seed("KB-001", "旋转部件异响排查", "quality");
            assertEquals("工单或知识条目不存在",
                    assertThrows(ServiceException.class, () -> service.linkKnowledge(linkCmd(999999L, kbId))).getMessage());
            Long id = seedTicket("urgent", "processing", hoursAgo(3), hoursAgo(2), null);
            assertEquals("工单或知识条目不存在",
                    assertThrows(ServiceException.class, () -> service.linkKnowledge(linkCmd(id, 999999L))).getMessage());
            assertEquals("工单或知识条目不存在",
                    assertThrows(ServiceException.class, () -> service.linkKnowledge(linkCmd(id, null))).getMessage());

            String msg = service.linkKnowledge(linkCmd(id, kbId));
            assertEquals("已引用知识库 KB-001", msg);
            FePartnerServiceTicket e = ticketRepo.selectById(id);
            assertEquals(List.of(String.valueOf(kbId)), readKbIds(e.getKbIds()));

            assertEquals("已引用 KB-001，请勿重复引用",
                    assertThrows(ServiceException.class, () -> service.linkKnowledge(linkCmd(id, kbId))).getMessage());

            Long kb2 = knowledgeRepo.seed("KB-002", "物流单号补录", "delivery");
            service.linkKnowledge(linkCmd(id, kb2));
            assertEquals(List.of(String.valueOf(kbId), String.valueOf(kb2)), readKbIds(ticketRepo.selectById(id).getKbIds()),
                    "去重追加保序");

            Long conflictId = seedTicket("urgent", "processing", hoursAgo(3), hoursAgo(2), null);
            ticketRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.linkKnowledge(linkCmd(conflictId, kbId))).getMessage());
        }
    }

    // ==================== ⑧ 列表 SLA 派生 ====================

    @Test
    void 列表派生_SLA截止超时旗标与三态() {
        Long overdueId = seedTicket("urgent", "open", hoursAgo(5), null, null);
        Long normalId = seedTicket("low", "open", hoursAgo(1), null, null);
        Long lateResolvedId = seedTicket("urgent", "resolved", hoursAgo(30), hoursAgo(29), hoursAgo(5));
        Long pendingOverdueId = seedTicket("medium", "pending", hoursAgo(200), hoursAgo(190), null);

        PageResult<FePartnerServiceTicket> page = service.page(1, 10);
        assertEquals(4, page.getTotal());

        FePartnerServiceTicket overdue = find(page, overdueId);
        assertEquals(ServiceCalc.formatMinute(ServiceCalc.parseMinute(overdue.getCreatedAt()).plusHours(2)),
                overdue.getResponseDue(), "响应截止=创建+2h");
        assertEquals(ServiceCalc.formatMinute(ServiceCalc.parseMinute(overdue.getCreatedAt()).plusHours(24)),
                overdue.getResolveDue(), "解决截止=创建+24h");
        assertTrue(overdue.getIsResponseOverdue(), "紧急 5h 未受理超响应时限");
        assertFalse(overdue.getIsResolveOverdue());
        assertFalse(overdue.getWasResolveOverdue());
        assertEquals(-3L, overdue.getResponseRemainHours());
        assertEquals(19L, overdue.getResolveRemainHours());
        assertEquals("overdue", overdue.getSla());

        FePartnerServiceTicket normal = find(page, normalId);
        assertFalse(normal.getIsResponseOverdue());
        assertFalse(normal.getIsResolveOverdue());
        assertEquals(47L, normal.getResponseRemainHours(), "低优先级响应 48h 剩 47h");
        assertEquals(335L, normal.getResolveRemainHours(), "低优先级解决 336h 剩 335h");
        assertEquals("normal", normal.getSla());

        FePartnerServiceTicket late = find(page, lateResolvedId);
        assertTrue(late.getWasResolveOverdue(), "解决时刻晚于截止留痕");
        assertFalse(late.getIsResolveOverdue(), "终态停止计时");
        assertEquals(-1L, late.getResolveRemainHours(), "解决时点剩余留痕");
        assertEquals(1L, late.getResponseRemainHours(), "受理时点剩余留痕");
        assertEquals("normal", late.getSla(), "终态归 normal");

        FePartnerServiceTicket pending = find(page, pendingOverdueId);
        assertFalse(pending.getIsResponseOverdue(), "已受理不追溯");
        assertTrue(pending.getIsResolveOverdue(), "待反馈不豁免解决计时");
        assertEquals("overdue", pending.getSla());
    }

    // ==================== ⑨ 分页 ====================

    @Test
    void 分页_上限与缺省归一() {
        for (int i = 0; i < 3; i++) {
            seedTicket("low", "open", hoursAgo(1), null, null);
        }
        service.page(0, 0);
        assertEquals(1, ticketRepo.lastPageNum, "pageNum≤0 归一 1");
        assertEquals(10, ticketRepo.lastPageSize, "pageSize≤0 缺省 10");
        service.page(2, 9999);
        assertEquals(2, ticketRepo.lastPageNum);
        assertEquals(500, ticketRepo.lastPageSize, "pageSize 上限 500");
        PageResult<FePartnerServiceTicket> page = service.page(1, 2);
        assertEquals(3, page.getTotal());
        assertEquals(2, page.getRows().size());
    }

    // ==================== 测试辅助 ====================

    private static MockedStatic<LoginHelper> loginAs() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }

    private static PartnerServiceTicketCmd createCmd(Long partnerId, String category, String priority,
                                                     String title, String desc) {
        PartnerServiceTicketCmd cmd = new PartnerServiceTicketCmd();
        cmd.setPartnerId(partnerId);
        cmd.setCategory(category);
        cmd.setPriority(priority);
        cmd.setTitle(title);
        cmd.setDesc(desc);
        return cmd;
    }

    private static PartnerServiceTicketRespondCmd respondCmd(Long id, String assignee) {
        PartnerServiceTicketRespondCmd cmd = new PartnerServiceTicketRespondCmd();
        cmd.setId(id);
        cmd.setAssignee(assignee);
        return cmd;
    }

    private static PartnerServiceTicketResolveCmd resolveCmd(Long id, String resolution) {
        PartnerServiceTicketResolveCmd cmd = new PartnerServiceTicketResolveCmd();
        cmd.setId(id);
        cmd.setResolution(resolution);
        return cmd;
    }

    private static PartnerServiceTicketReopenCmd reopenCmd(Long id, String reason) {
        PartnerServiceTicketReopenCmd cmd = new PartnerServiceTicketReopenCmd();
        cmd.setId(id);
        cmd.setReason(reason);
        return cmd;
    }

    private static PartnerServiceTicketRateCmd rateCmd(Long id, String score, String comment) {
        PartnerServiceTicketRateCmd cmd = new PartnerServiceTicketRateCmd();
        cmd.setId(id);
        cmd.setScore(score == null ? null : new BigDecimal(score));
        cmd.setComment(comment);
        return cmd;
    }

    private static PartnerServiceTicketLinkKnowledgeCmd linkCmd(Long id, Long kbId) {
        PartnerServiceTicketLinkKnowledgeCmd cmd = new PartnerServiceTicketLinkKnowledgeCmd();
        cmd.setId(id);
        cmd.setKbId(kbId);
        return cmd;
    }

    /** 相对当前时刻播种（分钟精度），保证 SLA 派生断言确定 */
    private static String hoursAgo(long hours) {
        return ServiceCalc.formatMinute(LocalDateTime.now().minusHours(hours));
    }

    private Long seedTicket(String priority, String status, String createdAt, String respondedAt, String resolvedAt) {
        FePartnerServiceTicket e = new FePartnerServiceTicket();
        e.setTicketNo("TK-2026-9" + (ticketRepo.rows.size() + 1));
        e.setPartnerId(1L);
        e.setCategory("quality");
        e.setPriority(priority);
        e.setTitle("测试工单");
        e.setDesc("测试描述");
        e.setStatus(status);
        e.setCreatedAt(createdAt);
        e.setRespondedAt(respondedAt);
        e.setResolvedAt(resolvedAt);
        e.setKbIds("[]");
        e.setVersion(1);
        e.setDelFlag("0");
        return ticketRepo.insert(e);
    }

    private static FePartnerServiceTicket find(PageResult<FePartnerServiceTicket> page, Long id) {
        return page.getRows().stream()
                .filter(t -> Objects.equals(t.getId(), id))
                .findFirst()
                .orElseThrow(() -> new AssertionError("列表缺工单 " + id));
    }

    private static List<String> readKbIds(String json) {
        return PartnerJsonText.readStringList(json);
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeTicketRepository implements FePartnerServiceTicketRepository {
        private final Map<Long, FePartnerServiceTicket> rows = new LinkedHashMap<>();
        private long idSeq = 3100L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;

        @Override
        public PageResult<FePartnerServiceTicket> selectPage(int pageNum, int pageSize) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            return slice(alive(), pageNum, pageSize);
        }

        @Override
        public FePartnerServiceTicket selectById(Long id) {
            FePartnerServiceTicket o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerServiceTicket entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerServiceTicket entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerServiceTicket stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerServiceTicket next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerServiceTicket o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        @Override
        public List<FePartnerServiceTicket> selectAlive() {
            return alive();
        }

        private List<FePartnerServiceTicket> alive() {
            List<FePartnerServiceTicket> out = new ArrayList<>();
            for (FePartnerServiceTicket o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    out.add(copy(o));
                }
            }
            return out;
        }

        private static FePartnerServiceTicket copy(FePartnerServiceTicket s) {
            FePartnerServiceTicket d = new FePartnerServiceTicket();
            d.setId(s.getId());
            d.setTicketNo(s.getTicketNo());
            d.setPartnerId(s.getPartnerId());
            d.setCategory(s.getCategory());
            d.setPriority(s.getPriority());
            d.setTitle(s.getTitle());
            d.setDesc(s.getDesc());
            d.setStatus(s.getStatus());
            d.setCreatedAt(s.getCreatedAt());
            d.setAssignee(s.getAssignee());
            d.setRespondedAt(s.getRespondedAt());
            d.setResolvedAt(s.getResolvedAt());
            d.setClosedAt(s.getClosedAt());
            d.setResolution(s.getResolution());
            d.setReopenNote(s.getReopenNote());
            d.setKbIds(s.getKbIds());
            d.setSatisfaction(s.getSatisfaction());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }

    /** 知识库仓储 fake：link-knowledge 仅用 selectById 校验条目存在 */
    private static final class FakeKnowledgeRepository implements FePartnerKnowledgeRepository {
        private final Map<Long, FePartnerKnowledge> rows = new LinkedHashMap<>();
        private long idSeq = 6100L;

        Long seed(String code, String title, String category) {
            FePartnerKnowledge kb = new FePartnerKnowledge();
            kb.setId(++idSeq);
            kb.setCode(code);
            kb.setTitle(title);
            kb.setCategory(category);
            kb.setSummary("摘要");
            kb.setUpdatedAt("2026-11-01");
            kb.setVersion(1);
            kb.setDelFlag("0");
            rows.put(kb.getId(), kb);
            return kb.getId();
        }

        @Override
        public PageResult<FePartnerKnowledge> selectPage(int pageNum, int pageSize) {
            throw new UnsupportedOperationException("工单测试不使用知识库分页");
        }

        @Override
        public FePartnerKnowledge selectById(Long id) {
            FePartnerKnowledge stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            FePartnerKnowledge d = new FePartnerKnowledge();
            d.setId(stored.getId());
            d.setCode(stored.getCode());
            d.setTitle(stored.getTitle());
            d.setCategory(stored.getCategory());
            d.setSummary(stored.getSummary());
            d.setUpdatedAt(stored.getUpdatedAt());
            d.setVersion(stored.getVersion());
            d.setDelFlag(stored.getDelFlag());
            return d;
        }

        @Override
        public Long insert(FePartnerKnowledge entity) {
            throw new UnsupportedOperationException("工单测试用 seed 播种知识库");
        }

        @Override
        public int update(FePartnerKnowledge entity) {
            throw new UnsupportedOperationException("工单测试不改知识库");
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("工单测试不删知识库");
        }
    }

    /** 主档仓储 fake：工单 create 仅用 selectById 校验伙伴存在 */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5100L;

        Long seed(Long ownerId, Long deptId, String status, String roles) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setName("伙伴" + id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
            p.setStatus(status);
            p.setRoles(roles);
            p.setVersion(1);
            p.setDelFlag("0");
            rows.put(id, p);
            return id;
        }

        @Override
        public FePartner selectById(Long id) {
            FePartner stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            FePartner d = new FePartner();
            d.setId(stored.getId());
            d.setName(stored.getName());
            d.setOwnerId(stored.getOwnerId());
            d.setDeptId(stored.getDeptId());
            d.setStatus(stored.getStatus());
            d.setRoles(stored.getRoles());
            d.setVersion(stored.getVersion());
            d.setDelFlag(stored.getDelFlag());
            return d;
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("工单测试不做归属收敛");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("工单测试不改主档");
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("工单测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("工单测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("工单测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("工单测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("工单测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("工单测试不按归属查伙伴");
        }
    }
}