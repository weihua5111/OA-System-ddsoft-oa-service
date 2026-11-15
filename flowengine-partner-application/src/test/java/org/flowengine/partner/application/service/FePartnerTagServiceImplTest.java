package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerTagCmd;
import org.flowengine.partner.application.service.impl.FePartnerTagServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTag;
import org.flowengine.partner.domain.query.FePartnerTagQuery;
import org.flowengine.partner.domain.repository.FePartnerTagRepository;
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
 * 20261115-chenweihua：伙伴标签应用服务契约口径测试（契约 01 卷资源 tag，company 档）。
 * 钉住：company 档不收敛、标签名唯一、version 纪律、固定文案逐字。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerTagServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "标签不存在或已删除";

    private final FakeTagRepository repo = new FakeTagRepository();
    private final FePartnerTagServiceImpl service = new FePartnerTagServiceImpl(repo);

    @Test
    void 新建_默认值与版本置1() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerTagCmd cmd = new PartnerTagCmd();
            cmd.setName("战略伙伴");
            cmd.setColor("#1677ff");
            Long id = service.create(cmd);
            FePartnerTag saved = repo.selectById(id);
            assertNotNull(saved);
            assertEquals(1, saved.getVersion());
            assertEquals("战略伙伴", saved.getName());
            assertEquals("#1677ff", saved.getColor());
            assertEquals("0", saved.getDelFlag());
            assertEquals("tester", saved.getCreateBy());
        }
    }

    @Test
    void 新建_名称重复_报固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerTagCmd first = new PartnerTagCmd();
            first.setName("战略伙伴");
            service.create(first);
            PartnerTagCmd again = new PartnerTagCmd();
            again.setName("战略伙伴");
            assertEquals("标签名已存在，请检查",
                    assertThrows(ServiceException.class, () -> service.create(again)).getMessage());
        }
    }

    @Test
    void 新建_名称缺失_报文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("标签信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            PartnerTagCmd noName = new PartnerTagCmd();
            noName.setName("  ");
            assertEquals("标签名不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noName)).getMessage());
        }
    }

    @Test
    void 修改_缺version与陈旧version_报乐观锁文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerTagCmd base = new PartnerTagCmd();
            base.setName("标签A");
            Long id = service.create(base);

            PartnerTagCmd noVer = new PartnerTagCmd();
            noVer.setId(id);
            noVer.setName("改名");
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVer)).getMessage());

            PartnerTagCmd stale = new PartnerTagCmd();
            stale.setId(id);
            stale.setName("改名");
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            assertEquals(1, repo.selectById(id).getVersion());
        }
    }

    @Test
    void 修改_成功版本递增_名称与他人重复拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerTagCmd a = new PartnerTagCmd();
            a.setName("标签A");
            Long idA = service.create(a);
            PartnerTagCmd b = new PartnerTagCmd();
            b.setName("标签B");
            Long idB = service.create(b);

            PartnerTagCmd clash = new PartnerTagCmd();
            clash.setId(idB);
            clash.setName("标签A");
            clash.setVersion(1);
            assertEquals("标签名已存在，请检查",
                    assertThrows(ServiceException.class, () -> service.update(clash)).getMessage());

            PartnerTagCmd ok = new PartnerTagCmd();
            ok.setId(idA);
            ok.setName("标签A改名");
            ok.setVersion(1);
            service.update(ok);
            assertEquals("标签A改名", repo.selectById(idA).getName());
            assertEquals(2, repo.selectById(idA).getVersion());
        }
    }

    @Test
    void 删除_逻辑删除_不存在整批拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerTagCmd base = new PartnerTagCmd();
            base.setName("标签A");
            Long id = service.create(base);
            assertEquals("请选择要删除的标签",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(id, 424242L))).getMessage());
            assertNotNull(repo.selectById(id));
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
            assertEquals("1", repo.raw(id).getDelFlag());
        }
    }

    @Test
    void 列表_company档不收敛_pageSize上限500() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.page(1, 9999, new FePartnerTagQuery());
            assertEquals(500, repo.lastPageSize);
            service.page(0, 0, null);
            assertEquals(10, repo.lastPageSize);
            assertEquals(1, repo.lastPageNum);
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

    /** 内存仓储 fake：语义对齐 FePartnerTagRepositoryImpl */
    private static final class FakeTagRepository implements FePartnerTagRepository {

        private final Map<Long, FePartnerTag> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        int lastPageNum;
        int lastPageSize;

        @Override
        public FePartnerTag selectById(Long id) {
            FePartnerTag stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerTag> selectPage(int pageNum, int pageSize, FePartnerTagQuery query) {
            this.lastPageNum = pageNum;
            this.lastPageSize = pageSize;
            List<FePartnerTag> alive = new ArrayList<>();
            for (FePartnerTag row : rows.values()) {
                if (!"1".equals(row.getDelFlag())) {
                    alive.add(copy(row));
                }
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FePartnerTag entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerTag entity) {
            FePartnerTag stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerTag next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerTag stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public long countByName(String name, Long excludeId) {
            long count = 0;
            for (FePartnerTag row : rows.values()) {
                if ("1".equals(row.getDelFlag()) || Objects.equals(row.getId(), excludeId)) {
                    continue;
                }
                if (Objects.equals(row.getName(), name)) {
                    count++;
                }
            }
            return count;
        }

        FePartnerTag raw(Long id) {
            return rows.get(id);
        }

        private static FePartnerTag copy(FePartnerTag src) {
            FePartnerTag dst = new FePartnerTag();
            dst.setId(src.getId());
            dst.setName(src.getName());
            dst.setColor(src.getColor());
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