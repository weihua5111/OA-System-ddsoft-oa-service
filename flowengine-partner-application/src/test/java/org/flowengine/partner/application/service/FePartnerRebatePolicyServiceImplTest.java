package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerRebatePolicyCmd;
import org.flowengine.partner.application.service.impl.FePartnerRebatePolicyServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRebatePolicy;
import org.flowengine.partner.domain.query.FePartnerRebatePolicyQuery;
import org.flowengine.partner.domain.repository.FePartnerRebatePolicyRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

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
 * 返利政策应用服务契约口径测试（契约 04 卷通用资源 rebatePolicy / 附录 A.37，company 档）。
 * 钉住必填守卫序、status 缺省 draft 与枚举文案、部分更新 + version 乐观锁、
 * 存在性守卫、分页归一；company 档不做归属收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerRebatePolicyServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "返利政策不存在或已删除";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerRebatePolicyServiceImpl service = new FePartnerRebatePolicyServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("返利政策信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("政策名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerRebatePolicyCmd())).getMessage());
            PartnerRebatePolicyCmd cmd = cmd("年度返利", "rebate", "0-100 万 2%；100 万以上 3%", "2026");
            cmd.setName("  ");
            assertEquals("政策名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setName("年度返利");
            cmd.setType(null);
            assertEquals("政策类型为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setType("rebate");
            cmd.setTiers(null);
            assertEquals("档位描述为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setTiers("0-100 万 2%");
            cmd.setPeriod(null);
            assertEquals("适用期间为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPeriod("2026");
            cmd.setStatus("unknown");
            assertEquals("返利政策状态不正确，应为 active/draft",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            cmd.setStatus(null);
            Long id = service.create(cmd);
            assertNotNull(id);
            FePartnerRebatePolicy e = repo.selectById(id);
            assertEquals("draft", e.getStatus(), "status 缺省 draft");
            assertEquals("年度返利", e.getName());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy());
            assertNotNull(e.getCreateTime());
        }
    }

    @Test
    void 修改_部分更新与乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd("年度返利", "rebate", "2%", "2026"));
            assertEquals("返利政策 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("返利政策 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(new PartnerRebatePolicyCmd())).getMessage());

            PartnerRebatePolicyCmd missing = new PartnerRebatePolicyCmd();
            missing.setId(999999L);
            missing.setVersion(1);
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.update(missing)).getMessage());

            // version 缺失/不符先于字段校验
            PartnerRebatePolicyCmd noVersion = new PartnerRebatePolicyCmd();
            noVersion.setId(id);
            noVersion.setName(" ");
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
            PartnerRebatePolicyCmd wrongVersion = new PartnerRebatePolicyCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(99);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            PartnerRebatePolicyCmd partial = new PartnerRebatePolicyCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setName("年度返利 V2");
            service.update(partial);
            FePartnerRebatePolicy after = repo.selectById(id);
            assertEquals("年度返利 V2", after.getName());
            assertEquals("rebate", after.getType(), "未传字段保持原值");
            assertEquals("2%", after.getTiers());
            assertEquals(2, after.getVersion(), "version 自动 +1");

            PartnerRebatePolicyCmd blankName = new PartnerRebatePolicyCmd();
            blankName.setId(id);
            blankName.setVersion(2);
            blankName.setName(" ");
            assertEquals("政策名称为必填项",
                    assertThrows(ServiceException.class, () -> service.update(blankName)).getMessage());

            PartnerRebatePolicyCmd conflict = new PartnerRebatePolicyCmd();
            conflict.setId(id);
            conflict.setVersion(2);
            conflict.setStatus("active");
            repo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(conflict)).getMessage());
        }
    }

    @Test
    void 详情删除_存在性守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("返利政策 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的返利政策",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的返利政策",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long id = service.create(cmd("年度返利", "rebate", "2%", "2026"));
            assertNotNull(service.detail(id));
            service.remove(List.of(id));
            assertNull(repo.selectById(id), "逻辑删后不可见");
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(id)).getMessage());
        }
    }

    @Test
    void 分页_页码归一与company档不收敛() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(cmd("政策一", "rebate", "2%", "2026"));
            service.create(cmd("政策二", "rebate", "3%", "2026"));
            service.create(cmd("政策三", "rebate", "4%", "2026"));

            PageResult<FePartnerRebatePolicy> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
            assertEquals(3, capped.getTotal(), "company 档非超管也可见全量");

            PageResult<FePartnerRebatePolicy> defaulted = service.page(1, 0, null);
            assertEquals(10, defaulted.getPageSize(), "pageSize<1 回落默认 10");
            PageResult<FePartnerRebatePolicy> second = service.page(2, 2, null);
            assertEquals(1, second.getRows().size());
            assertEquals(3, second.getTotal());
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

    private static PartnerRebatePolicyCmd cmd(String name, String type, String tiers, String period) {
        PartnerRebatePolicyCmd cmd = new PartnerRebatePolicyCmd();
        cmd.setName(name);
        cmd.setType(type);
        cmd.setTiers(tiers);
        cmd.setPeriod(period);
        return cmd;
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    private static final class FakeRepository implements FePartnerRebatePolicyRepository {
        private final Map<Long, FePartnerRebatePolicy> rows = new LinkedHashMap<>();
        private long idSeq = 1960L;
        boolean failNextUpdate;

        private List<FePartnerRebatePolicy> alive() {
            List<FePartnerRebatePolicy> result = new ArrayList<>();
            for (FePartnerRebatePolicy o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerRebatePolicy> selectPage(int pageNum, int pageSize, FePartnerRebatePolicyQuery query) {
            return slice(alive(), pageNum, pageSize);
        }

        @Override
        public FePartnerRebatePolicy selectById(Long id) {
            FePartnerRebatePolicy o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerRebatePolicy entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerRebatePolicy entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerRebatePolicy stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerRebatePolicy next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerRebatePolicy o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerRebatePolicy copy(FePartnerRebatePolicy s) {
            FePartnerRebatePolicy d = new FePartnerRebatePolicy();
            d.setId(s.getId());
            d.setName(s.getName());
            d.setType(s.getType());
            d.setTiers(s.getTiers());
            d.setPeriod(s.getPeriod());
            d.setStatus(s.getStatus());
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