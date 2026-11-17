package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerPriceProtectionCmd;
import org.flowengine.partner.application.cmd.PartnerProtectionSettleCmd;
import org.flowengine.partner.application.service.impl.FePartnerPriceProtectionServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceProtection;
import org.flowengine.partner.domain.query.FePartnerPriceProtectionQuery;
import org.flowengine.partner.domain.repository.FePartnerPriceProtectionRepository;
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
 * 价格保护申请应用服务契约口径测试（契约 04 卷 §4.3 priceProtection，owner 档）。
 * 钉住必填守卫序与日期/库存范围/数量校验、diffAmount 自动计算（orig-new）×stockQty scale4、
 * status=submitted/applicant/applyTime 落值、settle 审批守卫序与 settled 幂等、越权 403。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPriceProtectionServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "价格保护申请不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该价格保护申请";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerPriceProtectionServiceImpl service = new FePartnerPriceProtectionServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("价格保护申请信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerPriceProtectionCmd())).getMessage());
            PartnerPriceProtectionCmd cmd = fullCmd();
            cmd.setPeriod(null);
            assertEquals("期间为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPeriod("2026-11");
            cmd.setSku(null);
            assertEquals("SKU 为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setSku("SKU-A");
            cmd.setProduct(null);
            assertEquals("产品名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setProduct("产品 A");
            cmd.setProtectFrom(null);
            assertEquals("请填写保护期开始日期",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setProtectFrom("2026-11-01");
            cmd.setProtectTo(null);
            assertEquals("请填写保护期结束日期",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setProtectTo("2026-11-30");
            cmd.setStockScope(null);
            assertEquals("请选择适用库存范围",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setStockScope("unknown");
            assertEquals("适用库存范围不正确，应为 batch/sku/channel",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setStockScope("sku");
            cmd.setStockQty(0);
            assertEquals("库存数量必须大于 0",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setStockQty(null);
            assertEquals("库存数量必须大于 0",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setStockQty(100);
            cmd.setReason(null);
            assertEquals("申请原因为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setReason("官方调价");
            cmd.setSettleType("unknown");
            assertEquals("兑付方式不正确，应为 deduct/cash",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setSettleType(null);
            cmd.setProtectFrom("2026/11/01");
            assertTrue(assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage()
                    .endsWith("格式不正确，应为 yyyy-MM-dd"));

            cmd.setProtectFrom("2026-11-01");
            Long id = service.create(cmd);
            FePartnerPriceProtection e = repo.selectById(id);
            assertEquals("submitted", e.getStatus(), "新建即 submitted");
            assertEquals("deduct", e.getSettleType(), "settleType 缺省 deduct");
            assertEquals("测试员", e.getApplicant(), "applicant 落登录人昵称");
            assertEquals(LocalDate.now().toString(), e.getApplyTime(), "applyTime 落今天");
            assertEquals(0, new BigDecimal("10").compareTo(e.getOrigPrice()));
            assertEquals(0, new BigDecimal("8").compareTo(e.getNewPrice()));
            // diffAmount = (10 - 8) × 100 = 200.0000
            assertEquals(0, new BigDecimal("200.0000").compareTo(e.getDiffAmount()), "diffAmount 自动计算 scale4");
            assertEquals(ME, e.getOwnerId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
        }
    }

    @Test
    void 新建_diffAmount显式传入不重算() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            PartnerPriceProtectionCmd cmd = fullCmd();
            cmd.setDiffAmount(new BigDecimal("150"));
            Long id = service.create(cmd);
            assertEquals(0, new BigDecimal("150").compareTo(repo.selectById(id).getDiffAmount()),
                    "显式 diffAmount 优先");
        }
    }

    @Test
    void 审批_守卫序与settled幂等() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.settle(999999L, settleCmd("approved", "同意"))).getMessage());
            Long id = service.create(fullCmd());
            assertEquals("审批信息不能为空",
                    assertThrows(ServiceException.class, () -> service.settle(id, null)).getMessage());
            assertEquals("审批状态为必填项",
                    assertThrows(ServiceException.class, () -> service.settle(id, settleCmd(" ", null))).getMessage());
            assertEquals("审批状态不正确，应为 approved/rejected/settled",
                    assertThrows(ServiceException.class, () -> service.settle(id, settleCmd("unknown", null))).getMessage());

            service.settle(id, settleCmd("approved", "同意保护"));
            FePartnerPriceProtection approved = repo.selectById(id);
            assertEquals("approved", approved.getStatus());
            assertEquals("同意保护", approved.getOpinion());

            service.settle(id, settleCmd("settled", null));
            FePartnerPriceProtection settled = repo.selectById(id);
            assertEquals("settled", settled.getStatus());
            assertEquals("同意保护", settled.getOpinion(), "opinion 未传保持原值");

            assertEquals("该价格保护申请已结算，不能重复操作",
                    assertThrows(ServiceException.class, () -> service.settle(id, settleCmd("approved", null))).getMessage());

            // rejected 分支
            Long id2 = service.create(fullCmd());
            service.settle(id2, settleCmd("rejected", "不符合条件"));
            assertEquals("rejected", repo.selectById(id2).getStatus());

            // 越权审批 403
            Long otherId = seedOther();
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.settle(otherId, settleCmd("approved", null)));
            assertEquals(FORBIDDEN, ex.getMessage());
            assertEquals(Integer.valueOf(403), ex.getCode());
        }
    }

    @Test
    void 修改删除_部分更新与越权守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(fullCmd());
            PartnerPriceProtectionCmd partial = new PartnerPriceProtectionCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setReason("补充说明");
            service.update(partial);
            FePartnerPriceProtection after = repo.selectById(id);
            assertEquals("补充说明", after.getReason());
            assertEquals("submitted", after.getStatus(), "通用 update 不改审批状态");
            assertEquals(2, after.getVersion());

            PartnerPriceProtectionCmd wrongVersion = new PartnerPriceProtectionCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            assertEquals("价格保护申请 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的价格保护申请",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long otherId = seedOther();
            ServiceException detailEx = assertThrows(ServiceException.class, () -> service.detail(otherId));
            assertEquals(FORBIDDEN, detailEx.getMessage());
            assertEquals(Integer.valueOf(403), detailEx.getCode());
            assertNotNull(repo.selectById(otherId));

            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
    }

    @Test
    void 分页_三档收敛与降级() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(fullCmd());
            seedOther();
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerPriceProtectionQuery allQuery = new FePartnerPriceProtectionQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerPriceProtection> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerPriceProtectionQuery allQuery = new FePartnerPriceProtectionQuery();
            allQuery.setScope("all");
            assertEquals(2, service.page(1, 10, allQuery).getTotal(), "超管 all 不收敛");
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

    private static PartnerPriceProtectionCmd fullCmd() {
        PartnerPriceProtectionCmd cmd = new PartnerPriceProtectionCmd();
        cmd.setPartnerId(101L);
        cmd.setPeriod("2026-11");
        cmd.setSku("SKU-A");
        cmd.setProduct("产品 A");
        cmd.setOrigPrice(new BigDecimal("10"));
        cmd.setNewPrice(new BigDecimal("8"));
        cmd.setStockQty(100);
        cmd.setProtectFrom("2026-11-01");
        cmd.setProtectTo("2026-11-30");
        cmd.setStockScope("sku");
        cmd.setReason("官方调价");
        return cmd;
    }

    private static PartnerProtectionSettleCmd settleCmd(String status, String opinion) {
        PartnerProtectionSettleCmd cmd = new PartnerProtectionSettleCmd();
        cmd.setStatus(status);
        cmd.setOpinion(opinion);
        return cmd;
    }

    private Long seedOther() {
        FePartnerPriceProtection e = new FePartnerPriceProtection();
        e.setPartnerId(102L);
        e.setPeriod("2026-11");
        e.setSku("SKU-B");
        e.setProduct("产品 B");
        e.setOrigPrice(BigDecimal.ZERO);
        e.setNewPrice(BigDecimal.ZERO);
        e.setStockQty(1);
        e.setDiffAmount(BigDecimal.ZERO);
        e.setProtectFrom("2026-11-01");
        e.setProtectTo("2026-11-30");
        e.setStockScope("sku");
        e.setReason("他人申请");
        e.setStatus("submitted");
        e.setSettleType("deduct");
        e.setOwnerId(OTHER);
        e.setOwnerName("其他人");
        e.setDeptId(OTHER_DEPT);
        e.setDeptName("其他部");
        e.setVersion(1);
        e.setDelFlag("0");
        return repo.insert(e);
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    private static final class FakeRepository implements FePartnerPriceProtectionRepository {
        private final Map<Long, FePartnerPriceProtection> rows = new LinkedHashMap<>();
        private long idSeq = 2100L;
        boolean failNextUpdate;

        private List<FePartnerPriceProtection> alive() {
            List<FePartnerPriceProtection> result = new ArrayList<>();
            for (FePartnerPriceProtection o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerPriceProtection> selectPage(int pageNum, int pageSize, FePartnerPriceProtectionQuery query) {
            List<FePartnerPriceProtection> visible = new ArrayList<>();
            for (FePartnerPriceProtection o : alive()) {
                if (query.getOwnerId() != null && !Objects.equals(o.getOwnerId(), query.getOwnerId())) {
                    continue;
                }
                if (query.getDeptId() != null && !Objects.equals(o.getDeptId(), query.getDeptId())) {
                    continue;
                }
                visible.add(o);
            }
            return slice(visible, pageNum, pageSize);
        }

        @Override
        public FePartnerPriceProtection selectById(Long id) {
            FePartnerPriceProtection o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerPriceProtection> selectAll() {
            return alive();
        }

        @Override
        public Long insert(FePartnerPriceProtection entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPriceProtection entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPriceProtection stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerPriceProtection next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerPriceProtection o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerPriceProtection copy(FePartnerPriceProtection s) {
            FePartnerPriceProtection d = new FePartnerPriceProtection();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setPeriod(s.getPeriod());
            d.setSku(s.getSku());
            d.setProduct(s.getProduct());
            d.setOrigPrice(s.getOrigPrice());
            d.setNewPrice(s.getNewPrice());
            d.setStockQty(s.getStockQty());
            d.setDiffAmount(s.getDiffAmount());
            d.setProtectFrom(s.getProtectFrom());
            d.setProtectTo(s.getProtectTo());
            d.setStockScope(s.getStockScope());
            d.setReason(s.getReason());
            d.setStatus(s.getStatus());
            d.setSettleType(s.getSettleType());
            d.setApplicant(s.getApplicant());
            d.setApplyTime(s.getApplyTime());
            d.setOpinion(s.getOpinion());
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
}