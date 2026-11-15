package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerCategoryCmd;
import org.flowengine.partner.application.service.impl.FePartnerCategoryServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCategory;
import org.flowengine.partner.domain.query.FePartnerCategoryQuery;
import org.flowengine.partner.domain.repository.FePartnerCategoryRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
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
 * 20261115-chenweihua：伙伴分类应用服务契约口径测试（契约 01 卷资源 category，company 档）。
 * 仓储用内存 fake，登录态用 mockStatic(LoginHelper)，不起 Spring、不碰数据库。
 * 钉住：company 档不收敛、同类型编码唯一、父分类校验、version 纪律、固定文案逐字。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerCategoryServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "分类不存在或已删除";

    private final FakeCategoryRepository repo = new FakeCategoryRepository();
    private final FePartnerCategoryServiceImpl service = new FePartnerCategoryServiceImpl(repo);

    @Test
    void 新建_默认值与版本置1() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCategoryCmd cmd = new PartnerCategoryCmd();
            cmd.setName("采购品类A");
            Long id = service.create(cmd);
            FePartnerCategory saved = repo.selectById(id);
            assertNotNull(saved);
            assertEquals(1, saved.getVersion(), "新建版本号置 1");
            assertEquals("purchase", saved.getType(), "未传 type 默认采购品类");
            assertEquals(0, saved.getSort(), "排序号缺省 0");
            assertEquals("0", saved.getDelFlag());
            assertEquals("tester", saved.getCreateBy());
            assertNull(saved.getParentId(), "根节点 parentId 为 null");
        }
    }

    @Test
    void 新建_同类型编码重复_报固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCategoryCmd first = new PartnerCategoryCmd();
            first.setName("品类A");
            first.setCode("C001");
            first.setType("purchase");
            service.create(first);

            PartnerCategoryCmd clash = new PartnerCategoryCmd();
            clash.setName("品类B");
            clash.setCode("C001");
            clash.setType("purchase");
            assertEquals("分类编码已存在，请检查",
                    assertThrows(ServiceException.class, () -> service.create(clash)).getMessage());

            // 不同 type 同编码放行（唯一约束是 type+code）
            PartnerCategoryCmd other = new PartnerCategoryCmd();
            other.setName("渠道A");
            other.setCode("C001");
            other.setType("channel");
            assertNotNull(service.create(other));
        }
    }

    @Test
    void 新建_非法类型与名称缺失_报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCategoryCmd badType = new PartnerCategoryCmd();
            badType.setName("X");
            badType.setType("vip");
            assertEquals("分类类型取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.create(badType)).getMessage());

            PartnerCategoryCmd noName = new PartnerCategoryCmd();
            noName.setName("  ");
            assertEquals("分类名称不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noName)).getMessage());
        }
    }

    @Test
    void 新建_父分类不存在_报文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCategoryCmd cmd = new PartnerCategoryCmd();
            cmd.setName("子分类");
            cmd.setParentId(424242L);
            assertEquals("父分类不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        }
    }

    @Test
    void 修改_缺version与陈旧version_报乐观锁文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCategoryCmd base = new PartnerCategoryCmd();
            base.setName("品类A");
            Long id = service.create(base);

            PartnerCategoryCmd noVer = new PartnerCategoryCmd();
            noVer.setId(id);
            noVer.setName("改名");
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVer)).getMessage());

            PartnerCategoryCmd stale = new PartnerCategoryCmd();
            stale.setId(id);
            stale.setName("改名");
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            assertEquals(1, repo.selectById(id).getVersion(), "冲突不得改动库里版本");
        }
    }

    @Test
    void 修改_成功版本递增_父分类不能是自身() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCategoryCmd base = new PartnerCategoryCmd();
            base.setName("品类A");
            Long id = service.create(base);

            PartnerCategoryCmd self = new PartnerCategoryCmd();
            self.setId(id);
            self.setName("品类A");
            self.setVersion(1);
            self.setParentId(id);
            assertEquals("父分类不能是自身",
                    assertThrows(ServiceException.class, () -> service.update(self)).getMessage());

            PartnerCategoryCmd ok = new PartnerCategoryCmd();
            ok.setId(id);
            ok.setName("品类A改名");
            ok.setVersion(1);
            service.update(ok);
            FePartnerCategory saved = repo.selectById(id);
            assertEquals("品类A改名", saved.getName());
            assertEquals(2, saved.getVersion());
        }
    }

    @Test
    void 修改_不存在_报固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCategoryCmd cmd = new PartnerCategoryCmd();
            cmd.setId(424242L);
            cmd.setName("X");
            cmd.setVersion(1);
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        }
    }

    @Test
    void 删除_逻辑删除_不存在整批拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCategoryCmd base = new PartnerCategoryCmd();
            base.setName("品类A");
            Long id = service.create(base);
            assertEquals("请选择要删除的分类",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(id, 424242L))).getMessage());
            assertNotNull(repo.selectById(id), "整批拒绝不得误删合法记录");
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
            assertEquals("1", repo.raw(id).getDelFlag());
        }
    }

    @Test
    void 列表_company档不收敛_pageSize上限500() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.page(1, 9999, new FePartnerCategoryQuery());
            assertEquals(500, repo.lastPageSize, "pageSize 上限 500");
            // company 档：query 不带任何归属收敛（无 scope/ownerId/deptId 字段），直接透传
            service.page(0, 0, null);
            assertEquals(10, repo.lastPageSize);
            assertEquals(1, repo.lastPageNum);
        }
    }

    @Test
    void 列表_非法类型_报中文而不是静默空集() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("分类类型取值非法：vip",
                    assertThrows(ServiceException.class,
                            () -> service.page(1, 10, new FePartnerCategoryQuery().setType("vip"))).getMessage());
        }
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

    /** 内存仓储 fake：语义对齐 FePartnerCategoryRepositoryImpl（防御性拷贝 + 乐观锁 + 逻辑删） */
    private static final class FakeCategoryRepository implements FePartnerCategoryRepository {

        private final Map<Long, FePartnerCategory> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        int lastPageNum;
        int lastPageSize;

        @Override
        public FePartnerCategory selectById(Long id) {
            FePartnerCategory stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerCategory> selectPage(int pageNum, int pageSize, FePartnerCategoryQuery query) {
            this.lastPageNum = pageNum;
            this.lastPageSize = pageSize;
            List<FePartnerCategory> alive = new ArrayList<>();
            for (FePartnerCategory row : rows.values()) {
                if (!"1".equals(row.getDelFlag())) {
                    alive.add(copy(row));
                }
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FePartnerCategory entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerCategory entity) {
            FePartnerCategory stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerCategory next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerCategory stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public long countByCode(String type, String code, Long excludeId) {
            long count = 0;
            for (FePartnerCategory row : rows.values()) {
                if ("1".equals(row.getDelFlag()) || Objects.equals(row.getId(), excludeId)) {
                    continue;
                }
                if (Objects.equals(row.getType(), type) && Objects.equals(row.getCode(), code)) {
                    count++;
                }
            }
            return count;
        }

        FePartnerCategory raw(Long id) {
            return rows.get(id);
        }

        private static FePartnerCategory copy(FePartnerCategory src) {
            FePartnerCategory dst = new FePartnerCategory();
            dst.setId(src.getId());
            dst.setParentId(src.getParentId());
            dst.setName(src.getName());
            dst.setCode(src.getCode());
            dst.setType(src.getType());
            dst.setSort(src.getSort());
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