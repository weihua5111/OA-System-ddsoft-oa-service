package org.flowengine.reservation.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.entity.FeRsvServiceRule;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 服务树测试（审计 P2-6）。
 * 20261009-chenweihua：fe_rsv_service 此前既无 parent_id 也无 category_path，
 * 服务只能平铺，后台无法把「体检 → 入职体检 / 年度体检」做成两级。
 * 只加两个列而不维护 category_path 等于没加——路径靠 id 逐级拼出来，
 * 不维护就永远是空串，「查某分类下的全部服务」只能靠递归自连接。
 *
 * <p>路径用 id 拼（{@code /1/12/}）而不是用名称拼：名称会被运营改，
 * 一改存量行的路径就全错；id 不变，路径天然稳定。
 */
@Tag("dev")
@DisplayName("服务配置：服务树（parent_id + category_path）")
class ServiceConfigTreeTest {

    private ServiceConfigApplicationService service;
    private StubServiceRepository serviceRepo;
    private StubRuleRepository ruleRepo;

    @BeforeEach
    void setUp() {
        serviceRepo = new StubServiceRepository();
        ruleRepo = new StubRuleRepository();
        service = new ServiceConfigApplicationService(serviceRepo, ruleRepo);
    }

    @Test
    @DisplayName("新增顶级服务：parentId 回落 0，路径为 /{id}/")
    void insertRootServiceBuildsSingleSegmentPath() {
        FeRsvService root = newService(null, "体检中心");

        Long id = service.insert(root);

        assertEquals(0L, serviceRepo.saved.getParentId(), "未指定上级的服务应挂在根下（0）");
        assertEquals("/" + id + "/", serviceRepo.saved.getCategoryPath(),
                "顶级服务的分类路径只有自身一段");
        assertEquals("/" + id + "/", root.getCategoryPath(),
                "路径要回填到入参实体：调用方拿到的实体必须与库内一致，否则后续逻辑读到空路径");
    }

    @Test
    @DisplayName("新增子服务：路径是父路径追加自身 id")
    void insertChildServiceAppendsParentPath() {
        Long parentId = service.insert(newService(null, "体检中心"));
        FeRsvService child = newService(parentId, "入职体检");

        Long childId = service.insert(child);

        assertEquals("/" + parentId + "/" + childId + "/", child.getCategoryPath(),
                "子服务路径 = 父路径 + 自身 id，才能用前缀一次查出整棵子树");
    }

    @Test
    @DisplayName("改挂父节点：路径随新父节点重算")
    void reParentRebuildsPath() {
        Long parentA = service.insert(newService(null, "分类A"));
        Long parentB = service.insert(newService(null, "分类B"));
        Long childId = service.insert(newService(parentA, "服务"));
        assertEquals("/" + parentA + "/" + childId + "/", serviceRepo.find(childId).getCategoryPath());

        FeRsvService patch = new FeRsvService();
        patch.setId(childId);
        patch.setCode("SVC_MOVE");
        patch.setParentId(parentB);
        service.update(patch);

        assertEquals("/" + parentB + "/" + childId + "/", serviceRepo.find(childId).getCategoryPath(),
                "改挂父节点后必须重算路径，否则子树查询会命中旧父节点下的位置");
    }

    @Test
    @DisplayName("未改父节点：保留原有路径，不被空值抹掉")
    void updateWithoutParentKeepsExistingPath() {
        Long parentId = service.insert(newService(null, "分类A"));
        Long childId = service.insert(newService(parentId, "服务"));
        String originalPath = serviceRepo.find(childId).getCategoryPath();

        FeRsvService patch = new FeRsvService();
        patch.setId(childId);
        patch.setCode("SVC_RENAME");
        patch.setName("改个名");
        service.update(patch);

        assertEquals(originalPath, serviceRepo.find(childId).getCategoryPath(),
                "部分字段更新不带上 parentId 时，不能把已有路径清空——"
                        + "路径为空的服务在树查询里会永久消失");
    }

    @Test
    @DisplayName("挂到自己的后代下：拒绝，避免成环")
    void reParentToOwnDescendantIsRejected() {
        Long root = service.insert(newService(null, "根"));
        Long mid = service.insert(newService(root, "中层"));
        Long leaf = service.insert(newService(mid, "叶子"));

        FeRsvService patch = new FeRsvService();
        patch.setId(root);
        patch.setParentId(leaf);
        assertThrows(ServiceException.class, () -> service.update(patch),
                "把祖先挂到后代下会成环，遍历祖先链时会死循环");
    }

    @Test
    @DisplayName("挂到自己身上：拒绝")
    void reParentToSelfIsRejected() {
        Long id = service.insert(newService(null, "服务"));

        FeRsvService patch = new FeRsvService();
        patch.setId(id);
        patch.setParentId(id);
        assertThrows(ServiceException.class, () -> service.update(patch),
                "自己当自己的父节点，路径会拼成 /id/id/ 且祖先链自环");
    }

    @Test
    @DisplayName("有子服务时删除：拒绝，不留孤儿节点")
    void deleteParentWithChildrenIsRejected() {
        Long parentId = service.insert(newService(null, "分类A"));
        service.insert(newService(parentId, "子服务"));

        assertThrows(ServiceException.class, () -> service.deleteById(parentId),
                "删掉父节点会让子服务的 parent_id 指向已删记录，子树在查询里整片消失");
    }

    @Test
    @DisplayName("无子服务时删除：正常放行")
    void deleteLeafIsAllowed() {
        Long leafId = service.insert(newService(null, "叶子服务"));

        service.deleteById(leafId);

        assertEquals(1, serviceRepo.deletedIds.size(), "叶子服务应当可以被删除");
    }

    private static FeRsvService newService(Long parentId, String name) {
        FeRsvService s = new FeRsvService();
        s.setCode("SVC_" + System.nanoTime());
        s.setName(name);
        s.setServiceType("person");
        s.setParentId(parentId);
        return s;
    }

    // ===== 仓储替身 =====

    /**
     * 按 id 保存全部服务，insert 时模拟 MyBatis-Plus 的 ASSIGN_ID 主键回填。
     */
    private static class StubServiceRepository implements FeRsvServiceRepository {
        private final Map<Long, FeRsvService> table = new LinkedHashMap<>();
        private final List<Long> deletedIds = new ArrayList<>();
        private FeRsvService saved;
        private long sequence = 1000L;

        FeRsvService find(Long id) {
            return table.get(id);
        }

        @Override
        public FeRsvService selectById(Long id) {
            return id == null ? null : table.get(id);
        }

        @Override
        public FeRsvService selectByCode(String code) {
            return null;
        }

        @Override
        public List<FeRsvService> listPublishedByScene(Long sceneId) {
            return List.of();
        }

        @Override
        public List<FeRsvService> listByScene(Long sceneId) {
            return List.of();
        }

        @Override
        public List<FeRsvService> listPublished(Long sceneId, String bizForm, String keyword) {
            return List.of();
        }

        @Override
        public List<FeRsvService> listByParentId(Long parentId) {
            return table.values().stream()
                    .filter(s -> java.util.Objects.equals(s.getParentId(), parentId))
                    .toList();
        }

        @Override
        public List<FeRsvService> listByCategoryPrefix(String prefix) {
            return table.values().stream()
                    .filter(s -> s.getCategoryPath() != null && s.getCategoryPath().startsWith(prefix))
                    .toList();
        }

        @Override
        public boolean existsChild(Long parentId) {
            return table.values().stream().anyMatch(s -> java.util.Objects.equals(s.getParentId(), parentId));
        }

        @Override
        public PageResult<FeRsvService> selectPage(int pageNum, int pageSize, Long sceneId, String bizForm,
                                              String status, String keyword) {
            throw new UnsupportedOperationException("本测试不涉及分页");
        }

        @Override
        public int insert(FeRsvService row) {
            row.setId(++sequence);
            table.put(row.getId(), row);
            saved = row;
            return 1;
        }

        @Override
        public int update(FeRsvService row) {
            // 模拟 updateById：只覆盖非 null 字段
            FeRsvService current = table.get(row.getId());
            if (current == null) {
                return 0;
            }
            if (row.getName() != null) {
                current.setName(row.getName());
            }
            if (row.getParentId() != null) {
                current.setParentId(row.getParentId());
            }
            if (row.getCategoryPath() != null) {
                current.setCategoryPath(row.getCategoryPath());
            }
            saved = current;
            return 1;
        }

        @Override
        public int bumpVersion(Long id, Integer version) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            deletedIds.add(id);
            table.remove(id);
            return 1;
        }

        @Override
        public boolean existsByCode(String code, Long excludeId) {
            return false;
        }
    }

    private static class StubRuleRepository implements FeRsvServiceRuleRepository {
        @Override
        public List<FeRsvServiceRule> listByServiceId(Long serviceId) {
            return List.of();
        }

        @Override
        public List<FeRsvServiceRule> listByResourceId(Long serviceId, Long resourceId) {
            return List.of();
        }

        @Override
        public FeRsvServiceRule resolveEffective(Long serviceId, Long resourceId) {
            return null;
        }

        @Override
        public FeRsvServiceRule selectById(Long id) {
            return null;
        }

        @Override
        public int insert(FeRsvServiceRule rule) {
            return 1;
        }

        @Override
        public int update(FeRsvServiceRule rule) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public boolean existsByServiceId(Long serviceId) {
            return false;
        }
    }
}
