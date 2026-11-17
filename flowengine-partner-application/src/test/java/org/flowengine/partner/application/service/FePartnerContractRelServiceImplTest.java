package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerContractRelCmd;
import org.flowengine.partner.application.service.impl.FePartnerContractRelServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerContractRel;
import org.flowengine.partner.domain.query.FePartnerContractRelQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerContractRelRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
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
 * 20261115-chenweihua：伙伴合同/客户关联应用服务契约口径测试（契约 01 卷资源 contractRel，owner 档子资源）。
 * 钉住：归属借父伙伴推导、status 缺省「待签署」、金额万元 number 透传、partnerId 不可变更、
 * version 纪律、固定文案逐字。仓储用内存 fake，登录态用 mockStatic(LoginHelper)。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerContractRelServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "合同关联不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";

    private final FakeContractRelRepository repo = new FakeContractRelRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerContractRelServiceImpl service = new FePartnerContractRelServiceImpl(repo, partnerRepo);

    @Test
    void 新建_默认值版本置1_status缺省待签署() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(pid));
            FePartnerContractRel saved = repo.selectById(id);
            assertNotNull(saved);
            assertEquals(1, saved.getVersion());
            assertEquals("待签署", saved.getStatus(), "未传 status 缺省待签署");
            assertEquals(0, new BigDecimal("120.5").compareTo(saved.getAmount()), "金额万元 number 透传");
            assertEquals("0", saved.getDelFlag());
        }
    }

    @Test
    void 新建_必填缺失与非法状态_报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            PartnerContractRelCmd noPartner = baseCmd(pid);
            noPartner.setPartnerId(null);
            assertEquals("所属伙伴不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());

            PartnerContractRelCmd noNo = baseCmd(pid);
            noNo.setContractNo("  ");
            assertEquals("合同编号不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noNo)).getMessage());

            PartnerContractRelCmd badStatus = baseCmd(pid);
            badStatus.setStatus("履行中!");
            assertEquals("合同状态取值非法：履行中!",
                    assertThrows(ServiceException.class, () -> service.create(badStatus)).getMessage());
        }
    }

    @Test
    void 新建_父伙伴越权_拒绝403() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(baseCmd(othersPartner)));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
    }

    @Test
    void 修改_缺version与陈旧version_报乐观锁文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd(partnerRepo.seed(ME, MY_DEPT)));

            PartnerContractRelCmd noVer = baseCmd(null);
            noVer.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVer)).getMessage());

            PartnerContractRelCmd stale = baseCmd(null);
            stale.setId(id);
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            assertEquals(1, repo.selectById(id).getVersion());
        }
    }

    @Test
    void 修改_partnerId不可变更_状态可改版本递增() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            Long otherPid = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(pid));

            PartnerContractRelCmd cmd = baseCmd(otherPid);
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setStatus("履行中");
            service.update(cmd);
            FePartnerContractRel saved = repo.selectById(id);
            assertEquals("履行中", saved.getStatus());
            assertEquals(2, saved.getVersion());
            assertEquals(pid, saved.getPartnerId(), "partnerId 不可变更，以存量记录为准");
        }
    }

    @Test
    void 删除_逻辑删除_混入越权整批拒绝() {
        Long mine;
        Long others;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mine = service.create(baseCmd(partnerRepo.seed(ME, MY_DEPT)));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            others = service.create(baseCmd(partnerRepo.seed(OTHER, OTHER_DEPT)));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("请选择要删除的合同关联",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.remove(List.of(mine, others)));
            assertEquals(403, ex.getCode());
            assertNotNull(repo.selectById(mine));
            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
            assertEquals("1", repo.raw(mine).getDelFlag());
        }
    }

    @Test
    void 列表_默认scope收敛_超管all不收敛() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long minePid = partnerRepo.seed(ME, MY_DEPT);
            partnerRepo.seed(OTHER, OTHER_DEPT);
            service.page(1, 10, null);
            assertEquals(List.of(minePid), repo.lastScopePartnerIds);
        }
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            service.page(1, 10, new FePartnerContractRelQuery().setScope("all"));
            assertNull(repo.lastScopePartnerIds, "超管 all 不收敛");
        }
    }

    @Test
    void 列表_无可访问伙伴_直接空页() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.seed(OTHER, OTHER_DEPT);
            PageResult<FePartnerContractRel> result = service.page(1, 10, null);
            assertEquals(0, result.getTotal());
            assertTrue(result.getRows().isEmpty());
            assertNull(repo.lastScopePartnerIds);
        }
    }

    // ==================== 工具 ====================

    private static PartnerContractRelCmd baseCmd(Long partnerId) {
        PartnerContractRelCmd cmd = new PartnerContractRelCmd();
        cmd.setPartnerId(partnerId);
        cmd.setContractNo("HT-2026-001");
        cmd.setContractName("年度采购框架协议");
        cmd.setContractType("contract");
        cmd.setAmount(new BigDecimal("120.5"));
        return cmd;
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

    /** 主档仓储 fake：合同关联服务只用 selectById 与 selectIdsForScope */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5000L;

        Long seed(Long ownerId, Long deptId) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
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
            FePartner copy = new FePartner();
            copy.setId(stored.getId());
            copy.setOwnerId(stored.getOwnerId());
            copy.setDeptId(stored.getDeptId());
            copy.setDelFlag(stored.getDelFlag());
            return copy;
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
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("合同关联测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("合同关联测试用 seed 播种主档");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("合同关联测试不改主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("合同关联测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("合同关联测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("合同关联测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("合同关联测试不按归属查伙伴");
        }
    }

    /** 合同关联仓储 fake：防御性拷贝 + 乐观锁 + 逻辑删 */
    private static final class FakeContractRelRepository implements FePartnerContractRelRepository {

        private final Map<Long, FePartnerContractRel> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;

        @Override
        public FePartnerContractRel selectById(Long id) {
            FePartnerContractRel stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerContractRel> selectPage(int pageNum, int pageSize, FePartnerContractRelQuery query,
                                                           List<Long> scopePartnerIds) {
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerContractRel> alive = new ArrayList<>();
            for (FePartnerContractRel row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (scopePartnerIds != null && !scopePartnerIds.contains(row.getPartnerId())) {
                    continue;
                }
                alive.add(copy(row));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FePartnerContractRel entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerContractRel entity) {
            FePartnerContractRel stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerContractRel next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerContractRel stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public List<FePartnerContractRel> selectByPartnerId(Long partnerId) {
            List<FePartnerContractRel> matched = new ArrayList<>();
            for (FePartnerContractRel row : rows.values()) {
                if (!"1".equals(row.getDelFlag()) && Objects.equals(row.getPartnerId(), partnerId)) {
                    matched.add(copy(row));
                }
            }
            return matched;
        }

        @Override
        public int reassignPartnerId(Long fromPartnerId, Long toPartnerId) {
            int count = 0;
            for (FePartnerContractRel row : rows.values()) {
                if (!"1".equals(row.getDelFlag()) && Objects.equals(row.getPartnerId(), fromPartnerId)) {
                    row.setPartnerId(toPartnerId);
                    count++;
                }
            }
            return count;
        }

        FePartnerContractRel raw(Long id) {
            return rows.get(id);
        }

        private static FePartnerContractRel copy(FePartnerContractRel src) {
            FePartnerContractRel dst = new FePartnerContractRel();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setContractNo(src.getContractNo());
            dst.setContractName(src.getContractName());
            dst.setContractType(src.getContractType());
            dst.setAmount(src.getAmount());
            dst.setSignDate(src.getSignDate());
            dst.setExpireDate(src.getExpireDate());
            dst.setStatus(src.getStatus());
            dst.setVersion(src.getVersion());
            dst.setDelFlag(src.getDelFlag());
            dst.setTenantId(src.getTenantId());
            dst.setCreateBy(src.getCreateBy());
            dst.setCreateTime(src.getCreateTime());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }
}