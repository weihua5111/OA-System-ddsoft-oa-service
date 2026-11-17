package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerCertRenewCmd;
import org.flowengine.partner.application.cmd.PartnerLeadConvertCmd;
import org.flowengine.partner.application.cmd.PartnerOppCloseCmd;
import org.flowengine.partner.application.cmd.PartnerOppReviewCmd;
import org.flowengine.partner.application.cmd.PartnerOpportunityCmd;
import org.flowengine.partner.application.cmd.PartnerSolutionCmd;
import org.flowengine.partner.application.cmd.PartnerSolutionReviewCmd;
import org.flowengine.partner.application.service.impl.FePartnerOpportunityServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerEcoCert;
import org.flowengine.partner.domain.entity.FePartnerJointSolution;
import org.flowengine.partner.domain.entity.FePartnerLead;
import org.flowengine.partner.domain.entity.FePartnerMilestone;
import org.flowengine.partner.domain.entity.FePartnerOpportunity;
import org.flowengine.partner.domain.entity.FePartnerWinReview;
import org.flowengine.partner.domain.query.FePartnerLeadQuery;
import org.flowengine.partner.domain.query.FePartnerOpportunityQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerEcoCertRepository;
import org.flowengine.partner.domain.repository.FePartnerJointSolutionRepository;
import org.flowengine.partner.domain.repository.FePartnerLeadRepository;
import org.flowengine.partner.domain.repository.FePartnerMilestoneRepository;
import org.flowengine.partner.domain.repository.FePartnerOpportunityRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerWinReviewRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 专项商机族应用服务契约口径测试（契约 05 卷 §5.2 / 附录 A.100.9，真源 demo/opportunity.ts）。
 * 20261116-chenweihua：钉住报备守卫序与缺省值、阶段推进状态机、关闭/补录复盘必填与归档、
 * 线索转化守卫序与回写、方案分成校验与审批闭环（防自批自审）、里程碑/认证动作守卫、
 * 两个 list 的 mine/dept/all 三档收敛与降级。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerOpportunityServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private final FakeOpportunityRepository oppRepo = new FakeOpportunityRepository();
    private final FakeLeadRepository leadRepo = new FakeLeadRepository();
    private final FakeSolutionRepository solutionRepo = new FakeSolutionRepository();
    private final FakeMilestoneRepository milestoneRepo = new FakeMilestoneRepository();
    private final FakeWinReviewRepository winReviewRepo = new FakeWinReviewRepository();
    private final FakeEcoCertRepository ecoCertRepo = new FakeEcoCertRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerOpportunityServiceImpl service = new FePartnerOpportunityServiceImpl(
            oppRepo, leadRepo, solutionRepo, milestoneRepo, winReviewRepo, ecoCertRepo, partnerRepo);

    // ==================== ① 报备商机 ====================

    @Test
    void 报备商机_守卫序与缺省值() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("商机信息不能为空",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(null)).getMessage());
            assertEquals("请先选择伙伴",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(new PartnerOpportunityCmd())).getMessage());

            PartnerOpportunityCmd cmd = oppCmd(999999L);
            assertEquals("请先选择伙伴",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(cmd)).getMessage());

            Long potential = partnerRepo.seed(ME, MY_DEPT, "potential", "channel");
            cmd.setPartnerId(potential);
            assertEquals("只有「合格」状态的伙伴可以报备商机（当前主档状态不允许）",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(cmd)).getMessage());

            Long otherPartner = partnerRepo.seed(OTHER, OTHER_DEPT, "qualified", "channel");
            cmd.setPartnerId(otherPartner);
            ServiceException crossEx = assertThrows(ServiceException.class, () -> service.createOpportunity(cmd));
            assertEquals("没有权限操作该伙伴", crossEx.getMessage());
            assertEquals(Integer.valueOf(403), crossEx.getCode());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            PartnerOpportunityCmd valid = oppCmd(partnerId);
            valid.setTitle(null);
            assertEquals("请填写商机名称与客户名称",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(valid)).getMessage());
            valid.setTitle("数字化商机");
            valid.setCustomerName(" ");
            assertEquals("请填写商机名称与客户名称",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(valid)).getMessage());
            valid.setCustomerName("甲方集团");
            valid.setRegion(null);
            assertEquals("请选择区域与产品线",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(valid)).getMessage());
            valid.setRegion("华东");
            valid.setLine(null);
            assertEquals("请选择区域与产品线",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(valid)).getMessage());
            valid.setLine("CRM");
            valid.setExpectedAmount(BigDecimal.ZERO);
            assertEquals("预计金额必须大于 0",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(valid)).getMessage());
            valid.setExpectedAmount(null);
            assertEquals("预计金额必须大于 0",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(valid)).getMessage());
            valid.setExpectedAmount(new BigDecimal("100"));
            valid.setExpectedCloseAt(null);
            assertEquals("预计关闭日期必须晚于今天",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(valid)).getMessage());
            valid.setExpectedCloseAt(LocalDate.now().toString());
            assertEquals("预计关闭日期必须晚于今天",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(valid)).getMessage());
            valid.setExpectedCloseAt("2026-13-40");
            assertEquals("预计关闭日期格式不正确，应为 yyyy-MM-dd",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(valid)).getMessage());
            valid.setExpectedCloseAt(LocalDate.now().minusDays(1).toString());
            assertEquals("预计关闭日期必须晚于今天",
                    assertThrows(ServiceException.class, () -> service.createOpportunity(valid)).getMessage());

            valid.setExpectedCloseAt(LocalDate.now().plusDays(30).toString());
            Long id = service.createOpportunity(valid);
            FePartnerOpportunity e = oppRepo.selectById(id);
            assertEquals("lead", e.getStage(), "stage 缺省 lead");
            assertEquals("伙伴报备", e.getSource(), "source 缺省伙伴报备");
            assertEquals("测试员", e.getOwner(), "owner 缺省登录昵称");
            assertEquals(LocalDate.now().toString(), e.getCreatedAt(), "createdAt 缺省今天");
            assertEquals(LocalDate.now().plusDays(30).toString(), e.getExpectedCloseAt());
            assertEquals(partnerId, e.getPartnerId());
            assertTrue(e.getOppNo().startsWith("OPP"), "编号前缀 OPP+雪花");
            assertEquals(ME, e.getOwnerId());
            assertEquals("测试员", e.getOwnerName());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals("测试部", e.getDeptName());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());

            PartnerOpportunityCmd explicit = oppCmd(partnerId);
            explicit.setSource("转介绍");
            explicit.setOwner("李经理");
            FePartnerOpportunity e2 = oppRepo.selectById(service.createOpportunity(explicit));
            assertEquals("转介绍", e2.getSource(), "显式来源保留");
            assertEquals("李经理", e2.getOwner(), "显式负责人保留");
        }
    }

    // ==================== ② 阶段推进 ====================

    @Test
    void 阶段推进_状态机与关闭拦截() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("商机 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.advanceOpportunity(null)).getMessage());
            assertEquals("商机不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.advanceOpportunity(999999L)).getMessage());

            Long otherId = seedOtherOpp();
            ServiceException crossEx = assertThrows(ServiceException.class, () -> service.advanceOpportunity(otherId));
            assertEquals("没有权限操作该商机", crossEx.getMessage());
            assertEquals(Integer.valueOf(403), crossEx.getCode());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            Long id = service.createOpportunity(oppCmd(partnerId));
            service.advanceOpportunity(id);
            assertEquals("qualified", oppRepo.selectById(id).getStage());
            service.advanceOpportunity(id);
            assertEquals("proposal", oppRepo.selectById(id).getStage());
            service.advanceOpportunity(id);
            assertEquals("negotiation", oppRepo.selectById(id).getStage());
            assertEquals("商务中之后请走「赢单/丢单」关闭并填写复盘",
                    assertThrows(ServiceException.class, () -> service.advanceOpportunity(id)).getMessage());

            service.closeOpportunity(closeCmd(id, "won"));
            assertEquals("已关闭的商机不能推进",
                    assertThrows(ServiceException.class, () -> service.advanceOpportunity(id)).getMessage());

            Long id2 = service.createOpportunity(oppCmd(partnerId));
            oppRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.advanceOpportunity(id2)).getMessage());
        }
    }

    // ==================== ③ 关闭与复盘 ====================

    @Test
    void 关闭与复盘_必填守卫与归档() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("商机 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.closeOpportunity(null)).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            Long id = service.createOpportunity(oppCmd(partnerId));
            PartnerOppCloseCmd cmd = closeCmd(id, "won");
            cmd.setReason(null);
            assertEquals("请填写赢单/丢单原因，复盘要能追溯",
                    assertThrows(ServiceException.class, () -> service.closeOpportunity(cmd)).getMessage());
            cmd.setReason("价格优势");
            cmd.setLessons(null);
            assertEquals("请填写经验教训，复盘不是走形式",
                    assertThrows(ServiceException.class, () -> service.closeOpportunity(cmd)).getMessage());
            cmd.setLessons("提前锁定预算");
            cmd.setReviewer(null);
            assertEquals("请填写复盘人",
                    assertThrows(ServiceException.class, () -> service.closeOpportunity(cmd)).getMessage());
            cmd.setReviewer("王复盘");
            cmd.setResult("draw");
            assertEquals("关闭结果不正确，应为 won/lost",
                    assertThrows(ServiceException.class, () -> service.closeOpportunity(cmd)).getMessage());

            cmd.setResult("won");
            service.closeOpportunity(cmd);
            FePartnerOpportunity opp = oppRepo.selectById(id);
            assertEquals("won", opp.getStage());
            assertEquals("价格优势", opp.getCloseNote());
            FePartnerWinReview review = winReviewRepo.selectByOppId(id);
            assertNotNull(review, "关闭同步生成复盘");
            assertEquals("won", review.getResult());
            assertEquals(0, new BigDecimal("100").compareTo(review.getAmount()), "金额取商机预计金额快照");
            assertEquals("价格优势", review.getReason());
            assertEquals("提前锁定预算", review.getLessons());
            assertEquals("王复盘", review.getReviewer());
            assertEquals(LocalDate.now().toString(), review.getCreatedAt());
            assertEquals(1, review.getVersion());

            assertEquals("只有进行中的商机可以关闭",
                    assertThrows(ServiceException.class, () -> service.closeOpportunity(closeCmd(id, "lost"))).getMessage());
            assertEquals("该商机已有复盘，无需补录",
                    assertThrows(ServiceException.class, () -> service.backfillReview(reviewCmd(id, "补", "补", "补"))).getMessage());

            Long activeId = service.createOpportunity(oppCmd(partnerId));
            assertEquals("只有已关闭的商机可以补录复盘",
                    assertThrows(ServiceException.class, () -> service.backfillReview(reviewCmd(activeId, "补", "补", "补"))).getMessage());

            // 已关闭但无复盘（历史数据）：直接播种，补录不改商机
            Long closedId = seedClosedOpp("lost");
            assertEquals("补录复盘必须填写原因、经验教训与复盘人",
                    assertThrows(ServiceException.class, () -> service.backfillReview(reviewCmd(closedId, null, "教训", "复盘人"))).getMessage());
            service.backfillReview(reviewCmd(closedId, "历史丢单原因", "历史教训", "历史复盘人"));
            FePartnerWinReview backfilled = winReviewRepo.selectByOppId(closedId);
            assertNotNull(backfilled);
            assertEquals("lost", backfilled.getResult(), "result 取商机当前 stage");
            FePartnerOpportunity closedAfter = oppRepo.selectById(closedId);
            assertEquals("lost", closedAfter.getStage(), "补录不改商机");
            assertEquals(1, closedAfter.getVersion(), "补录不改商机版本");
        }
    }

    // ==================== ④ 线索转化 ====================

    @Test
    void 线索转化_守卫序与回写() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("线索 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.convertLead(null)).getMessage());
            assertEquals("只有新建/跟进中的线索可以转化",
                    assertThrows(ServiceException.class, () -> service.convertLead(convertCmd(999999L, null))).getMessage());

            Long convertedLead = seedLead("converted", ME, MY_DEPT, "伙伴报备");
            assertEquals("只有新建/跟进中的线索可以转化",
                    assertThrows(ServiceException.class, () -> service.convertLead(convertCmd(convertedLead, null))).getMessage());
            Long invalidLead = seedLead("invalid", ME, MY_DEPT, "伙伴报备");
            assertEquals("只有新建/跟进中的线索可以转化",
                    assertThrows(ServiceException.class, () -> service.convertLead(convertCmd(invalidLead, null))).getMessage());
            Long otherLead = seedLead("new", OTHER, OTHER_DEPT, "伙伴报备");
            ServiceException crossLead = assertThrows(ServiceException.class, () -> service.convertLead(convertCmd(otherLead, null)));
            assertEquals("没有权限操作该线索", crossLead.getMessage());
            assertEquals(Integer.valueOf(403), crossLead.getCode());

            Long leadId = seedLead("new", ME, MY_DEPT, "伙伴报备");
            assertEquals("请选择「合格」状态的伙伴承接该线索",
                    assertThrows(ServiceException.class, () -> service.convertLead(convertCmd(leadId, null))).getMessage());
            assertEquals("请选择「合格」状态的伙伴承接该线索",
                    assertThrows(ServiceException.class, () -> service.convertLead(convertCmd(leadId, 999999L))).getMessage());
            Long potential = partnerRepo.seed(ME, MY_DEPT, "potential", "channel");
            assertEquals("请选择「合格」状态的伙伴承接该线索",
                    assertThrows(ServiceException.class, () -> service.convertLead(convertCmd(leadId, potential))).getMessage());
            Long otherPartner = partnerRepo.seed(OTHER, OTHER_DEPT, "qualified", "channel");
            ServiceException crossPartner = assertThrows(ServiceException.class, () -> service.convertLead(convertCmd(leadId, otherPartner)));
            assertEquals("没有权限操作该伙伴", crossPartner.getMessage());
            assertEquals(Integer.valueOf(403), crossPartner.getCode());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            PartnerLeadConvertCmd cmd = convertCmd(leadId, partnerId);
            cmd.setExpectedAmount(BigDecimal.ZERO);
            assertEquals("预计金额必须大于 0",
                    assertThrows(ServiceException.class, () -> service.convertLead(cmd)).getMessage());
            cmd.setExpectedAmount(new BigDecimal("80"));
            cmd.setExpectedCloseAt(null);
            assertEquals("预计关闭日期必须晚于今天",
                    assertThrows(ServiceException.class, () -> service.convertLead(cmd)).getMessage());

            cmd.setExpectedCloseAt(LocalDate.now().plusDays(30).toString());
            Long newOppId = service.convertLead(cmd);
            FePartnerLead leadAfter = leadRepo.selectById(leadId);
            assertEquals("converted", leadAfter.getStatus());
            assertEquals(newOppId, leadAfter.getConvertedOppId());
            FePartnerOpportunity opp = oppRepo.selectById(newOppId);
            assertEquals("线索公司 CRM商机", opp.getTitle());
            assertEquals("线索公司", opp.getCustomerName());
            assertEquals("华东", opp.getRegion());
            assertEquals("CRM", opp.getLine());
            assertEquals("qualified", opp.getStage(), "转化商机直接 qualified");
            assertEquals("伙伴报备", opp.getSource(), "非市场活动/官网注册来源保留");
            assertEquals("测试员", opp.getOwner());
            assertEquals(0, new BigDecimal("80").compareTo(opp.getExpectedAmount()));
            assertEquals(partnerId, opp.getPartnerId());
            assertEquals(ME, opp.getOwnerId());
            assertEquals(1, opp.getVersion());

            Long marketLead = seedLead("following", ME, MY_DEPT, "市场活动");
            FePartnerOpportunity mapped = oppRepo.selectById(service.convertLead(convertCmd(marketLead, partnerId)));
            assertEquals("自拓", mapped.getSource(), "市场活动映射为自拓");
            Long webLead = seedLead("new", ME, MY_DEPT, "官网注册");
            FePartnerOpportunity mapped2 = oppRepo.selectById(service.convertLead(convertCmd(webLead, partnerId)));
            assertEquals("自拓", mapped2.getSource(), "官网注册映射为自拓");

            // 回写冲突：fake 无事务回滚，用独立线索记录
            Long conflictLead = seedLead("new", ME, MY_DEPT, "伙伴报备");
            leadRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.convertLead(convertCmd(conflictLead, partnerId))).getMessage());
        }
    }

    // ==================== ⑤ 联合方案 ====================

    @Test
    void 联合方案_分成校验与审批闭环() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("联合方案信息不能为空",
                    assertThrows(ServiceException.class, () -> service.createSolution(null)).getMessage());
            assertEquals("请先选择商机",
                    assertThrows(ServiceException.class, () -> service.createSolution(new PartnerSolutionCmd())).getMessage());
            PartnerSolutionCmd cmd = solutionCmd(999999L);
            assertEquals("请先选择商机",
                    assertThrows(ServiceException.class, () -> service.createSolution(cmd)).getMessage());

            Long closedOpp = seedClosedOpp("won");
            cmd.setOppId(closedOpp);
            assertEquals("已关闭的商机不能再建联合方案",
                    assertThrows(ServiceException.class, () -> service.createSolution(cmd)).getMessage());
            Long otherOpp = seedOtherOpp();
            cmd.setOppId(otherOpp);
            ServiceException crossEx = assertThrows(ServiceException.class, () -> service.createSolution(cmd));
            assertEquals("没有权限操作该商机", crossEx.getMessage());
            assertEquals(Integer.valueOf(403), crossEx.getCode());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            Long oppId = service.createOpportunity(oppCmd(partnerId));
            PartnerSolutionCmd valid = solutionCmd(oppId);
            valid.setTitle(null);
            assertEquals("请填写方案名称",
                    assertThrows(ServiceException.class, () -> service.createSolution(valid)).getMessage());
            valid.setTitle("联合数字化方案");
            valid.setOurShare(new BigDecimal("0.6"));
            valid.setPartnerShare(new BigDecimal("0.3"));
            assertEquals("方案被拦截：双方分成合计必须为 100%（当前 90%）",
                    assertThrows(ServiceException.class, () -> service.createSolution(valid)).getMessage());
            valid.setOurShare(new BigDecimal("0.4"));
            valid.setPartnerShare(new BigDecimal("0.6"));
            assertEquals("方案被拦截：伙伴分成 60% 超过上限 50%",
                    assertThrows(ServiceException.class, () -> service.createSolution(valid)).getMessage());
            valid.setOurShare(new BigDecimal("-0.1"));
            valid.setPartnerShare(new BigDecimal("1.1"));
            assertEquals("方案被拦截：伙伴分成 110% 超过上限 50%；分成不能为负",
                    assertThrows(ServiceException.class, () -> service.createSolution(valid)).getMessage());
            valid.setOurShare(new BigDecimal("0.6"));
            valid.setPartnerShare(new BigDecimal("0.4"));
            valid.setAmount(null);
            assertEquals("方案被拦截：方案金额必须大于 0",
                    assertThrows(ServiceException.class, () -> service.createSolution(valid)).getMessage());
            valid.setAmount(BigDecimal.ZERO);
            assertEquals("方案被拦截：方案金额必须大于 0",
                    assertThrows(ServiceException.class, () -> service.createSolution(valid)).getMessage());
            valid.setAmount(new BigDecimal("100"));
            valid.setSubmittedBy(null);
            assertEquals("请填写提交人",
                    assertThrows(ServiceException.class, () -> service.createSolution(valid)).getMessage());

            valid.setSubmittedBy("赵提交");
            Long solId = service.createSolution(valid);
            FePartnerJointSolution sol = solutionRepo.selectById(solId);
            assertEquals("reviewing", sol.getStatus(), "create 直接 reviewing");
            assertEquals(oppRepo.selectById(oppId).getPartnerId(), sol.getPartnerId(), "partnerId 取自商机");
            assertTrue(sol.getSolNo().startsWith("SOL"));
            assertEquals(0, new BigDecimal("0.6").compareTo(sol.getOurShare()));
            assertEquals(0, new BigDecimal("0.4").compareTo(sol.getPartnerShare()));
            assertEquals("赵提交", sol.getSubmittedBy());
            assertEquals(LocalDate.now().toString(), sol.getCreatedAt());
            assertEquals(ME, sol.getOwnerId());
            assertEquals(1, sol.getVersion());

            // 提交审批：仅 draft
            Long draftId = seedSolution("draft", ME, MY_DEPT, "赵提交", "0.5", "0.5");
            service.submitSolution(draftId);
            assertEquals("reviewing", solutionRepo.selectById(draftId).getStatus());
            assertEquals("只有草稿状态的方案可以提交审批",
                    assertThrows(ServiceException.class, () -> service.submitSolution(draftId)).getMessage());
            Long badDraft = seedSolution("draft", ME, MY_DEPT, "赵提交", "0.6", "0.3");
            assertEquals("提交被拦截：双方分成合计必须为 100%（当前 90%）",
                    assertThrows(ServiceException.class, () -> service.submitSolution(badDraft)).getMessage());

            // 审批闭环
            assertEquals("联合方案 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.reviewSolution(null)).getMessage());
            assertEquals("只有待审批的方案可以审批",
                    assertThrows(ServiceException.class, () -> service.reviewSolution(solutionReviewCmd(badDraft, true, "钱复核", "同意"))).getMessage());
            PartnerSolutionReviewCmd review = solutionReviewCmd(solId, true, null, "同意");
            assertEquals("请填写复核人",
                    assertThrows(ServiceException.class, () -> service.reviewSolution(review)).getMessage());
            review.setReviewer("赵提交");
            assertEquals("复核人不得与提交人相同，防止自批自审",
                    assertThrows(ServiceException.class, () -> service.reviewSolution(review)).getMessage());
            review.setReviewer("钱复核");
            review.setNote(null);
            assertEquals("请填写审批意见",
                    assertThrows(ServiceException.class, () -> service.reviewSolution(review)).getMessage());
            review.setNote("同意");
            Long badReviewing = seedSolution("reviewing", ME, MY_DEPT, "赵提交", "0.6", "0.3");
            assertEquals("不能通过：双方分成合计必须为 100%（当前 90%）",
                    assertThrows(ServiceException.class, () -> service.reviewSolution(solutionReviewCmd(badReviewing, true, "钱复核", "同意"))).getMessage());

            service.reviewSolution(review);
            FePartnerJointSolution approved = solutionRepo.selectById(solId);
            assertEquals("approved", approved.getStatus());
            assertEquals("钱复核", approved.getReviewedBy());
            assertEquals("同意", approved.getReviewNote());
            assertEquals("只有待审批的方案可以审批",
                    assertThrows(ServiceException.class, () -> service.reviewSolution(review)).getMessage());

            Long rejectId = seedSolution("reviewing", ME, MY_DEPT, "赵提交", "0.5", "0.5");
            service.reviewSolution(solutionReviewCmd(rejectId, false, "钱复核", "不同意"));
            assertEquals("rejected", solutionRepo.selectById(rejectId).getStatus());
            Long nullApproveId = seedSolution("reviewing", ME, MY_DEPT, "赵提交", "0.5", "0.5");
            service.reviewSolution(solutionReviewCmd(nullApproveId, null, "钱复核", "缺省按驳回"));
            assertEquals("rejected", solutionRepo.selectById(nullApproveId).getStatus(), "approve 缺省按驳回");

            Long otherSol = seedSolution("reviewing", OTHER, OTHER_DEPT, "别人", "0.5", "0.5");
            ServiceException crossSol = assertThrows(ServiceException.class,
                    () -> service.reviewSolution(solutionReviewCmd(otherSol, true, "钱复核", "同意")));
            assertEquals("没有权限操作该联合方案", crossSol.getMessage());
            assertEquals(Integer.valueOf(403), crossSol.getCode());

            Long conflictId = seedSolution("reviewing", ME, MY_DEPT, "赵提交", "0.5", "0.5");
            solutionRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.reviewSolution(solutionReviewCmd(conflictId, true, "钱复核", "同意"))).getMessage());
        }
    }

    // ==================== ⑥ 里程碑与认证 ====================

    @Test
    void 里程碑与认证_动作守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("里程碑 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.completeMilestone(null)).getMessage());
            assertEquals("该里程碑已完成或不存在",
                    assertThrows(ServiceException.class, () -> service.completeMilestone(999999L)).getMessage());
            Long doneId = seedMilestone(999L, "done");
            assertEquals("该里程碑已完成或不存在",
                    assertThrows(ServiceException.class, () -> service.completeMilestone(doneId)).getMessage());
            Long orphanId = seedMilestone(999999L, "pending");
            assertEquals("商机不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.completeMilestone(orphanId)).getMessage());
            Long otherOpp = seedOtherOpp();
            Long otherMs = seedMilestone(otherOpp, "pending");
            ServiceException crossMs = assertThrows(ServiceException.class, () -> service.completeMilestone(otherMs));
            assertEquals("没有权限操作该商机", crossMs.getMessage());
            assertEquals(Integer.valueOf(403), crossMs.getCode());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            Long oppId = service.createOpportunity(oppCmd(partnerId));
            Long msId = seedMilestone(oppId, "pending");
            service.completeMilestone(msId);
            FePartnerMilestone ms = milestoneRepo.selectById(msId);
            assertEquals("done", ms.getStatus());
            assertEquals(LocalDate.now().toString(), ms.getDoneAt());
            assertEquals("该里程碑已完成或不存在",
                    assertThrows(ServiceException.class, () -> service.completeMilestone(msId)).getMessage());
            Long msId2 = seedMilestone(oppId, "pending");
            milestoneRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.completeMilestone(msId2)).getMessage());

            // 认证续期
            assertEquals("认证 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.renewCert(null)).getMessage());
            assertEquals("认证不存在",
                    assertThrows(ServiceException.class, () -> service.renewCert(renewCmd(999999L, LocalDate.now().plusDays(20).toString()))).getMessage());
            Long orphanCert = seedCert(999999L, LocalDate.now().plusDays(10).toString(), "active");
            assertEquals("伙伴不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.renewCert(renewCmd(orphanCert, LocalDate.now().plusDays(20).toString()))).getMessage());
            Long otherPartner = partnerRepo.seed(OTHER, OTHER_DEPT, "qualified", "channel");
            Long otherCert = seedCert(otherPartner, LocalDate.now().plusDays(10).toString(), "active");
            ServiceException crossCert = assertThrows(ServiceException.class,
                    () -> service.renewCert(renewCmd(otherCert, LocalDate.now().plusDays(20).toString())));
            assertEquals("没有权限操作该伙伴", crossCert.getMessage());
            assertEquals(Integer.valueOf(403), crossCert.getCode());

            Long certId = seedCert(partnerId, LocalDate.now().plusDays(10).toString(), "active");
            assertEquals("新有效期必须晚于今天",
                    assertThrows(ServiceException.class, () -> service.renewCert(renewCmd(certId, null))).getMessage());
            assertEquals("新有效期必须晚于今天",
                    assertThrows(ServiceException.class, () -> service.renewCert(renewCmd(certId, LocalDate.now().toString()))).getMessage());
            assertEquals("新有效期格式不正确，应为 yyyy-MM-dd",
                    assertThrows(ServiceException.class, () -> service.renewCert(renewCmd(certId, "2026-13-40"))).getMessage());
            assertEquals("新有效期必须晚于今天",
                    assertThrows(ServiceException.class, () -> service.renewCert(renewCmd(certId, LocalDate.now().minusDays(1).toString()))).getMessage());
            assertEquals("新有效期必须晚于原有效期，续期不是改期",
                    assertThrows(ServiceException.class, () -> service.renewCert(renewCmd(certId, LocalDate.now().plusDays(5).toString()))).getMessage());

            service.renewCert(renewCmd(certId, LocalDate.now().plusDays(20).toString()));
            FePartnerEcoCert renewed = ecoCertRepo.selectById(certId);
            assertEquals(LocalDate.now().plusDays(20).toString(), renewed.getValidTo());
            assertEquals("active", renewed.getStatus());

            // demo 别名 validTo 字段同样生效
            Long certId2 = seedCert(partnerId, LocalDate.now().plusDays(10).toString(), "suspended");
            PartnerCertRenewCmd alias = new PartnerCertRenewCmd();
            alias.setId(certId2);
            alias.setValidTo(LocalDate.now().plusDays(30).toString());
            service.renewCert(alias);
            FePartnerEcoCert renewed2 = ecoCertRepo.selectById(certId2);
            assertEquals(LocalDate.now().plusDays(30).toString(), renewed2.getValidTo());
            assertEquals("active", renewed2.getStatus(), "暂停认证续期后恢复 active");
        }
    }

    // ==================== ⑦ 分页 ====================

    @Test
    void 分页_三档收敛与降级() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "qualified", "channel");
            service.createOpportunity(oppCmd(partnerId));
            seedOtherOpp();
            seedColleagueOpp();

            PageResult<FePartnerOpportunity> mine = service.pageOpportunity(1, 10, null);
            assertEquals(1, mine.getTotal());
            assertEquals("数字化商机", mine.getRows().get(0).getTitle());

            FePartnerOpportunityQuery deptQuery = new FePartnerOpportunityQuery();
            deptQuery.setScope("dept");
            assertEquals(2, service.pageOpportunity(1, 10, deptQuery).getTotal());

            FePartnerOpportunityQuery allQuery = new FePartnerOpportunityQuery();
            allQuery.setScope("all");
            assertEquals(1, service.pageOpportunity(1, 10, allQuery).getTotal(), "非超管 all 降级 mine");

            FePartnerOpportunityQuery unknown = new FePartnerOpportunityQuery();
            unknown.setScope("whatever");
            assertEquals(1, service.pageOpportunity(1, 10, unknown).getTotal());

            PageResult<FePartnerOpportunity> capped = service.pageOpportunity(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());

            FePartnerOpportunityQuery kw = new FePartnerOpportunityQuery();
            kw.setScope("dept");
            kw.setKeyword("同事");
            assertEquals(1, service.pageOpportunity(1, 10, kw).getTotal(), "keyword 命中标题");
            FePartnerOpportunityQuery stageQuery = new FePartnerOpportunityQuery();
            stageQuery.setScope("dept");
            stageQuery.setStage("lead");
            assertEquals(2, service.pageOpportunity(1, 10, stageQuery).getTotal());
            FePartnerOpportunityQuery partnerQuery = new FePartnerOpportunityQuery();
            partnerQuery.setScope("dept");
            partnerQuery.setPartnerId(partnerId);
            assertEquals(1, service.pageOpportunity(1, 10, partnerQuery).getTotal());

            // 线索列表同口径
            seedLead("new", ME, MY_DEPT, "伙伴报备");
            seedLead("new", OTHER, OTHER_DEPT, "伙伴报备");
            seedLead("following", OTHER, MY_DEPT, "市场活动");
            assertEquals(1, service.pageLead(1, 10, null).getTotal());
            FePartnerLeadQuery leadDept = new FePartnerLeadQuery();
            leadDept.setScope("dept");
            assertEquals(2, service.pageLead(1, 10, leadDept).getTotal());
            FePartnerLeadQuery leadAll = new FePartnerLeadQuery();
            leadAll.setScope("all");
            assertEquals(1, service.pageLead(1, 10, leadAll).getTotal());
            FePartnerLeadQuery leadStatus = new FePartnerLeadQuery();
            leadStatus.setScope("dept");
            leadStatus.setStatus("following");
            assertEquals(1, service.pageLead(1, 10, leadStatus).getTotal());
            FePartnerLeadQuery leadSource = new FePartnerLeadQuery();
            leadSource.setScope("dept");
            leadSource.setSource("市场活动");
            assertEquals(1, service.pageLead(1, 10, leadSource).getTotal());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerOpportunityQuery allQuery = new FePartnerOpportunityQuery();
            allQuery.setScope("all");
            assertEquals(3, service.pageOpportunity(1, 10, allQuery).getTotal(), "超管 all 不收敛");
            FePartnerOpportunityQuery kwNo = new FePartnerOpportunityQuery();
            kwNo.setScope("all");
            kwNo.setKeyword("OPP-OTHER");
            assertEquals(1, service.pageOpportunity(1, 10, kwNo).getTotal(), "keyword 命中编号");
            FePartnerOpportunityQuery kwCustomer = new FePartnerOpportunityQuery();
            kwCustomer.setScope("all");
            kwCustomer.setKeyword("其他客户");
            assertEquals(1, service.pageOpportunity(1, 10, kwCustomer).getTotal(), "keyword 命中客户名称");

            FePartnerLeadQuery leadAll = new FePartnerLeadQuery();
            leadAll.setScope("all");
            assertEquals(3, service.pageLead(1, 10, leadAll).getTotal());
            FePartnerLeadQuery leadKw = new FePartnerLeadQuery();
            leadKw.setScope("all");
            leadKw.setKeyword("张三");
            assertEquals(1, service.pageLead(1, 10, leadKw).getTotal(), "keyword 命中联系人");
        }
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

    private static MockedStatic<LoginHelper> loginAsAdmin() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(true);
        login.when(LoginHelper::getUserId).thenReturn(1L);
        login.when(LoginHelper::getDeptId).thenReturn(100L);
        login.when(LoginHelper::getUsername).thenReturn("admin");
        login.when(LoginHelper::getNickName).thenReturn("超管");
        login.when(LoginHelper::getDeptName).thenReturn("管理部");
        return login;
    }

    private static PartnerOpportunityCmd oppCmd(Long partnerId) {
        PartnerOpportunityCmd cmd = new PartnerOpportunityCmd();
        cmd.setPartnerId(partnerId);
        cmd.setTitle("数字化商机");
        cmd.setCustomerName("甲方集团");
        cmd.setRegion("华东");
        cmd.setLine("CRM");
        cmd.setExpectedAmount(new BigDecimal("100"));
        cmd.setExpectedCloseAt(LocalDate.now().plusDays(30).toString());
        return cmd;
    }

    private static PartnerOppCloseCmd closeCmd(Long id, String result) {
        PartnerOppCloseCmd cmd = new PartnerOppCloseCmd();
        cmd.setId(id);
        cmd.setResult(result);
        cmd.setReason("价格优势");
        cmd.setLessons("提前锁定预算");
        cmd.setReviewer("王复盘");
        return cmd;
    }

    private static PartnerOppReviewCmd reviewCmd(Long id, String reason, String lessons, String reviewer) {
        PartnerOppReviewCmd cmd = new PartnerOppReviewCmd();
        cmd.setId(id);
        cmd.setReason(reason);
        cmd.setLessons(lessons);
        cmd.setReviewer(reviewer);
        return cmd;
    }

    private static PartnerLeadConvertCmd convertCmd(Long leadId, Long partnerId) {
        PartnerLeadConvertCmd cmd = new PartnerLeadConvertCmd();
        cmd.setId(leadId);
        cmd.setPartnerId(partnerId);
        cmd.setExpectedAmount(new BigDecimal("80"));
        cmd.setExpectedCloseAt(LocalDate.now().plusDays(30).toString());
        return cmd;
    }

    private static PartnerSolutionCmd solutionCmd(Long oppId) {
        PartnerSolutionCmd cmd = new PartnerSolutionCmd();
        cmd.setOppId(oppId);
        cmd.setTitle("联合数字化方案");
        cmd.setOurShare(new BigDecimal("0.6"));
        cmd.setPartnerShare(new BigDecimal("0.4"));
        cmd.setAmount(new BigDecimal("100"));
        cmd.setSubmittedBy("赵提交");
        return cmd;
    }

    private static PartnerSolutionReviewCmd solutionReviewCmd(Long id, Boolean approve, String reviewer, String note) {
        PartnerSolutionReviewCmd cmd = new PartnerSolutionReviewCmd();
        cmd.setId(id);
        cmd.setApprove(approve);
        cmd.setReviewer(reviewer);
        cmd.setNote(note);
        return cmd;
    }

    private static PartnerCertRenewCmd renewCmd(Long id, String newValidTo) {
        PartnerCertRenewCmd cmd = new PartnerCertRenewCmd();
        cmd.setId(id);
        cmd.setNewValidTo(newValidTo);
        return cmd;
    }

    private Long seedOtherOpp() {
        return seedOpp("OPP-OTHER-001", "他人商机", "其他客户", OTHER, OTHER_DEPT, "lead");
    }

    private void seedColleagueOpp() {
        seedOpp("OPP-COLLEAGUE-001", "同事商机", "同事客户", OTHER, MY_DEPT, "lead");
    }

    private Long seedClosedOpp(String stage) {
        return seedOpp("OPP-CLOSED-" + stage, "已关闭商机", "关闭客户", ME, MY_DEPT, stage);
    }

    private Long seedOpp(String oppNo, String title, String customerName, Long ownerId, Long deptId, String stage) {
        FePartnerOpportunity e = new FePartnerOpportunity();
        e.setOppNo(oppNo);
        e.setTitle(title);
        e.setPartnerId(1L);
        e.setCustomerName(customerName);
        e.setRegion("华东");
        e.setLine("CRM");
        e.setExpectedAmount(new BigDecimal("100"));
        e.setStage(stage);
        e.setSource("伙伴报备");
        e.setOwner("");
        e.setCreatedAt(LocalDate.now().toString());
        e.setOwnerId(ownerId);
        e.setOwnerName("播种");
        e.setDeptId(deptId);
        e.setDeptName("播种部");
        e.setVersion(1);
        e.setDelFlag("0");
        return oppRepo.insert(e);
    }

    private Long seedLead(String status, Long ownerId, Long deptId, String source) {
        FePartnerLead e = new FePartnerLead();
        e.setLeadNo("LD-SEED-" + status);
        e.setCompany("线索公司");
        e.setContact(Objects.equals(ownerId, ME) ? "张三" : "李四");
        e.setRegion("华东");
        e.setIntentLine("CRM");
        e.setSource(source);
        e.setStatus(status);
        e.setCreatedAt(LocalDate.now().toString());
        e.setOwnerId(ownerId);
        e.setOwnerName("播种");
        e.setDeptId(deptId);
        e.setDeptName("播种部");
        e.setVersion(1);
        e.setDelFlag("0");
        return leadRepo.insert(e);
    }

    private Long seedSolution(String status, Long ownerId, Long deptId, String submittedBy, String ourShare, String partnerShare) {
        FePartnerJointSolution e = new FePartnerJointSolution();
        e.setSolNo("SOL-SEED");
        e.setTitle("播种方案");
        e.setOppId(1L);
        e.setPartnerId(1L);
        e.setStatus(status);
        e.setOurShare(new BigDecimal(ourShare));
        e.setPartnerShare(new BigDecimal(partnerShare));
        e.setAmount(new BigDecimal("100"));
        e.setSubmittedBy(submittedBy);
        e.setCreatedAt(LocalDate.now().toString());
        e.setOwnerId(ownerId);
        e.setOwnerName("播种");
        e.setDeptId(deptId);
        e.setDeptName("播种部");
        e.setVersion(1);
        e.setDelFlag("0");
        return solutionRepo.insert(e);
    }

    private Long seedMilestone(Long oppId, String status) {
        FePartnerMilestone e = new FePartnerMilestone();
        e.setOppId(oppId);
        e.setName("播种里程碑");
        e.setOwner("");
        e.setDueAt(LocalDate.now().plusDays(10).toString());
        e.setStatus(status);
        e.setVersion(1);
        e.setDelFlag("0");
        return milestoneRepo.insert(e);
    }

    private Long seedCert(Long partnerId, String validTo, String status) {
        FePartnerEcoCert e = new FePartnerEcoCert();
        e.setPartnerId(partnerId);
        e.setLevel("gold");
        e.setStatus(status);
        e.setValidFrom(LocalDate.now().minusDays(30).toString());
        e.setValidTo(validTo);
        e.setCertifiedBy("");
        e.setVersion(1);
        e.setDelFlag("0");
        return ecoCertRepo.insert(e);
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    private static boolean like(String value, String keyword) {
        return value != null && keyword != null && value.contains(keyword);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeOpportunityRepository implements FePartnerOpportunityRepository {
        private final Map<Long, FePartnerOpportunity> rows = new LinkedHashMap<>();
        private long idSeq = 2100L;
        boolean failNextUpdate;

        private List<FePartnerOpportunity> alive() {
            List<FePartnerOpportunity> result = new ArrayList<>();
            for (FePartnerOpportunity o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerOpportunity> selectPage(int pageNum, int pageSize, FePartnerOpportunityQuery query) {
            List<FePartnerOpportunity> visible = new ArrayList<>();
            for (FePartnerOpportunity o : alive()) {
                if (query.getOwnerId() != null && !Objects.equals(o.getOwnerId(), query.getOwnerId())) {
                    continue;
                }
                if (query.getDeptId() != null && !Objects.equals(o.getDeptId(), query.getDeptId())) {
                    continue;
                }
                if (query.getStage() != null && !query.getStage().isBlank() && !query.getStage().equals(o.getStage())) {
                    continue;
                }
                if (query.getPartnerId() != null && !Objects.equals(o.getPartnerId(), query.getPartnerId())) {
                    continue;
                }
                if (query.getSource() != null && !query.getSource().isBlank() && !query.getSource().equals(o.getSource())) {
                    continue;
                }
                String kw = query.getKeyword();
                if (kw != null && !kw.isBlank()
                        && !like(o.getTitle(), kw) && !like(o.getOppNo(), kw) && !like(o.getCustomerName(), kw)) {
                    continue;
                }
                visible.add(o);
            }
            return slice(visible, pageNum, pageSize);
        }

        @Override
        public FePartnerOpportunity selectById(Long id) {
            FePartnerOpportunity o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerOpportunity entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerOpportunity entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerOpportunity stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerOpportunity next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerOpportunity o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerOpportunity copy(FePartnerOpportunity s) {
            FePartnerOpportunity d = new FePartnerOpportunity();
            d.setId(s.getId());
            d.setOppNo(s.getOppNo());
            d.setTitle(s.getTitle());
            d.setPartnerId(s.getPartnerId());
            d.setCustomerName(s.getCustomerName());
            d.setRegion(s.getRegion());
            d.setLine(s.getLine());
            d.setExpectedAmount(s.getExpectedAmount());
            d.setStage(s.getStage());
            d.setSource(s.getSource());
            d.setOwner(s.getOwner());
            d.setCreatedAt(s.getCreatedAt());
            d.setExpectedCloseAt(s.getExpectedCloseAt());
            d.setCloseNote(s.getCloseNote());
            d.setOwnerId(s.getOwnerId());
            d.setOwnerName(s.getOwnerName());
            d.setDeptId(s.getDeptId());
            d.setDeptName(s.getDeptName());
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

    private static final class FakeLeadRepository implements FePartnerLeadRepository {
        private final Map<Long, FePartnerLead> rows = new LinkedHashMap<>();
        private long idSeq = 2200L;
        boolean failNextUpdate;

        private List<FePartnerLead> alive() {
            List<FePartnerLead> result = new ArrayList<>();
            for (FePartnerLead o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerLead> selectPage(int pageNum, int pageSize, FePartnerLeadQuery query) {
            List<FePartnerLead> visible = new ArrayList<>();
            for (FePartnerLead o : alive()) {
                if (query.getOwnerId() != null && !Objects.equals(o.getOwnerId(), query.getOwnerId())) {
                    continue;
                }
                if (query.getDeptId() != null && !Objects.equals(o.getDeptId(), query.getDeptId())) {
                    continue;
                }
                if (query.getStatus() != null && !query.getStatus().isBlank() && !query.getStatus().equals(o.getStatus())) {
                    continue;
                }
                if (query.getSource() != null && !query.getSource().isBlank() && !query.getSource().equals(o.getSource())) {
                    continue;
                }
                if (query.getRegion() != null && !query.getRegion().isBlank() && !query.getRegion().equals(o.getRegion())) {
                    continue;
                }
                if (query.getIntentLine() != null && !query.getIntentLine().isBlank() && !query.getIntentLine().equals(o.getIntentLine())) {
                    continue;
                }
                String kw = query.getKeyword();
                if (kw != null && !kw.isBlank()
                        && !like(o.getCompany(), kw) && !like(o.getLeadNo(), kw) && !like(o.getContact(), kw)) {
                    continue;
                }
                visible.add(o);
            }
            return slice(visible, pageNum, pageSize);
        }

        @Override
        public FePartnerLead selectById(Long id) {
            FePartnerLead o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerLead entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerLead entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerLead stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerLead next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerLead o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerLead copy(FePartnerLead s) {
            FePartnerLead d = new FePartnerLead();
            d.setId(s.getId());
            d.setLeadNo(s.getLeadNo());
            d.setCompany(s.getCompany());
            d.setContact(s.getContact());
            d.setRegion(s.getRegion());
            d.setIntentLine(s.getIntentLine());
            d.setSource(s.getSource());
            d.setStatus(s.getStatus());
            d.setCreatedAt(s.getCreatedAt());
            d.setConvertedOppId(s.getConvertedOppId());
            d.setNote(s.getNote());
            d.setOwnerId(s.getOwnerId());
            d.setOwnerName(s.getOwnerName());
            d.setDeptId(s.getDeptId());
            d.setDeptName(s.getDeptName());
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

    private static final class FakeSolutionRepository implements FePartnerJointSolutionRepository {
        private final Map<Long, FePartnerJointSolution> rows = new LinkedHashMap<>();
        private long idSeq = 2300L;
        boolean failNextUpdate;

        private List<FePartnerJointSolution> alive() {
            List<FePartnerJointSolution> result = new ArrayList<>();
            for (FePartnerJointSolution o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerJointSolution> selectPage(int pageNum, int pageSize) {
            return slice(alive(), pageNum, pageSize);
        }

        @Override
        public FePartnerJointSolution selectById(Long id) {
            FePartnerJointSolution o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerJointSolution entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerJointSolution entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerJointSolution stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerJointSolution next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerJointSolution o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerJointSolution copy(FePartnerJointSolution s) {
            FePartnerJointSolution d = new FePartnerJointSolution();
            d.setId(s.getId());
            d.setSolNo(s.getSolNo());
            d.setTitle(s.getTitle());
            d.setOppId(s.getOppId());
            d.setPartnerId(s.getPartnerId());
            d.setStatus(s.getStatus());
            d.setOurShare(s.getOurShare());
            d.setPartnerShare(s.getPartnerShare());
            d.setAmount(s.getAmount());
            d.setSubmittedBy(s.getSubmittedBy());
            d.setReviewedBy(s.getReviewedBy());
            d.setReviewNote(s.getReviewNote());
            d.setCreatedAt(s.getCreatedAt());
            d.setOwnerId(s.getOwnerId());
            d.setOwnerName(s.getOwnerName());
            d.setDeptId(s.getDeptId());
            d.setDeptName(s.getDeptName());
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

    private static final class FakeMilestoneRepository implements FePartnerMilestoneRepository {
        private final Map<Long, FePartnerMilestone> rows = new LinkedHashMap<>();
        private long idSeq = 2400L;
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerMilestone> selectPage(int pageNum, int pageSize) {
            List<FePartnerMilestone> alive = new ArrayList<>();
            for (FePartnerMilestone o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    alive.add(copy(o));
                }
            }
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public FePartnerMilestone selectById(Long id) {
            FePartnerMilestone o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerMilestone entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerMilestone entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerMilestone stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerMilestone next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerMilestone o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerMilestone copy(FePartnerMilestone s) {
            FePartnerMilestone d = new FePartnerMilestone();
            d.setId(s.getId());
            d.setOppId(s.getOppId());
            d.setName(s.getName());
            d.setOwner(s.getOwner());
            d.setDueAt(s.getDueAt());
            d.setStatus(s.getStatus());
            d.setDoneAt(s.getDoneAt());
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

    private static final class FakeWinReviewRepository implements FePartnerWinReviewRepository {
        private final Map<Long, FePartnerWinReview> rows = new LinkedHashMap<>();
        private long idSeq = 2500L;

        @Override
        public PageResult<FePartnerWinReview> selectPage(int pageNum, int pageSize) {
            List<FePartnerWinReview> alive = new ArrayList<>();
            for (FePartnerWinReview o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    alive.add(copy(o));
                }
            }
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public FePartnerWinReview selectById(Long id) {
            FePartnerWinReview o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public FePartnerWinReview selectByOppId(Long oppId) {
            for (FePartnerWinReview o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && Objects.equals(o.getOppId(), oppId)) {
                    return copy(o);
                }
            }
            return null;
        }

        @Override
        public Long insert(FePartnerWinReview entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerWinReview entity) {
            FePartnerWinReview stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerWinReview next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerWinReview o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerWinReview copy(FePartnerWinReview s) {
            FePartnerWinReview d = new FePartnerWinReview();
            d.setId(s.getId());
            d.setOppId(s.getOppId());
            d.setResult(s.getResult());
            d.setAmount(s.getAmount());
            d.setReason(s.getReason());
            d.setLessons(s.getLessons());
            d.setReviewer(s.getReviewer());
            d.setCreatedAt(s.getCreatedAt());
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

    private static final class FakeEcoCertRepository implements FePartnerEcoCertRepository {
        private final Map<Long, FePartnerEcoCert> rows = new LinkedHashMap<>();
        private long idSeq = 2600L;
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerEcoCert> selectPage(int pageNum, int pageSize) {
            List<FePartnerEcoCert> alive = new ArrayList<>();
            for (FePartnerEcoCert o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    alive.add(copy(o));
                }
            }
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public FePartnerEcoCert selectById(Long id) {
            FePartnerEcoCert o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerEcoCert> selectAlive() {
            List<FePartnerEcoCert> alive = new ArrayList<>();
            for (FePartnerEcoCert o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    alive.add(copy(o));
                }
            }
            return alive;
        }

        @Override
        public Long insert(FePartnerEcoCert entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerEcoCert entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerEcoCert stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerEcoCert next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerEcoCert o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerEcoCert copy(FePartnerEcoCert s) {
            FePartnerEcoCert d = new FePartnerEcoCert();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setLevel(s.getLevel());
            d.setStatus(s.getStatus());
            d.setValidFrom(s.getValidFrom());
            d.setValidTo(s.getValidTo());
            d.setCertifiedBy(s.getCertifiedBy());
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

    /** 主档仓储 fake：商机族用 selectById（报备/转化/续期借父伙伴守卫） */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5000L;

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
            return copy(stored);
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            List<Long> ids = new ArrayList<>();
            for (FePartner row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !Objects.equals(row.getOwnerId(), ownerId)) {
                    continue;
                }
                if (deptId != null && !Objects.equals(row.getDeptId(), deptId)) {
                    continue;
                }
                ids.add(row.getId());
            }
            return ids;
        }

        @Override
        public int update(FePartner entity) {
            FePartner stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartner next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("商机族测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("商机族测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("商机族测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("商机族测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("商机族测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("商机族测试不按归属查伙伴");
        }

        private static FePartner copy(FePartner src) {
            FePartner dst = new FePartner();
            dst.setId(src.getId());
            dst.setName(src.getName());
            dst.setOwnerId(src.getOwnerId());
            dst.setDeptId(src.getDeptId());
            dst.setStatus(src.getStatus());
            dst.setRoles(src.getRoles());
            dst.setVersion(src.getVersion());
            dst.setDelFlag(src.getDelFlag());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }
}