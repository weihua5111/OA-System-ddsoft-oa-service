package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerReturnOrderCmd;
import org.flowengine.partner.application.service.impl.FePartnerReturnOrderServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReturnOrder;
import org.flowengine.partner.domain.query.FePartnerReturnOrderQuery;
import org.flowengine.partner.domain.repository.FePartnerReturnOrderRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;

/**
 * 采购退货单应用服务契约口径测试（契约 02 卷 §2.1 通用资源 returnOrder / 附录 A.28）。
 * demo/srm-schema.ts retFields 无必填项（忠实复刻）；retNo 缺省 RET2026+序号、指定查重；
 * amount 不能为负；status 枚举 apply/approved/refunded 缺省 apply；
 * 流转无状态机守卫；部分更新 + version 乐观锁 + owner 档范围守卫。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerReturnOrderServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "退货单不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该退货单";

    private final FakeReturnOrderRepository repo = new FakeReturnOrderRepository();
    private final FePartnerReturnOrderServiceImpl service = new FePartnerReturnOrderServiceImpl(repo);

    @Test
    void 创建_无必填_缺省apply与编号递增() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id1 = service.create(new PartnerReturnOrderCmd());
            Long id2 = service.create(new PartnerReturnOrderCmd());
            FePartnerReturnOrder e1 = repo.selectById(id1);
            FePartnerReturnOrder e2 = repo.selectById(id2);
            assertEquals("RET2026001", e1.getRetNo());
            assertEquals("RET2026002", e2.getRetNo(), "countByRetNo(null) 必须统计全部，否则编号永远同号");
            assertEquals("apply", e1.getStatus(), "缺省 apply");
            assertEquals(BigDecimal.ZERO, e1.getAmount(), "金额缺省 0");
            assertEquals(1, e1.getVersion());
            assertEquals("0", e1.getDelFlag());
            assertEquals(ME, e1.getOwnerId());
            assertEquals("测试员", e1.getOwnerName());
            assertEquals(MY_DEPT, e1.getDeptId());
            assertEquals("测试部", e1.getDeptName());
            assertEquals("退货单信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
        }
    }

    @Test
    void 创建_指定单号查重_负金额与状态枚举() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerReturnOrderCmd fixed = new PartnerReturnOrderCmd();
            fixed.setRetNo("RET-X");
            service.create(fixed);
            assertEquals("退货单号 RET-X 已存在",
                    assertThrows(ServiceException.class, () -> service.create(fixed)).getMessage());
            PartnerReturnOrderCmd neg = new PartnerReturnOrderCmd();
            neg.setAmount(new BigDecimal("-1"));
            assertEquals("退货金额不能为负", assertThrows(ServiceException.class, () -> service.create(neg)).getMessage());
            PartnerReturnOrderCmd badStatus = new PartnerReturnOrderCmd();
            badStatus.setStatus("bogus");
            assertEquals("退货单状态取值非法：bogus",
                    assertThrows(ServiceException.class, () -> service.create(badStatus)).getMessage());
            PartnerReturnOrderCmd approved = new PartnerReturnOrderCmd();
            approved.setStatus("approved");
            approved.setAmount(new BigDecimal("3.2"));
            approved.setPoNo("PO-1");
            approved.setSupplier("供应商A");
            Long id = service.create(approved);
            FePartnerReturnOrder e = repo.selectById(id);
            assertEquals("approved", e.getStatus());
            assertEquals(new BigDecimal("3.2"), e.getAmount());
            assertEquals("PO-1", e.getPoNo());
        }
    }

    @Test
    void 修改_改号查重_流转无守卫与版本冲突() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerReturnOrderCmd a = new PartnerReturnOrderCmd();
            a.setRetNo("RET-X");
            Long idA = service.create(a);
            PartnerReturnOrderCmd b = new PartnerReturnOrderCmd();
            b.setRetNo("RET-Y");
            service.create(b);

            PartnerReturnOrderCmd dup = new PartnerReturnOrderCmd();
            dup.setId(idA);
            dup.setVersion(1);
            dup.setRetNo("RET-Y");
            assertEquals("退货单号 RET-Y 已存在", assertThrows(ServiceException.class, () -> service.update(dup)).getMessage());
            PartnerReturnOrderCmd same = new PartnerReturnOrderCmd();
            same.setId(idA);
            same.setVersion(1);
            same.setRetNo("RET-X");
            service.update(same);
            assertEquals("RET-X", repo.selectById(idA).getRetNo(), "改号与现值相同不查重");

            // retWf：apply→approved→refunded；后端不做状态机守卫，回退也放行（忠实 demo）
            assertEquals("approved", transit(idA, 2, "approved"));
            assertEquals("refunded", transit(idA, 3, "refunded"));
            assertEquals("apply", transit(idA, 4, "apply"));

            PartnerReturnOrderCmd partial = new PartnerReturnOrderCmd();
            partial.setId(idA);
            partial.setVersion(5);
            partial.setReason("质量问题");
            service.update(partial);
            FePartnerReturnOrder e = repo.selectById(idA);
            assertEquals("质量问题", e.getReason());
            assertEquals(BigDecimal.ZERO, e.getAmount(), "null 字段不改");
            assertEquals(6, e.getVersion());

            PartnerReturnOrderCmd noVersion = new PartnerReturnOrderCmd();
            noVersion.setId(idA);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
            PartnerReturnOrderCmd negAmount = new PartnerReturnOrderCmd();
            negAmount.setId(idA);
            negAmount.setVersion(6);
            negAmount.setAmount(new BigDecimal("-0.01"));
            assertEquals("退货金额不能为负", assertThrows(ServiceException.class, () -> service.update(negAmount)).getMessage());

            repo.failNextUpdate = true;
            PartnerReturnOrderCmd conflict = new PartnerReturnOrderCmd();
            conflict.setId(idA);
            conflict.setVersion(6);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(conflict)).getMessage());
            assertEquals("退货单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
        }
    }

    @Test
    void 列表_状态校验与范围口径() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(new PartnerReturnOrderCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(new PartnerReturnOrderCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, MY_DEPT)) {
            service.create(new PartnerReturnOrderCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            FePartnerReturnOrderQuery badStatus = new FePartnerReturnOrderQuery();
            badStatus.setStatus("bogus");
            assertEquals("退货单状态取值非法：bogus",
                    assertThrows(ServiceException.class, () -> service.page(1, 10, badStatus)).getMessage());
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerReturnOrderQuery dept = new FePartnerReturnOrderQuery();
            dept.setScope("dept");
            assertEquals(2, service.page(1, 10, dept).getTotal());
            FePartnerReturnOrderQuery all = new FePartnerReturnOrderQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级");
            PageResult<FePartnerReturnOrder> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerReturnOrderQuery all = new FePartnerReturnOrderQuery();
            all.setScope("all");
            assertEquals(3, service.page(1, 10, all).getTotal());
        }
    }

    @Test
    void 删除与详情_范围守卫() {
        Long mineId;
        Long foreignId;
        Long deptMateId;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mineId = service.create(new PartnerReturnOrderCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(new PartnerReturnOrderCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, MY_DEPT)) {
            deptMateId = service.create(new PartnerReturnOrderCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("退货单 id 不能为空", assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());
            assertNotNull(service.detail(deptMateId), "同部门可见");
            assertEquals("请选择要删除的退货单",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(foreignId))).getMessage());
            service.remove(List.of(mineId));
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(mineId)).getMessage());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            assertNotNull(service.detail(foreignId), "超管放行");
        }
    }

    // ==================== 测试辅助 ====================

    private String transit(Long id, int version, String status) {
        PartnerReturnOrderCmd cmd = new PartnerReturnOrderCmd();
        cmd.setId(id);
        cmd.setVersion(version);
        cmd.setStatus(status);
        service.update(cmd);
        return repo.selectById(id).getStatus();
    }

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

    // ==================== 内存 fake ====================

    private static final class FakeReturnOrderRepository implements FePartnerReturnOrderRepository {
        private final Map<Long, FePartnerReturnOrder> rows = new LinkedHashMap<>();
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerReturnOrder> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                     String retNo, String poNo, String supplier, String status,
                                                     String sort, String orderDirection) {
            List<FePartnerReturnOrder> alive = new ArrayList<>();
            for (FePartnerReturnOrder o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                if (retNo != null && !retNo.equals(o.getRetNo())) {
                    continue;
                }
                if (poNo != null && !poNo.equals(o.getPoNo())) {
                    continue;
                }
                if (supplier != null && !supplier.equals(o.getSupplier())) {
                    continue;
                }
                if (status != null && !status.equals(o.getStatus())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public FePartnerReturnOrder selectById(Long id) {
            FePartnerReturnOrder o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public int countByRetNo(String retNo) {
            int c = 0;
            for (FePartnerReturnOrder o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && (retNo == null || retNo.equals(o.getRetNo()))) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public Long insert(FePartnerReturnOrder entity) {
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerReturnOrder entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerReturnOrder stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerReturnOrder next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerReturnOrder o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerReturnOrder copy(FePartnerReturnOrder s) {
            FePartnerReturnOrder d = new FePartnerReturnOrder();
            d.setId(s.getId());
            d.setRetNo(s.getRetNo());
            d.setPoNo(s.getPoNo());
            d.setSupplier(s.getSupplier());
            d.setReason(s.getReason());
            d.setAmount(s.getAmount());
            d.setType(s.getType());
            d.setStatus(s.getStatus());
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