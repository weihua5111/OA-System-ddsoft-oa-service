package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerPriceViolationCmd;
import org.flowengine.partner.application.service.impl.FePartnerPriceViolationServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceViolation;
import org.flowengine.partner.domain.query.FePartnerPriceViolationQuery;
import org.flowengine.partner.domain.repository.FePartnerPriceViolationRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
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
import static org.mockito.Mockito.mockStatic;

/**
 * 价格违规应用服务契约口径测试（契约 03 卷通用资源 violation / 附录 A.41，owner 档）。
 * 钉住必填守卫序（经销商/违规类型/批次/区域）、status 缺省 open 与枚举校验、
 * penalty 缺省空串且不 trim、部分更新 + version 乐观锁、owner/dept/all 范围收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPriceViolationServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "价格违规记录不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该价格违规记录";

    private final FakePriceViolationRepository repo = new FakePriceViolationRepository();
    private final FePartnerPriceViolationServiceImpl service = new FePartnerPriceViolationServiceImpl(repo);

    @Test
    void 创建_默认值与登录归属() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerPriceViolationCmd cmd = violationCmd(" 经销商A ", " 低价倾销 ", " B2026-11 ", " 华东 ");
            Long id = service.create(cmd);
            FePartnerPriceViolation e = repo.selectById(id);
            assertNotNull(e);
            assertEquals("经销商A", e.getDealer());
            assertEquals("低价倾销", e.getType());
            assertEquals("B2026-11", e.getBatch());
            assertEquals("华东", e.getRegion());
            assertEquals("open", e.getStatus(), "status 缺省 open");
            assertEquals("", e.getPenalty(), "penalty 缺省空串");
            assertEquals(ME, e.getOwnerId());
            assertEquals("测试员", e.getOwnerName());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy());
        }
    }

    @Test
    void 创建_守卫序与状态枚举_penalty不trim() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("价格违规信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(violationCmd(" ", "低价倾销", "B1", "华东"))).getMessage());
            assertEquals("违规类型为必填项",
                    assertThrows(ServiceException.class, () -> service.create(violationCmd("经销商A", " ", "B1", "华东"))).getMessage());
            assertEquals("批次为必填项",
                    assertThrows(ServiceException.class, () -> service.create(violationCmd("经销商A", "低价倾销", " ", "华东"))).getMessage());
            assertEquals("区域为必填项",
                    assertThrows(ServiceException.class, () -> service.create(violationCmd("经销商A", "低价倾销", "B1", " "))).getMessage());

            PartnerPriceViolationCmd badStatus = violationCmd("经销商A", "低价倾销", "B1", "华东");
            badStatus.setStatus("closed");
            assertEquals("违规状态非法",
                    assertThrows(ServiceException.class, () -> service.create(badStatus)).getMessage());
            PartnerPriceViolationCmd appeal = violationCmd("经销商A", "低价倾销", "B2", "华东");
            appeal.setStatus(" appeal ");
            appeal.setPenalty(" 罚款 1 万 ");
            FePartnerPriceViolation e = repo.selectById(service.create(appeal));
            assertEquals("appeal", e.getStatus(), "status trim 后校验");
            assertEquals(" 罚款 1 万 ", e.getPenalty(), "penalty 原样保留不 trim");
        }
    }

    @Test
    void 修改_部分更新与version乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(violationCmd("经销商A", "低价倾销", "B1", "华东"));
            PartnerPriceViolationCmd cmd = new PartnerPriceViolationCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setStatus(" penalized ");
            cmd.setPenalty("罚款 2 万");
            service.update(cmd);
            FePartnerPriceViolation e = repo.selectById(id);
            assertEquals("penalized", e.getStatus());
            assertEquals("罚款 2 万", e.getPenalty());
            assertEquals("低价倾销", e.getType(), "null 字段不改");
            assertEquals(2, e.getVersion());

            PartnerPriceViolationCmd blankStatus = new PartnerPriceViolationCmd();
            blankStatus.setId(id);
            blankStatus.setVersion(2);
            blankStatus.setStatus(" ");
            service.update(blankStatus);
            assertEquals("open", repo.selectById(id).getStatus(), "status 传空白归一 open");

            PartnerPriceViolationCmd badStatus = new PartnerPriceViolationCmd();
            badStatus.setId(id);
            badStatus.setVersion(3);
            badStatus.setStatus("closed");
            assertEquals("违规状态非法",
                    assertThrows(ServiceException.class, () -> service.update(badStatus)).getMessage());

            PartnerPriceViolationCmd stale = new PartnerPriceViolationCmd();
            stale.setId(id);
            stale.setVersion(1);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            PartnerPriceViolationCmd noVersion = new PartnerPriceViolationCmd();
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
            repo.failNextUpdate = true;
            PartnerPriceViolationCmd ok = new PartnerPriceViolationCmd();
            ok.setId(id);
            ok.setVersion(3);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(ok)).getMessage());
        }
    }

    @Test
    void 修改删除详情_守卫序与越权() {
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(violationCmd("他人经销商", "窜货", "B-F", "华南"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("价格违规 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("价格违规 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());

            PartnerPriceViolationCmd cmd = new PartnerPriceViolationCmd();
            cmd.setId(foreignId);
            cmd.setVersion(1);
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());

            assertEquals("请选择要删除的价格违规记录",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的价格违规记录",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long mine = service.create(violationCmd("我的经销商", "低价倾销", "B-M", "华东"));
            assertNotNull(service.detail(mine));
            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
        }
    }

    @Test
    void 分页_归属收敛与归一() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(violationCmd("我的经销商", "低价倾销", "B-M", "华东"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(violationCmd("他人经销商", "窜货", "B-F", "华南"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerPriceViolationQuery dept = new FePartnerPriceViolationQuery();
            dept.setScope("dept");
            assertEquals(1, service.page(1, 10, dept).getTotal());
            FePartnerPriceViolationQuery all = new FePartnerPriceViolationQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerPriceViolation> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerPriceViolationQuery all = new FePartnerPriceViolationQuery();
            all.setScope("all");
            assertEquals(2, service.page(1, 10, all).getTotal(), "超管 all 不收敛");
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

    private PartnerPriceViolationCmd violationCmd(String dealer, String type, String batch, String region) {
        PartnerPriceViolationCmd cmd = new PartnerPriceViolationCmd();
        cmd.setDealer(dealer);
        cmd.setType(type);
        cmd.setBatch(batch);
        cmd.setRegion(region);
        return cmd;
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakePriceViolationRepository implements FePartnerPriceViolationRepository {
        private final Map<Long, FePartnerPriceViolation> rows = new LinkedHashMap<>();
        private long idSeq = 1700L;
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerPriceViolation> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                        String keyword, String status, String sort, String orderDirection) {
            List<FePartnerPriceViolation> alive = new ArrayList<>();
            for (FePartnerPriceViolation o : rows.values()) {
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
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public FePartnerPriceViolation selectById(Long id) {
            FePartnerPriceViolation o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerPriceViolation entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPriceViolation entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPriceViolation stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerPriceViolation next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerPriceViolation o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerPriceViolation copy(FePartnerPriceViolation s) {
            FePartnerPriceViolation d = new FePartnerPriceViolation();
            d.setId(s.getId());
            d.setDealer(s.getDealer());
            d.setType(s.getType());
            d.setBatch(s.getBatch());
            d.setRegion(s.getRegion());
            d.setStatus(s.getStatus());
            d.setPenalty(s.getPenalty());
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