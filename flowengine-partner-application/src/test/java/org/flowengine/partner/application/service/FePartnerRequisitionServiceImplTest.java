package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerRequisitionCmd;
import org.flowengine.partner.application.service.impl.FePartnerRequisitionServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRequisition;
import org.flowengine.partner.domain.query.FePartnerRequisitionQuery;
import org.flowengine.partner.domain.repository.FePartnerRequisitionRepository;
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
 * 请购单应用服务契约口径测试（契约 02 卷 §2.1 通用资源 requisition / 附录 A.27）。
 * 必填口径=demo/srm-schema.ts reqFields required（「{label}为必填项」）；
 * reqNo 缺省 REQ2026+序号、指定查重；qty/budget 不能为负；预算万元；
 * status 枚举 draft/approved/sourced 缺省 draft；流转无状态机守卫；
 * 部分更新 + version 乐观锁 + owner 档范围守卫。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerRequisitionServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "请购单不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该请购单";

    private final FakeRequisitionRepository repo = new FakeRequisitionRepository();
    private final FePartnerRequisitionServiceImpl service = new FePartnerRequisitionServiceImpl(repo);

    @Test
    void 创建_必填链文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("请购单信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            PartnerRequisitionCmd noDept = cmd();
            noDept.setDept(" ");
            assertEquals("需求部门为必填项", assertThrows(ServiceException.class, () -> service.create(noDept)).getMessage());
            PartnerRequisitionCmd noMaterial = cmd();
            noMaterial.setMaterial(null);
            assertEquals("物料/服务为必填项", assertThrows(ServiceException.class, () -> service.create(noMaterial)).getMessage());
            PartnerRequisitionCmd noQty = cmd();
            noQty.setQty(null);
            assertEquals("数量为必填项", assertThrows(ServiceException.class, () -> service.create(noQty)).getMessage());
            PartnerRequisitionCmd noBudget = cmd();
            noBudget.setBudget(null);
            assertEquals("预算为必填项", assertThrows(ServiceException.class, () -> service.create(noBudget)).getMessage());
            PartnerRequisitionCmd noDate = cmd();
            noDate.setNeedDate(null);
            assertEquals("需求日期为必填项", assertThrows(ServiceException.class, () -> service.create(noDate)).getMessage());
        }
    }

    @Test
    void 创建_编号递增_缺省draft_owner档() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id1 = service.create(cmd());
            Long id2 = service.create(cmd());
            FePartnerRequisition e1 = repo.selectById(id1);
            FePartnerRequisition e2 = repo.selectById(id2);
            assertEquals("REQ2026001", e1.getReqNo());
            assertEquals("REQ2026002", e2.getReqNo(), "countByReqNo(null) 必须统计全部，否则编号永远同号");
            assertEquals("draft", e1.getStatus(), "缺省 draft");
            assertEquals(1, e1.getVersion());
            assertEquals("0", e1.getDelFlag());
            assertEquals(ME, e1.getOwnerId());
            assertEquals("测试员", e1.getOwnerName());
            assertEquals(MY_DEPT, e1.getDeptId());
            assertEquals("测试部", e1.getDeptName());
            assertEquals("tester", e1.getCreateBy());
        }
    }

    @Test
    void 创建_指定单号查重_负数与状态枚举() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerRequisitionCmd fixed = cmd();
            fixed.setReqNo("REQ-X");
            service.create(fixed);
            assertEquals("需求单号 REQ-X 已存在",
                    assertThrows(ServiceException.class, () -> service.create(fixed)).getMessage());
            PartnerRequisitionCmd negQty = cmd();
            negQty.setQty(new BigDecimal("-1"));
            assertEquals("数量不能为负", assertThrows(ServiceException.class, () -> service.create(negQty)).getMessage());
            PartnerRequisitionCmd negBudget = cmd();
            negBudget.setBudget(new BigDecimal("-0.01"));
            assertEquals("预算不能为负", assertThrows(ServiceException.class, () -> service.create(negBudget)).getMessage());
            PartnerRequisitionCmd badStatus = cmd();
            badStatus.setStatus("bogus");
            assertEquals("请购单状态取值非法：bogus",
                    assertThrows(ServiceException.class, () -> service.create(badStatus)).getMessage());
            PartnerRequisitionCmd approved = cmd();
            approved.setStatus("approved");
            assertEquals("approved", repo.selectById(service.create(approved)).getStatus());
        }
    }

    @Test
    void 修改_流转无守卫_部分更新与版本冲突() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(cmd());
            // reqWf：draft→approved→sourced；后端不做状态机守卫，回退也放行（忠实 demo）
            assertEquals("approved", transit(id, 1, "approved"));
            assertEquals("sourced", transit(id, 2, "sourced"));
            assertEquals("draft", transit(id, 3, "draft"));

            PartnerRequisitionCmd partial = new PartnerRequisitionCmd();
            partial.setId(id);
            partial.setVersion(4);
            partial.setQty(new BigDecimal("20"));
            partial.setNeedDate("");
            service.update(partial);
            FePartnerRequisition e = repo.selectById(id);
            assertEquals(new BigDecimal("20"), e.getQty());
            assertEquals("2026-12-01", e.getNeedDate(), "空串 needDate 不改（isNotBlank 口径）");
            assertEquals("采购部", e.getDept(), "null 字段不改");
            assertEquals(5, e.getVersion());

            PartnerRequisitionCmd blankDept = new PartnerRequisitionCmd();
            blankDept.setId(id);
            blankDept.setVersion(5);
            blankDept.setDept("");
            assertEquals("需求部门为必填项", assertThrows(ServiceException.class, () -> service.update(blankDept)).getMessage());
            PartnerRequisitionCmd noVersion = new PartnerRequisitionCmd();
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
            PartnerRequisitionCmd stale = new PartnerRequisitionCmd();
            stale.setId(id);
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());

            repo.failNextUpdate = true;
            PartnerRequisitionCmd conflict = new PartnerRequisitionCmd();
            conflict.setId(id);
            conflict.setVersion(5);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(conflict)).getMessage());
            assertEquals("请购单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
        }
    }

    @Test
    void 修改_改号查重_同值不查重() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerRequisitionCmd a = cmd();
            a.setReqNo("REQ-X");
            Long idA = service.create(a);
            PartnerRequisitionCmd b = cmd();
            b.setReqNo("REQ-Y");
            service.create(b);
            PartnerRequisitionCmd dup = new PartnerRequisitionCmd();
            dup.setId(idA);
            dup.setVersion(1);
            dup.setReqNo("REQ-Y");
            assertEquals("需求单号 REQ-Y 已存在", assertThrows(ServiceException.class, () -> service.update(dup)).getMessage());
            PartnerRequisitionCmd same = new PartnerRequisitionCmd();
            same.setId(idA);
            same.setVersion(1);
            same.setReqNo("REQ-X");
            service.update(same);
            assertEquals("REQ-X", repo.selectById(idA).getReqNo());
        }
    }

    @Test
    void 列表_状态校验与范围口径() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(cmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(cmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, MY_DEPT)) {
            service.create(cmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            FePartnerRequisitionQuery badStatus = new FePartnerRequisitionQuery();
            badStatus.setStatus("bogus");
            assertEquals("请购单状态取值非法：bogus",
                    assertThrows(ServiceException.class, () -> service.page(1, 10, badStatus)).getMessage());
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerRequisitionQuery dept = new FePartnerRequisitionQuery();
            dept.setScope("dept");
            assertEquals(2, service.page(1, 10, dept).getTotal());
            FePartnerRequisitionQuery all = new FePartnerRequisitionQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级");
            PageResult<FePartnerRequisition> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerRequisitionQuery all = new FePartnerRequisitionQuery();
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
            mineId = service.create(cmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(cmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, MY_DEPT)) {
            deptMateId = service.create(cmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请购单 id 不能为空", assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());
            assertNotNull(service.detail(deptMateId), "同部门可见");
            assertEquals("请选择要删除的请购单",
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
        PartnerRequisitionCmd cmd = new PartnerRequisitionCmd();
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

    private PartnerRequisitionCmd cmd() {
        PartnerRequisitionCmd cmd = new PartnerRequisitionCmd();
        cmd.setDept("采购部");
        cmd.setMaterial("轴承");
        cmd.setQty(new BigDecimal("10"));
        cmd.setBudget(new BigDecimal("5"));
        cmd.setNeedDate("2026-12-01");
        return cmd;
    }

    // ==================== 内存 fake ====================

    private static final class FakeRequisitionRepository implements FePartnerRequisitionRepository {
        private final Map<Long, FePartnerRequisition> rows = new LinkedHashMap<>();
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerRequisition> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                     String reqNo, String dept, String material, String status,
                                                     String sort, String orderDirection) {
            List<FePartnerRequisition> alive = new ArrayList<>();
            for (FePartnerRequisition o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                if (reqNo != null && !reqNo.equals(o.getReqNo())) {
                    continue;
                }
                if (dept != null && !dept.equals(o.getDept())) {
                    continue;
                }
                if (material != null && !material.equals(o.getMaterial())) {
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
        public FePartnerRequisition selectById(Long id) {
            FePartnerRequisition o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public int countByReqNo(String reqNo) {
            int c = 0;
            for (FePartnerRequisition o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && (reqNo == null || reqNo.equals(o.getReqNo()))) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public Long insert(FePartnerRequisition entity) {
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerRequisition entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerRequisition stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerRequisition next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerRequisition o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerRequisition copy(FePartnerRequisition s) {
            FePartnerRequisition d = new FePartnerRequisition();
            d.setId(s.getId());
            d.setReqNo(s.getReqNo());
            d.setDept(s.getDept());
            d.setMaterial(s.getMaterial());
            d.setQty(s.getQty());
            d.setBudget(s.getBudget());
            d.setNeedDate(s.getNeedDate());
            d.setStatus(s.getStatus());
            d.setRequester(s.getRequester());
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