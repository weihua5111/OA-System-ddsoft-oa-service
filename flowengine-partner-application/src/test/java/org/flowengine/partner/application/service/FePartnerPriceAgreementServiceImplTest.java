package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerPriceAgreementCmd;
import org.flowengine.partner.application.service.impl.FePartnerPriceAgreementServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceAgreement;
import org.flowengine.partner.domain.query.FePartnerPriceAgreementQuery;
import org.flowengine.partner.domain.repository.FePartnerPriceAgreementRepository;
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
 * 价格协议应用服务契约口径测试（契约 02 卷 §2.1 通用资源 priceAgreement / 附录 A.20）。
 * 必填口径=demo/srm-schema.ts paFields required（「{label}为必填项」）；
 * 金额万元、税率 0–0.13；无状态字段；部分更新 + version 乐观锁 + owner 档范围守卫。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPriceAgreementServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "价格协议不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该价格协议";

    private final FakePriceAgreementRepository repo = new FakePriceAgreementRepository();
    private final FePartnerPriceAgreementServiceImpl service = new FePartnerPriceAgreementServiceImpl(repo);

    @Test
    void 创建_默认值与owner档() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerPriceAgreementCmd cmd = cmd();
            cmd.setTaxRate(null);
            cmd.setCurrency(null);
            Long id = service.create(cmd);
            FePartnerPriceAgreement e = repo.selectById(id);
            assertEquals(BigDecimal.ZERO, e.getTaxRate(), "税率缺省 0");
            assertEquals("CNY", e.getCurrency(), "币种缺省 CNY");
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals(ME, e.getOwnerId());
            assertEquals("测试员", e.getOwnerName());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals("测试部", e.getDeptName());
            assertEquals("tester", e.getCreateBy());
        }
    }

    @Test
    void 创建_必填校验文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("价格协议信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            PartnerPriceAgreementCmd noMaterial = cmd();
            noMaterial.setMaterial(" ");
            assertEquals("物料为必填项", assertThrows(ServiceException.class, () -> service.create(noMaterial)).getMessage());
            PartnerPriceAgreementCmd noSupplier = cmd();
            noSupplier.setSupplier(null);
            assertEquals("供应商为必填项", assertThrows(ServiceException.class, () -> service.create(noSupplier)).getMessage());
            PartnerPriceAgreementCmd noPrice = cmd();
            noPrice.setPrice(null);
            assertEquals("含税价为必填项", assertThrows(ServiceException.class, () -> service.create(noPrice)).getMessage());
            PartnerPriceAgreementCmd noValidTo = cmd();
            noValidTo.setValidTo(null);
            assertEquals("有效期至为必填项", assertThrows(ServiceException.class, () -> service.create(noValidTo)).getMessage());
        }
    }

    @Test
    void 创建_负价与税率区间() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerPriceAgreementCmd negPrice = cmd();
            negPrice.setPrice(new BigDecimal("-1"));
            assertEquals("含税价不能为负", assertThrows(ServiceException.class, () -> service.create(negPrice)).getMessage());
            PartnerPriceAgreementCmd highRate = cmd();
            highRate.setTaxRate(new BigDecimal("0.14"));
            assertEquals("税率须在 0 ~ 0.13 之间", assertThrows(ServiceException.class, () -> service.create(highRate)).getMessage());
            PartnerPriceAgreementCmd negRate = cmd();
            negRate.setTaxRate(new BigDecimal("-0.01"));
            assertEquals("税率须在 0 ~ 0.13 之间", assertThrows(ServiceException.class, () -> service.create(negRate)).getMessage());
            PartnerPriceAgreementCmd boundary = cmd();
            boundary.setTaxRate(new BigDecimal("0.13"));
            assertNotNull(service.create(boundary), "0.13 为闭区间上界");
        }
    }

    @Test
    void 修改_部分更新与版本冲突() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(cmd());
            PartnerPriceAgreementCmd partial = new PartnerPriceAgreementCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setPrice(new BigDecimal("3.5"));
            service.update(partial);
            FePartnerPriceAgreement e = repo.selectById(id);
            assertEquals(new BigDecimal("3.5"), e.getPrice());
            assertEquals("轴承", e.getMaterial(), "null 字段不改");
            assertEquals(2, e.getVersion());

            PartnerPriceAgreementCmd noVersion = new PartnerPriceAgreementCmd();
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
            PartnerPriceAgreementCmd stale = new PartnerPriceAgreementCmd();
            stale.setId(id);
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());

            PartnerPriceAgreementCmd blankMaterial = new PartnerPriceAgreementCmd();
            blankMaterial.setId(id);
            blankMaterial.setVersion(2);
            blankMaterial.setMaterial("");
            assertEquals("物料为必填项", assertThrows(ServiceException.class, () -> service.update(blankMaterial)).getMessage());
            PartnerPriceAgreementCmd blankValidTo = new PartnerPriceAgreementCmd();
            blankValidTo.setId(id);
            blankValidTo.setVersion(2);
            blankValidTo.setValidTo("");
            assertEquals("有效期至为必填项", assertThrows(ServiceException.class, () -> service.update(blankValidTo)).getMessage());
            PartnerPriceAgreementCmd blankCurrency = new PartnerPriceAgreementCmd();
            blankCurrency.setId(id);
            blankCurrency.setVersion(2);
            blankCurrency.setCurrency("");
            service.update(blankCurrency);
            assertEquals("CNY", repo.selectById(id).getCurrency(), "空币种回落 CNY");

            repo.failNextUpdate = true;
            PartnerPriceAgreementCmd conflict = new PartnerPriceAgreementCmd();
            conflict.setId(id);
            conflict.setVersion(3);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(conflict)).getMessage());
            assertEquals("价格协议 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
        }
    }

    @Test
    void 删除_批量与范围守卫() {
        Long mineId;
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mineId = service.create(cmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(cmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("请选择要删除的价格协议",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals("请选择要删除的价格协议",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(mineId, foreignId))).getMessage());
            assertNotNull(repo.selectById(mineId), "批量删除遇越权整批不落库");
            service.remove(List.of(mineId));
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(mineId)).getMessage());
        }
    }

    @Test
    void 详情与修改_越权403_同部门与超管放行() {
        Long foreignId;
        Long deptMateId;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(cmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, MY_DEPT)) {
            deptMateId = service.create(cmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());
            PartnerPriceAgreementCmd cmd = new PartnerPriceAgreementCmd();
            cmd.setId(foreignId);
            cmd.setVersion(1);
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
            assertNotNull(service.detail(deptMateId), "同部门可见");
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("价格协议 id 不能为空", assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            assertNotNull(service.detail(foreignId), "超管放行");
        }
    }

    @Test
    void 列表_范围口径与分页上限() {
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
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerPriceAgreementQuery dept = new FePartnerPriceAgreementQuery();
            dept.setScope("dept");
            assertEquals(2, service.page(1, 10, dept).getTotal());
            FePartnerPriceAgreementQuery all = new FePartnerPriceAgreementQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级");
            FePartnerPriceAgreementQuery explicit = new FePartnerPriceAgreementQuery();
            explicit.setOwnerId(OTHER);
            assertEquals(2, service.page(1, 10, explicit).getTotal(), "显式 owner 优先");
            PageResult<FePartnerPriceAgreement> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerPriceAgreementQuery all = new FePartnerPriceAgreementQuery();
            all.setScope("all");
            assertEquals(3, service.page(1, 10, all).getTotal());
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

    private PartnerPriceAgreementCmd cmd() {
        PartnerPriceAgreementCmd cmd = new PartnerPriceAgreementCmd();
        cmd.setMaterial("轴承");
        cmd.setSupplier("供应商A");
        cmd.setPrice(new BigDecimal("2.5"));
        cmd.setTaxRate(new BigDecimal("0.13"));
        cmd.setValidFrom("2026-01-01");
        cmd.setValidTo("2026-12-31");
        return cmd;
    }

    // ==================== 内存 fake ====================

    private static final class FakePriceAgreementRepository implements FePartnerPriceAgreementRepository {
        private final Map<Long, FePartnerPriceAgreement> rows = new LinkedHashMap<>();
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerPriceAgreement> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                        String material, String supplier, String sort, String orderDirection) {
            List<FePartnerPriceAgreement> alive = new ArrayList<>();
            for (FePartnerPriceAgreement o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                if (material != null && !material.equals(o.getMaterial())) {
                    continue;
                }
                if (supplier != null && !supplier.equals(o.getSupplier())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public FePartnerPriceAgreement selectById(Long id) {
            FePartnerPriceAgreement o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerPriceAgreement entity) {
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPriceAgreement entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPriceAgreement stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerPriceAgreement next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerPriceAgreement o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerPriceAgreement copy(FePartnerPriceAgreement s) {
            FePartnerPriceAgreement d = new FePartnerPriceAgreement();
            d.setId(s.getId());
            d.setMaterial(s.getMaterial());
            d.setSupplier(s.getSupplier());
            d.setPrice(s.getPrice());
            d.setTaxRate(s.getTaxRate());
            d.setCurrency(s.getCurrency());
            d.setTier(s.getTier());
            d.setValidFrom(s.getValidFrom());
            d.setValidTo(s.getValidTo());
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