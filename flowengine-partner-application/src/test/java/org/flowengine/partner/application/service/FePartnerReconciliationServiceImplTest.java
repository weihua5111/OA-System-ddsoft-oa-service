package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerReconciliationCmd;
import org.flowengine.partner.application.service.impl.FePartnerReconciliationServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReconciliation;
import org.flowengine.partner.domain.query.FePartnerReconciliationQuery;
import org.flowengine.partner.domain.repository.FePartnerReconciliationRepository;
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
 * 对账单应用服务契约口径测试（契约 02 卷 §2.1 通用资源 reconciliation / 附录 A.24）。
 * demo/srm-schema.ts recFields 无必填项（忠实复刻）；recNo 缺省 REC2026+序号、指定查重；
 * status 枚举 draft/sent/confirmed/disputed 缺省 draft；工作流流转由前端 PUT 改 status，
 * 后端不做状态机守卫；部分更新 + version 乐观锁 + owner 档范围守卫。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerReconciliationServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "对账单不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该对账单";

    private final FakeReconciliationRepository repo = new FakeReconciliationRepository();
    private final FePartnerReconciliationServiceImpl service = new FePartnerReconciliationServiceImpl(repo);

    @Test
    void 创建_无必填_缺省draft与编号递增() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id1 = service.create(new PartnerReconciliationCmd());
            Long id2 = service.create(new PartnerReconciliationCmd());
            FePartnerReconciliation e1 = repo.selectById(id1);
            FePartnerReconciliation e2 = repo.selectById(id2);
            assertEquals("REC2026001", e1.getRecNo());
            assertEquals("REC2026002", e2.getRecNo(), "countByRecNo(null) 必须统计全部，否则编号永远同号");
            assertEquals("draft", e1.getStatus(), "缺省 draft");
            assertEquals(BigDecimal.ZERO, e1.getAmount(), "金额缺省 0");
            assertEquals(1, e1.getVersion());
            assertEquals("0", e1.getDelFlag());
            assertEquals(ME, e1.getOwnerId());
            assertEquals("测试员", e1.getOwnerName());
            assertEquals(MY_DEPT, e1.getDeptId());
            assertEquals("测试部", e1.getDeptName());
            assertEquals("对账单信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
        }
    }

    @Test
    void 创建_指定单号查重() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerReconciliationCmd cmd = new PartnerReconciliationCmd();
            cmd.setRecNo("REC-X");
            service.create(cmd);
            assertEquals("对账单号 REC-X 已存在",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        }
    }

    @Test
    void 创建_负金额与状态枚举() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerReconciliationCmd neg = new PartnerReconciliationCmd();
            neg.setAmount(new BigDecimal("-1"));
            assertEquals("对账金额不能为负", assertThrows(ServiceException.class, () -> service.create(neg)).getMessage());
            PartnerReconciliationCmd badStatus = new PartnerReconciliationCmd();
            badStatus.setStatus("bogus");
            assertEquals("对账单状态取值非法：bogus",
                    assertThrows(ServiceException.class, () -> service.create(badStatus)).getMessage());
            PartnerReconciliationCmd sent = new PartnerReconciliationCmd();
            sent.setStatus("sent");
            sent.setAmount(new BigDecimal("12.5"));
            Long id = service.create(sent);
            assertEquals("sent", repo.selectById(id).getStatus());
            assertEquals(new BigDecimal("12.5"), repo.selectById(id).getAmount());
        }
    }

    @Test
    void 修改_改号查重_同值不查重_流转无状态机守卫() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerReconciliationCmd a = new PartnerReconciliationCmd();
            a.setRecNo("REC-X");
            Long idA = service.create(a);
            PartnerReconciliationCmd b = new PartnerReconciliationCmd();
            b.setRecNo("REC-Y");
            service.create(b);

            PartnerReconciliationCmd dup = new PartnerReconciliationCmd();
            dup.setId(idA);
            dup.setVersion(1);
            dup.setRecNo("REC-Y");
            assertEquals("对账单号 REC-Y 已存在", assertThrows(ServiceException.class, () -> service.update(dup)).getMessage());

            PartnerReconciliationCmd same = new PartnerReconciliationCmd();
            same.setId(idA);
            same.setVersion(1);
            same.setRecNo("REC-X");
            service.update(same);
            assertEquals("REC-X", repo.selectById(idA).getRecNo(), "改号与现值相同不查重");

            // recWf：sent→confirmed/disputed；后端不做状态机守卫，回退也放行（忠实 demo）
            assertEquals("sent", transit(idA, 2, "sent"));
            assertEquals("confirmed", transit(idA, 3, "confirmed"));
            assertEquals("draft", transit(idA, 4, "draft"));
            PartnerReconciliationCmd badStatus = new PartnerReconciliationCmd();
            badStatus.setId(idA);
            badStatus.setVersion(5);
            badStatus.setStatus("bogus");
            assertEquals("对账单状态取值非法：bogus",
                    assertThrows(ServiceException.class, () -> service.update(badStatus)).getMessage());
        }
    }

    @Test
    void 修改_部分更新与版本冲突() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerReconciliationCmd cmd = new PartnerReconciliationCmd();
            cmd.setSupplier("供应商A");
            cmd.setAmount(new BigDecimal("10"));
            Long id = service.create(cmd);

            PartnerReconciliationCmd partial = new PartnerReconciliationCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setPeriod("2026-10");
            service.update(partial);
            FePartnerReconciliation e = repo.selectById(id);
            assertEquals("2026-10", e.getPeriod());
            assertEquals(new BigDecimal("10"), e.getAmount(), "null 字段不改");
            assertEquals("供应商A", e.getSupplier());
            assertEquals(2, e.getVersion());

            PartnerReconciliationCmd noVersion = new PartnerReconciliationCmd();
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
            PartnerReconciliationCmd negAmount = new PartnerReconciliationCmd();
            negAmount.setId(id);
            negAmount.setVersion(2);
            negAmount.setAmount(new BigDecimal("-0.01"));
            assertEquals("对账金额不能为负", assertThrows(ServiceException.class, () -> service.update(negAmount)).getMessage());

            repo.failNextUpdate = true;
            PartnerReconciliationCmd conflict = new PartnerReconciliationCmd();
            conflict.setId(id);
            conflict.setVersion(2);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(conflict)).getMessage());
            assertEquals("对账单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
        }
    }

    @Test
    void 列表_状态校验与范围口径() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(new PartnerReconciliationCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(new PartnerReconciliationCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, MY_DEPT)) {
            service.create(new PartnerReconciliationCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            FePartnerReconciliationQuery badStatus = new FePartnerReconciliationQuery();
            badStatus.setStatus("bogus");
            assertEquals("对账单状态取值非法：bogus",
                    assertThrows(ServiceException.class, () -> service.page(1, 10, badStatus)).getMessage());
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerReconciliationQuery dept = new FePartnerReconciliationQuery();
            dept.setScope("dept");
            assertEquals(2, service.page(1, 10, dept).getTotal());
            FePartnerReconciliationQuery all = new FePartnerReconciliationQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级");
            PageResult<FePartnerReconciliation> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerReconciliationQuery all = new FePartnerReconciliationQuery();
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
            mineId = service.create(new PartnerReconciliationCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(new PartnerReconciliationCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, MY_DEPT)) {
            deptMateId = service.create(new PartnerReconciliationCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("对账单 id 不能为空", assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());
            assertNotNull(service.detail(deptMateId), "同部门可见");
            assertEquals("请选择要删除的对账单",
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
        PartnerReconciliationCmd cmd = new PartnerReconciliationCmd();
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

    private static final class FakeReconciliationRepository implements FePartnerReconciliationRepository {
        private final Map<Long, FePartnerReconciliation> rows = new LinkedHashMap<>();
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerReconciliation> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                        String recNo, String supplier, String period, String status,
                                                        String sort, String orderDirection) {
            List<FePartnerReconciliation> alive = new ArrayList<>();
            for (FePartnerReconciliation o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                if (recNo != null && !recNo.equals(o.getRecNo())) {
                    continue;
                }
                if (supplier != null && !supplier.equals(o.getSupplier())) {
                    continue;
                }
                if (period != null && !period.equals(o.getPeriod())) {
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
        public List<FePartnerReconciliation> selectBySupplier(String supplier) {
            if (supplier == null || supplier.isBlank()) {
                return List.of();
            }
            List<FePartnerReconciliation> result = new ArrayList<>();
            for (FePartnerReconciliation o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && supplier.equals(o.getSupplier())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public FePartnerReconciliation selectById(Long id) {
            FePartnerReconciliation o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public int countByRecNo(String recNo) {
            int c = 0;
            for (FePartnerReconciliation o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && (recNo == null || recNo.equals(o.getRecNo()))) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public Long insert(FePartnerReconciliation entity) {
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerReconciliation entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerReconciliation stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerReconciliation next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerReconciliation o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerReconciliation copy(FePartnerReconciliation s) {
            FePartnerReconciliation d = new FePartnerReconciliation();
            d.setId(s.getId());
            d.setRecNo(s.getRecNo());
            d.setSupplier(s.getSupplier());
            d.setPeriod(s.getPeriod());
            d.setAmount(s.getAmount());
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