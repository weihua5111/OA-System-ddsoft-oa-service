package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerChangeLogCmd;
import org.flowengine.partner.application.service.impl.FePartnerChangeLogServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.query.FePartnerChangeLogQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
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
 * 20261115-chenweihua：伙伴变更流水应用服务契约口径测试（契约 01 卷资源 changelog，owner 档子资源）。
 * 钉住：只写不改（服务与仓储端口都不提供 update/delete，控制器无 PUT/DELETE）、
 * 归属借父伙伴推导、operator 缺省昵称、createTime 系统维护、固定文案逐字。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerChangeLogServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;
    private static final String NOT_FOUND_MSG = "变更流水不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";

    private final FakeChangeLogRepository repo = new FakeChangeLogRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerChangeLogServiceImpl service = new FePartnerChangeLogServiceImpl(repo, partnerRepo);

    @Test
    void 只写不改_服务与仓储端口均无修改删除方法() {
        // 契约 01 卷 §1.6 / 验收要点 §1.7.3：旧记录不可改 —— 在端口层杜绝，而非仅靠控制器不暴露
        List<String> serviceMethods = Arrays.stream(FePartnerChangeLogService.class.getMethods())
                .map(Method::getName).toList();
        assertFalse(serviceMethods.contains("update"), "流水服务不得提供 update");
        assertFalse(serviceMethods.contains("remove"), "流水服务不得提供 remove");
        assertFalse(serviceMethods.contains("delete"), "流水服务不得提供 delete");

        List<String> repoMethods = Arrays.stream(FePartnerChangeLogRepository.class.getMethods())
                .map(Method::getName).toList();
        assertFalse(repoMethods.contains("update"), "流水仓储端口不得提供 update");
        assertFalse(repoMethods.contains("deleteByIds"), "流水仓储端口不得提供 deleteByIds");
    }

    @Test
    void 新建_默认值版本置1_operator缺省昵称_createTime系统维护() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(pid));
            FePartnerChangeLog saved = repo.selectById(id);
            assertNotNull(saved);
            assertEquals(1, saved.getVersion());
            assertEquals("测试员", saved.getOperator(), "未传 operator 缺省登录昵称");
            assertNotNull(saved.getCreateTime());
            assertTrue(saved.getCreateTime().matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"),
                    "createTime 是业务字段（变更时间），系统维护");
            assertEquals("tester", saved.getCreateBy());
            assertEquals("0", saved.getDelFlag());
        }
    }

    @Test
    void 新建_所属伙伴必填与越权_分别报文案与403() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerChangeLogCmd noPartner = baseCmd(null);
            assertEquals("所属伙伴不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());

            assertEquals("伙伴不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.create(baseCmd(424242L))).getMessage());

            Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(baseCmd(othersPartner)));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
    }

    @Test
    void 详情_不存在报文案_越权拒绝403() {
        Long mine;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mine = service.create(baseCmd(partnerRepo.seed(ME, MY_DEPT)));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.detail(424242L)).getMessage());
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(mine));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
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
            service.page(1, 10, new FePartnerChangeLogQuery().setScope("all"));
            assertNull(repo.lastScopePartnerIds, "超管 all 不收敛");
        }
    }

    @Test
    void 列表_无可访问伙伴_直接空页() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            partnerRepo.seed(OTHER, OTHER_DEPT);
            PageResult<FePartnerChangeLog> result = service.page(1, 10, null);
            assertEquals(0, result.getTotal());
            assertTrue(result.getRows().isEmpty());
            assertNull(repo.lastScopePartnerIds, "空集合时不应调用仓储分页（避免非法 IN ()）");
        }
    }

    // ==================== 工具 ====================

    private static PartnerChangeLogCmd baseCmd(Long partnerId) {
        PartnerChangeLogCmd cmd = new PartnerChangeLogCmd();
        cmd.setPartnerId(partnerId);
        cmd.setChangeType("资料");
        cmd.setFieldName("联系电话");
        cmd.setOldValue("010-11111118");
        cmd.setNewValue("010-81111111");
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

    /** 主档仓储 fake：流水服务只用 selectById 与 selectIdsForScope */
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
            throw new UnsupportedOperationException("流水测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("流水测试用 seed 播种主档");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("流水测试不改主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("流水测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("流水测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("流水测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("流水测试不按归属查伙伴");
        }
    }

    /** 流水仓储 fake：只有 selectById / selectPage / insert（端口本身无 update/delete） */
    private static final class FakeChangeLogRepository implements FePartnerChangeLogRepository {

        private final Map<Long, FePartnerChangeLog> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;

        @Override
        public FePartnerChangeLog selectById(Long id) {
            FePartnerChangeLog stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerChangeLog> selectPage(int pageNum, int pageSize, FePartnerChangeLogQuery query,
                                                         List<Long> scopePartnerIds) {
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerChangeLog> alive = new ArrayList<>();
            for (FePartnerChangeLog row : rows.values()) {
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
        public Long insert(FePartnerChangeLog entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public List<FePartnerChangeLog> selectByPartnerId(Long partnerId) {
            List<FePartnerChangeLog> matched = new ArrayList<>();
            for (FePartnerChangeLog row : rows.values()) {
                if (!"1".equals(row.getDelFlag()) && Objects.equals(row.getPartnerId(), partnerId)) {
                    matched.add(copy(row));
                }
            }
            return matched;
        }

        private static FePartnerChangeLog copy(FePartnerChangeLog src) {
            FePartnerChangeLog dst = new FePartnerChangeLog();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setChangeType(src.getChangeType());
            dst.setFieldName(src.getFieldName());
            dst.setOldValue(src.getOldValue());
            dst.setNewValue(src.getNewValue());
            dst.setOperator(src.getOperator());
            dst.setCreateTime(src.getCreateTime());
            dst.setReasonCode(src.getReasonCode());
            dst.setVersion(src.getVersion());
            dst.setDelFlag(src.getDelFlag());
            dst.setTenantId(src.getTenantId());
            dst.setCreateBy(src.getCreateBy());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }
}