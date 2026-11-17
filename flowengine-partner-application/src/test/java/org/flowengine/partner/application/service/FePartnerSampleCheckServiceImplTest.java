package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerSampleCancelCmd;
import org.flowengine.partner.application.cmd.PartnerSampleConcludeCmd;
import org.flowengine.partner.application.cmd.PartnerSampleStartCmd;
import org.flowengine.partner.application.cmd.PartnerSampleSubmitCmd;
import org.flowengine.partner.application.dto.PartnerSampleMetricsDTO;
import org.flowengine.partner.application.dto.PartnerSampleRankDTO;
import org.flowengine.partner.application.dto.PartnerSampleStatsDTO;
import org.flowengine.partner.application.service.impl.FePartnerSampleCheckServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerSampleCheck;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.query.FePartnerSampleCheckQuery;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerSampleCheckRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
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
 * 样品验证应用服务契约口径测试（契约 02 卷 §2.5，真源 demo/sample.ts）。
 * 仓储用内存 fake，登录态用 mockStatic(LoginHelper)，不起 Spring、不碰数据库。
 * 钉住：送检校验链顺序与文案、重新送检轮次、不相容职务分离、结论双命名兼容、
 * 取消留痕、owner 档范围守卫（403）、指标卡/伙伴统计/排名的范围口径。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerSampleCheckServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final Long SUP_A = 9001L;
    private static final Long SUP_B = 9002L;
    private static final String SUPPLIER_ROLES = "[{\"type\":\"supplier\",\"grade\":\"A\",\"status\":\"active\"}]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "送检记录不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该送检记录";

    private final FakeSampleRepository sampleRepo = new FakeSampleRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerSampleCheckServiceImpl service =
            new FePartnerSampleCheckServiceImpl(sampleRepo, partnerRepo);

    // ==================== 送检 ====================

    @Test
    void 送检_自动编号递增_版本1_owner档() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            Long id1 = service.submit(submitCmd());
            Long id2 = service.submit(submitCmd());
            FePartnerSampleCheck s1 = sampleRepo.selectById(id1);
            FePartnerSampleCheck s2 = sampleRepo.selectById(id2);
            assertEquals("SP-2026-0001", s1.getSampleNo());
            assertEquals("SP-2026-0002", s2.getSampleNo(), "countBySampleNo(null) 必须统计全部，否则编号永远同号");
            assertEquals(1, s1.getVersion());
            assertEquals("0", s1.getDelFlag());
            assertEquals("submitted", s1.getStatus());
            assertEquals(1, s1.getRound());
            assertEquals("material", s1.getCategory(), "category 缺省 material");
            assertEquals(LocalDate.now().toString(), s1.getSubmittedAt());
            assertEquals(ME, s1.getOwnerId());
            assertEquals("测试员", s1.getOwnerName());
            assertEquals(MY_DEPT, s1.getDeptId());
            assertEquals("测试部", s1.getDeptName());
            assertEquals("tester", s1.getCreateBy());
        }
    }

    @Test
    void 送检_校验链顺序与文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSampleSubmitCmd empty = new PartnerSampleSubmitCmd();
            assertEquals("送检被拦截：请选择送检伙伴；请填写样品名称；请填写规格型号；送检数量须≥1；请填写工艺说明；请填写送检人",
                    assertThrows(ServiceException.class, () -> service.submit(empty)).getMessage());
            assertEquals("送检信息不能为空",
                    assertThrows(ServiceException.class, () -> service.submit(null)).getMessage());
        }
    }

    @Test
    void 送检_伙伴资格拦截() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "黑名单供应商", "blacklisted", SUPPLIER_ROLES);
            partnerRepo.put(SUP_B, "退出供应商", "exited", SUPPLIER_ROLES);
            partnerRepo.put(9100L, "仅客户角色", "qualified", "[{\"type\":\"customer\"}]");
            String expected = "送检被拦截：该伙伴无供应商角色或已被黑名单/退出，不可送检";
            assertEquals(expected, assertThrows(ServiceException.class, () -> service.submit(submitCmd())).getMessage());
            PartnerSampleSubmitCmd exited = submitCmd();
            exited.setPartnerId(SUP_B);
            assertEquals(expected, assertThrows(ServiceException.class, () -> service.submit(exited)).getMessage());
            PartnerSampleSubmitCmd noRole = submitCmd();
            noRole.setPartnerId(9100L);
            assertEquals(expected, assertThrows(ServiceException.class, () -> service.submit(noRole)).getMessage());
            PartnerSampleSubmitCmd missing = submitCmd();
            missing.setPartnerId(999999L);
            assertEquals(expected, assertThrows(ServiceException.class, () -> service.submit(missing)).getMessage());
        }
    }

    @Test
    void 送检_不查角色状态_frozen供应商仍可送检() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", "[{\"type\":\"supplier\",\"status\":\"frozen\"}]");
            assertNotNull(service.submit(submitCmd()), "忠实 demo canSubmitSample：只看角色类型，不查角色 status");
        }
    }

    @Test
    void 送检_类别非法与数量不足() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            PartnerSampleSubmitCmd badCategory = submitCmd();
            badCategory.setCategory("bogus");
            assertEquals("送检被拦截：样品类别不正确",
                    assertThrows(ServiceException.class, () -> service.submit(badCategory)).getMessage());
            PartnerSampleSubmitCmd badQty = submitCmd();
            badQty.setQuantity(new BigDecimal("0.5"));
            assertEquals("送检被拦截：送检数量须≥1",
                    assertThrows(ServiceException.class, () -> service.submit(badQty)).getMessage());
        }
    }

    @Test
    void 重新送检_轮次加1_留痕prevId() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            Long first = service.submit(submitCmd());
            service.start(startCmd(first, "李四"));
            service.conclude(concludeCmd(first, false, "工艺不达标"));
            PartnerSampleSubmitCmd again = submitCmd();
            again.setPrevId(first);
            Long second = service.submit(again);
            FePartnerSampleCheck e = sampleRepo.selectById(second);
            assertEquals(2, e.getRound());
            assertEquals(first, e.getPrevId());
            assertEquals("SP-2026-0002", e.getSampleNo());
            assertEquals("submitted", e.getStatus());
        }
    }

    @Test
    void 重新送检_拦截链与错误顺序() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            partnerRepo.put(SUP_B, "供应商B", "qualified", SUPPLIER_ROLES);
            PartnerSampleSubmitCmd missingPrev = submitCmd();
            missingPrev.setPrevId(999999L);
            assertEquals("送检被拦截：上一轮送检记录不存在",
                    assertThrows(ServiceException.class, () -> service.submit(missingPrev)).getMessage());

            Long passedId = seed(101L, SUP_A, "passed", 1, LocalDate.now().toString(), ME, MY_DEPT).getId();
            PartnerSampleSubmitCmd prevPassed = submitCmd();
            prevPassed.setPrevId(passedId);
            assertEquals("送检被拦截：仅不合格记录可重新送检",
                    assertThrows(ServiceException.class, () -> service.submit(prevPassed)).getMessage());

            Long otherFailed = seed(102L, SUP_B, "failed", 1, LocalDate.now().toString(), ME, MY_DEPT).getId();
            PartnerSampleSubmitCmd diffPartner = submitCmd();
            diffPartner.setPrevId(otherFailed);
            assertEquals("送检被拦截：重新送检须与原记录同一伙伴",
                    assertThrows(ServiceException.class, () -> service.submit(diffPartner)).getMessage());

            PartnerSampleSubmitCmd joined = submitCmd();
            joined.setName(null);
            joined.setPrevId(999999L);
            assertEquals("送检被拦截：请填写样品名称；上一轮送检记录不存在",
                    assertThrows(ServiceException.class, () -> service.submit(joined)).getMessage(),
                    "错误按 demo 顺序 join：名称在前、prev 在后");
        }
    }

    // ==================== 启动验收 ====================

    @Test
    void 启动验收_成功文案与留痕() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            Long id = service.submit(submitCmd());
            String msg = service.start(startCmd(id, "李四"));
            assertEquals("样品 SP-2026-0001 已进入验证：样品A", msg);
            FePartnerSampleCheck e = sampleRepo.selectById(id);
            assertEquals("testing", e.getStatus());
            assertEquals("李四", e.getInspector());
            assertEquals(LocalDate.now().toString(), e.getStartedAt());
            assertEquals(2, e.getVersion());
        }
    }

    @Test
    void 启动验收_拦截链与不相容职务分离() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            Long id = service.submit(submitCmd());
            assertEquals("启动验收被拦截：请填写验收人",
                    assertThrows(ServiceException.class, () -> service.start(startCmd(id, null))).getMessage());
            assertEquals("启动验收被拦截：验收人不能与送检人相同（不相容职务分离）",
                    assertThrows(ServiceException.class, () -> service.start(startCmd(id, "张三"))).getMessage());
            service.start(startCmd(id, "李四"));
            assertEquals("启动验收被拦截：仅待验收记录可启动验收",
                    assertThrows(ServiceException.class, () -> service.start(startCmd(id, "李四"))).getMessage());
            assertEquals("启动验收被拦截：仅待验收记录可启动验收；验收人不能与送检人相同（不相容职务分离）",
                    assertThrows(ServiceException.class, () -> service.start(startCmd(id, "张三"))).getMessage());
            assertEquals("送检记录 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.start(null)).getMessage());
        }
    }

    // ==================== 出具结论 ====================

    @Test
    void 出具结论_合格文案与留痕() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            Long id = service.submit(submitCmd());
            service.start(startCmd(id, "李四"));
            PartnerSampleConcludeCmd cmd = concludeCmd(id, true, null);
            cmd.setScore(new BigDecimal("90"));
            cmd.setNote(" 备注 ");
            assertEquals("样品 SP-2026-0001 验收合格：样品A", service.conclude(cmd));
            FePartnerSampleCheck e = sampleRepo.selectById(id);
            assertEquals("passed", e.getStatus());
            assertNull(e.getFailReason(), "合格必须清空不合格原因");
            assertEquals(new BigDecimal("90"), e.getScore());
            assertEquals("备注", e.getNote());
            assertEquals("report.pdf", e.getReportUrl());
            assertEquals(LocalDate.now().toString(), e.getConcludedAt());
        }
    }

    @Test
    void 出具结论_双命名兼容_pass优先于result() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            Long id1 = service.submit(submitCmd());
            service.start(startCmd(id1, "李四"));
            PartnerSampleConcludeCmd byResult = concludeCmd(id1, null, null);
            byResult.setResult("passed");
            assertEquals("样品 SP-2026-0001 验收合格：样品A", service.conclude(byResult));

            Long id2 = service.submit(submitCmd());
            service.start(startCmd(id2, "李四"));
            PartnerSampleConcludeCmd conflict = concludeCmd(id2, false, "工艺不达标");
            conflict.setResult("passed");
            assertEquals("样品 SP-2026-0002 验收不合格：工艺不达标（可重新送检）", service.conclude(conflict),
                    "pass(Boolean) 优先于 result");
            assertEquals("failed", sampleRepo.selectById(id2).getStatus());
        }
    }

    @Test
    void 出具结论_校验链顺序() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            Long id = service.submit(submitCmd());
            PartnerSampleConcludeCmd bare = new PartnerSampleConcludeCmd();
            bare.setId(id);
            assertEquals("验收结论被拦截：仅验证中记录可出具结论；请填写验收人；请上传验收报告附件；请填写验收结论",
                    assertThrows(ServiceException.class, () -> service.conclude(bare)).getMessage());

            service.start(startCmd(id, "李四"));
            PartnerSampleConcludeCmd failNoReason = concludeCmd(id, false, null);
            assertEquals("验收结论被拦截：不合格必须填写原因",
                    assertThrows(ServiceException.class, () -> service.conclude(failNoReason)).getMessage());
            PartnerSampleConcludeCmd badScore = concludeCmd(id, true, null);
            badScore.setScore(new BigDecimal("101"));
            assertEquals("验收结论被拦截：评分须在 0–100 之间",
                    assertThrows(ServiceException.class, () -> service.conclude(badScore)).getMessage());
            PartnerSampleConcludeCmd samePerson = concludeCmd(id, true, null);
            samePerson.setInspector("张三");
            assertEquals("验收结论被拦截：验收人不能与送检人相同（不相容职务分离）",
                    assertThrows(ServiceException.class, () -> service.conclude(samePerson)).getMessage());
        }
    }

    // ==================== 取消 ====================

    @Test
    void 取消_成功文案与拦截链() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            Long id = service.submit(submitCmd());
            assertEquals("取消被拦截：请填写操作人；请填写取消原因",
                    assertThrows(ServiceException.class, () -> service.cancel(cancelCmd(id, null, null))).getMessage());
            assertEquals("送检 SP-2026-0001 已取消：计划变更", service.cancel(cancelCmd(id, "王五", "计划变更")));
            FePartnerSampleCheck e = sampleRepo.selectById(id);
            assertEquals("cancelled", e.getStatus());
            assertEquals("王五", e.getCancelOperator());
            assertEquals("计划变更", e.getCancelReason());
            assertEquals(LocalDate.now().toString(), e.getCancelledAt());
            assertEquals("取消被拦截：仅待验收/验证中记录可取消",
                    assertThrows(ServiceException.class, () -> service.cancel(cancelCmd(id, "王五", "再取消"))).getMessage());

            Long testingId = service.submit(submitCmd());
            service.start(startCmd(testingId, "李四"));
            assertEquals("送检 SP-2026-0002 已取消：工艺调整", service.cancel(cancelCmd(testingId, "王五", "工艺调整")),
                    "验证中也可取消");
        }
    }

    @Test
    void 动作_仓储版本冲突翻译成固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            Long id1 = service.submit(submitCmd());
            sampleRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.start(startCmd(id1, "李四"))).getMessage());
            Long id2 = service.submit(submitCmd());
            service.start(startCmd(id2, "李四"));
            sampleRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.conclude(concludeCmd(id2, true, null))).getMessage());
            Long id3 = service.submit(submitCmd());
            sampleRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.cancel(cancelCmd(id3, "王五", "原因"))).getMessage());
        }
    }

    // ==================== 详情与范围守卫 ====================

    @Test
    void 详情_不存在与id空() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("送检记录 id 不能为空", assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
        }
    }

    @Test
    void 详情与动作_越权403_同部门与超管放行() {
        partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
        Long foreignId;
        Long deptMateId;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.submit(submitCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, MY_DEPT)) {
            deptMateId = service.submit(submitCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.start(startCmd(foreignId, "李四"))).getMessage());
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.conclude(concludeCmd(foreignId, true, null))).getMessage());
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.cancel(cancelCmd(foreignId, "王五", "原因"))).getMessage());
            assertNotNull(service.detail(deptMateId), "同部门单据可见（dept 档口径）");
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            assertNotNull(service.detail(foreignId), "超管不受 owner/dept 收敛");
        }
    }

    // ==================== 列表 ====================

    @Test
    void 列表_默认我的_部门档_all降级_显式owner优先() {
        partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
        Long id1;
        Long id2;
        Long id3;
        Long id4;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            id1 = service.submit(submitCmd());
            id2 = service.submit(submitCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            id3 = service.submit(submitCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, MY_DEPT)) {
            id4 = service.submit(submitCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PageResult<FePartnerSampleCheck> mine = service.page(1, 10, null);
            assertEquals(2, mine.getTotal(), "不传 scope 默认 mine");
            FePartnerSampleCheckQuery dept = new FePartnerSampleCheckQuery();
            dept.setScope("dept");
            assertEquals(3, service.page(1, 10, dept).getTotal(), "dept 档含同部门他人单据");
            FePartnerSampleCheckQuery all = new FePartnerSampleCheckQuery();
            all.setScope("all");
            assertEquals(2, service.page(1, 10, all).getTotal(), "非超管 all 降级为 mine");
            FePartnerSampleCheckQuery explicit = new FePartnerSampleCheckQuery();
            explicit.setScope("all");
            explicit.setOwnerId(OTHER);
            PageResult<FePartnerSampleCheck> byOwner = service.page(1, 10, explicit);
            assertEquals(2, byOwner.getTotal(), "显式 owner 优先于口径收敛");
            assertTrue(ids(byOwner).contains(id3) && ids(byOwner).contains(id4));
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerSampleCheckQuery all = new FePartnerSampleCheckQuery();
            all.setScope("all");
            assertEquals(4, service.page(1, 10, all).getTotal(), "超管 all 全量");
        }
    }

    @Test
    void 列表_keyword三字段OR模糊() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.put(SUP_A, "供应商A", "qualified", SUPPLIER_ROLES);
            PartnerSampleSubmitCmd a = submitCmd();
            a.setName("轴承样品");
            a.setSubmittedBy("张三");
            service.submit(a);
            PartnerSampleSubmitCmd b = submitCmd();
            b.setName("齿轮样品");
            b.setSubmittedBy("李四");
            service.submit(b);
            FePartnerSampleCheckQuery byName = new FePartnerSampleCheckQuery();
            byName.setKeyword("齿轮");
            assertEquals(1, service.page(1, 10, byName).getTotal());
            FePartnerSampleCheckQuery bySubmitter = new FePartnerSampleCheckQuery();
            bySubmitter.setKeyword("李四");
            assertEquals(1, service.page(1, 10, bySubmitter).getTotal(), "keyword 命中送检人");
            FePartnerSampleCheckQuery byNo = new FePartnerSampleCheckQuery();
            byNo.setKeyword("SP-2026");
            assertEquals(2, service.page(1, 10, byNo).getTotal(), "keyword 命中单号");
        }
    }

    @Test
    void 列表_默认送检日期倒序_分页上限() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            seed(201L, SUP_A, "submitted", 1, LocalDate.now().minusDays(2).toString(), ME, MY_DEPT);
            seed(202L, SUP_A, "submitted", 1, LocalDate.now().toString(), ME, MY_DEPT);
            PageResult<FePartnerSampleCheck> desc = service.page(1, 10, null);
            assertEquals(List.of(202L, 201L), ids(desc), "默认 submittedAt desc + id asc");
            FePartnerSampleCheckQuery asc = new FePartnerSampleCheckQuery();
            asc.setSort("submittedAt");
            asc.setOrderDirection("asc");
            assertEquals(List.of(201L, 202L), ids(service.page(1, 10, asc)));
            PageResult<FePartnerSampleCheck> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize(), "pageSize 上限 500");
            assertEquals(10, service.page(1, 0, null).getPageSize(), "pageSize 非法回落默认 10");
        }
    }

    // ==================== 派生视图 ====================

    @Test
    void 指标卡_状态计数与超期_范围收敛() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String today = LocalDate.now().toString();
            seed(301L, SUP_A, "submitted", 1, LocalDate.now().minusDays(6).toString(), ME, MY_DEPT);
            seed(302L, SUP_A, "submitted", 1, today, ME, MY_DEPT);
            seed(303L, SUP_A, "testing", 1, today, ME, MY_DEPT);
            FePartnerSampleCheck passed = seed(304L, SUP_A, "passed", 1, today, ME, MY_DEPT);
            passed.setScore(new BigDecimal("80"));
            sampleRepo.update(passed);
            seed(305L, SUP_A, "failed", 1, today, ME, MY_DEPT);
            seed(306L, SUP_A, "cancelled", 1, today, ME, MY_DEPT);
            seed(307L, SUP_B, "submitted", 1, LocalDate.now().minusDays(10).toString(), OTHER, OTHER_DEPT);
            PartnerSampleMetricsDTO dto = service.metrics(null);
            assertEquals(6, dto.getTotal(), "mine 档不含他人单据");
            assertEquals(2, dto.getPending());
            assertEquals(1, dto.getTesting());
            assertEquals(1, dto.getPassed());
            assertEquals(1, dto.getFailed());
            assertEquals(1, dto.getCancelled());
            assertEquals(new BigDecimal("0.5000"), dto.getPassRate());
            assertEquals(1, dto.getPendingOverdue(), "他人超期单据不计入我的指标卡");
        }
    }

    @Test
    void 伙伴统计_全量画像不受scope收敛() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String today = LocalDate.now().toString();
            FePartnerSampleCheck passed = seed(401L, SUP_A, "passed", 1, LocalDate.now().minusDays(2).toString(), ME, MY_DEPT);
            passed.setScore(new BigDecimal("80"));
            sampleRepo.update(passed);
            seed(402L, SUP_A, "failed", 2, LocalDate.now().minusDays(1).toString(), OTHER, OTHER_DEPT);
            seed(403L, SUP_B, "passed", 1, today, ME, MY_DEPT);
            PartnerSampleStatsDTO dto = service.stats(SUP_A);
            assertEquals(2, dto.getTotal(), "准入/档案需要完整画像：含他人归属的样品");
            assertEquals(2, dto.getConcluded());
            assertEquals(new BigDecimal("0.5000"), dto.getPassRate());
            assertEquals(new BigDecimal("80.00"), dto.getAvgScore());
            assertEquals(402L, dto.getLatest().getId(), "latest 取第 2 轮");
            PartnerSampleStatsDTO empty = service.stats(999999L);
            assertEquals(0, empty.getTotal());
            assertNull(empty.getPassRate());
            assertNull(empty.getLatest());
            assertEquals("伙伴 id 不能为空", assertThrows(ServiceException.class, () -> service.stats(null)).getMessage());
        }
    }

    @Test
    void 排名_范围收敛_合格率升序() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            String today = LocalDate.now().toString();
            seed(501L, SUP_A, "failed", 1, today, ME, MY_DEPT);
            seed(502L, SUP_B, "passed", 1, today, ME, MY_DEPT);
            seed(503L, 9100L, "failed", 1, today, OTHER, OTHER_DEPT);
            List<PartnerSampleRankDTO> rows = service.rank(null);
            assertEquals(2, rows.size(), "mine 档不含他人单据的伙伴");
            assertEquals(String.valueOf(SUP_A), rows.get(0).getPartnerId(), "合格率差的在前");
            assertEquals(String.valueOf(SUP_B), rows.get(1).getPartnerId());
            assertEquals(2, service.rank("all").size(), "非超管 all 降级为 mine");
        }
    }

    // ==================== 测试辅助 ====================

    private static MockedStatic<LoginHelper> loginAs(Long userId, Long deptId) {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(userId);
        login.when(LoginHelper::getDeptId).thenReturn(deptId);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }

    private static MockedStatic<LoginHelper> loginAsAdmin() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(true);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("admin");
        login.when(LoginHelper::getNickName).thenReturn("超管");
        login.when(LoginHelper::getDeptName).thenReturn("管理部");
        return login;
    }

    private PartnerSampleSubmitCmd submitCmd() {
        PartnerSampleSubmitCmd cmd = new PartnerSampleSubmitCmd();
        cmd.setPartnerId(SUP_A);
        cmd.setName("样品A");
        cmd.setSpec("SPEC-1");
        cmd.setQuantity(new BigDecimal("2"));
        cmd.setProcessNote("材质/工艺路线/关键参数");
        cmd.setSubmittedBy("张三");
        return cmd;
    }

    private PartnerSampleStartCmd startCmd(Long id, String inspector) {
        PartnerSampleStartCmd cmd = new PartnerSampleStartCmd();
        cmd.setId(id);
        cmd.setInspector(inspector);
        return cmd;
    }

    private PartnerSampleConcludeCmd concludeCmd(Long id, Boolean pass, String failReason) {
        PartnerSampleConcludeCmd cmd = new PartnerSampleConcludeCmd();
        cmd.setId(id);
        cmd.setInspector("李四");
        cmd.setPass(pass);
        cmd.setReportUrl("report.pdf");
        cmd.setFailReason(failReason);
        return cmd;
    }

    private PartnerSampleCancelCmd cancelCmd(Long id, String operator, String reason) {
        PartnerSampleCancelCmd cmd = new PartnerSampleCancelCmd();
        cmd.setId(id);
        cmd.setOperator(operator);
        cmd.setReason(reason);
        return cmd;
    }

    private FePartnerSampleCheck seed(Long id, Long partnerId, String status, int round,
                                      String submittedAt, Long ownerId, Long deptId) {
        FePartnerSampleCheck e = new FePartnerSampleCheck();
        e.setId(id);
        e.setSampleNo("SP-SEED-" + id);
        e.setPartnerId(partnerId);
        e.setName("种子样品");
        e.setCategory("material");
        e.setSpec("S");
        e.setQuantity(BigDecimal.ONE);
        e.setProcessNote("工艺");
        e.setSubmittedBy("张三");
        e.setSubmittedAt(submittedAt);
        e.setRound(round);
        e.setStatus(status);
        e.setVersion(1);
        e.setDelFlag("0");
        e.setOwnerId(ownerId);
        e.setDeptId(deptId);
        sampleRepo.insert(e);
        return e;
    }

    private static List<Long> ids(PageResult<FePartnerSampleCheck> page) {
        List<Long> ids = new ArrayList<>();
        for (FePartnerSampleCheck e : page.getRows()) {
            ids.add(e.getId());
        }
        return ids;
    }

    // ==================== 内存 fake ====================

    private static final class FakeSampleRepository implements FePartnerSampleCheckRepository {
        private final Map<Long, FePartnerSampleCheck> rows = new LinkedHashMap<>();
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerSampleCheck> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                     String sampleNo, Long partnerId, String category, String status,
                                                     String keyword, String sort, String orderDirection) {
            List<FePartnerSampleCheck> alive = new ArrayList<>();
            for (FePartnerSampleCheck o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                if (sampleNo != null && !sampleNo.equals(o.getSampleNo())) {
                    continue;
                }
                if (partnerId != null && !partnerId.equals(o.getPartnerId())) {
                    continue;
                }
                if (category != null && !category.equals(o.getCategory())) {
                    continue;
                }
                if (status != null && !status.equals(o.getStatus())) {
                    continue;
                }
                if (keyword != null && !keyword.isBlank()) {
                    String kw = keyword.trim();
                    if (!contains(o.getSampleNo(), kw) && !contains(o.getName(), kw) && !contains(o.getSubmittedBy(), kw)) {
                        continue;
                    }
                }
                alive.add(copy(o));
            }
            Comparator<FePartnerSampleCheck> byDate = Comparator.comparing(
                    FePartnerSampleCheck::getSubmittedAt, Comparator.nullsLast(Comparator.naturalOrder()));
            if (!"asc".equalsIgnoreCase(orderDirection)) {
                byDate = byDate.reversed();
            }
            alive.sort(byDate.thenComparing(FePartnerSampleCheck::getId, Comparator.nullsLast(Comparator.naturalOrder())));
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public FePartnerSampleCheck selectById(Long id) {
            FePartnerSampleCheck o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public int countBySampleNo(String sampleNo) {
            int c = 0;
            for (FePartnerSampleCheck o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && (sampleNo == null || sampleNo.equals(o.getSampleNo()))) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public List<FePartnerSampleCheck> selectByScope(Long ownerId, Long deptId) {
            List<FePartnerSampleCheck> alive = new ArrayList<>();
            for (FePartnerSampleCheck o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return alive;
        }

        @Override
        public Long insert(FePartnerSampleCheck entity) {
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerSampleCheck entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerSampleCheck stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerSampleCheck next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerSampleCheck o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static boolean contains(String value, String kw) {
            return value != null && value.contains(kw);
        }

        private static FePartnerSampleCheck copy(FePartnerSampleCheck s) {
            FePartnerSampleCheck d = new FePartnerSampleCheck();
            d.setId(s.getId());
            d.setSampleNo(s.getSampleNo());
            d.setPartnerId(s.getPartnerId());
            d.setName(s.getName());
            d.setCategory(s.getCategory());
            d.setSpec(s.getSpec());
            d.setQuantity(s.getQuantity());
            d.setProcessNote(s.getProcessNote());
            d.setSubmittedBy(s.getSubmittedBy());
            d.setSubmittedAt(s.getSubmittedAt());
            d.setRound(s.getRound());
            d.setPrevId(s.getPrevId());
            d.setStatus(s.getStatus());
            d.setInspector(s.getInspector());
            d.setStartedAt(s.getStartedAt());
            d.setConcludedAt(s.getConcludedAt());
            d.setReportUrl(s.getReportUrl());
            d.setFailReason(s.getFailReason());
            d.setScore(s.getScore());
            d.setNote(s.getNote());
            d.setCancelOperator(s.getCancelOperator());
            d.setCancelledAt(s.getCancelledAt());
            d.setCancelReason(s.getCancelReason());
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

    private static final class FakePartnerRepository implements FePartnerRepository {
        private final Map<Long, FePartner> rows = new LinkedHashMap<>();

        void put(Long id, String name, String status, String rolesJson) {
            FePartner p = new FePartner();
            p.setId(id);
            p.setName(name);
            p.setShortName(name);
            p.setStatus(status);
            p.setRoles(rolesJson);
            rows.put(id, p);
        }

        @Override
        public FePartner selectById(Long id) {
            return rows.get(id);
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("样品测试不需要伙伴分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("样品测试不需要新增伙伴");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("样品测试不需要更新伙伴");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("样品测试不需要删除伙伴");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("样品测试不需要信用代码计数");
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("样品测试不需要伙伴范围 id");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("样品测试不需要批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("样品测试不需要按归属查伙伴");
        }
    }
}