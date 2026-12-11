package org.flowengine.form.application.form.service;

import org.flowengine.form.domain.model.aggregate.AppClassify;
import org.flowengine.form.domain.repository.AppClassifyPermissionRepository;
import org.flowengine.form.domain.repository.AppClassifyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用分类应用服务纯规则的行为锁定（重构前先绿）。
 *
 * <p>锁住根节点判定（parentId 为 "0" 或 null）、权限类型分流（含未知类型丢弃、
 * null 类型 NPE 的存量语义）、保存缺省与权限类型码。规则收进实体后本测试不改断言。
 */
@Tag("dev")
class AppClassifyApplicationServiceLockTest {

    private AppClassifyRepository appClassifyRepository;
    private AppClassifyPermissionRepository appClassifyPermissionRepository;
    private AppClassifyApplicationService service;

    @BeforeEach
    void setUp() {
        appClassifyRepository = mock(AppClassifyRepository.class);
        appClassifyPermissionRepository = mock(AppClassifyPermissionRepository.class);
        service = new AppClassifyApplicationService(appClassifyRepository, appClassifyPermissionRepository);
    }

    private AppClassify classify(String id, String parentId) {
        AppClassify c = new AppClassify();
        c.setId(id);
        c.setParentId(parentId);
        c.setGroupName("分类" + id);
        return c;
    }

    private Map<String, Object> perm(String id, String type, String targetId, String targetName) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", id);
        m.put("permissionType", type);
        m.put("targetId", targetId);
        m.put("targetName", targetName);
        return m;
    }

    // ==================== findTreeList 根节点判定 ====================

    @Test
    @SuppressWarnings("unchecked")
    void 分类树_父id为null_取根节点() {
        when(appClassifyRepository.findAll()).thenReturn(List.of(
                classify("1", "0"), classify("2", null), classify("3", "1")));

        List<Map<String, Object>> tree = service.findTreeList(null, null);

        assertEquals(2, tree.size());
        List<Map<String, Object>> children = (List<Map<String, Object>>) tree.get(0).get("children");
        assertEquals(1, children.size());
        assertEquals("3", children.get(0).get("id"));
        // 无子级的根节点不挂 children 键
        assertFalse(tree.get(1).containsKey("children"));
    }

    @Test
    void 分类树_父id为0_取根节点() {
        when(appClassifyRepository.findAll()).thenReturn(List.of(
                classify("1", "0"), classify("2", null), classify("3", "1")));

        List<Map<String, Object>> tree = service.findTreeList(null, "0");

        assertEquals(2, tree.size());
    }

    @Test
    void 分类树_父id空白_按根节点处理() {
        when(appClassifyRepository.findAll()).thenReturn(List.of(
                classify("1", "0"), classify("3", "1")));

        List<Map<String, Object>> tree = service.findTreeList(null, "   ");

        assertEquals(1, tree.size());
        assertEquals("1", tree.get(0).get("id"));
    }

    @Test
    void 分类树_指定父id_取直接子级() {
        when(appClassifyRepository.findAll()).thenReturn(List.of(
                classify("1", "0"), classify("3", "1"), classify("4", "1"), classify("5", "3")));

        List<Map<String, Object>> tree = service.findTreeList(null, "1");

        assertEquals(2, tree.size());
        assertEquals("3", tree.get(0).get("id"));
        assertEquals("4", tree.get(1).get("id"));
    }

    // ==================== findById 权限分流 ====================

    @Test
    @SuppressWarnings("unchecked")
    void 分类详情_权限按类型分流() {
        when(appClassifyRepository.findById("c1")).thenReturn(classify("c1", "0"));
        when(appClassifyPermissionRepository.findPermissionsByClassifyId("c1")).thenReturn(List.of(
                perm("p1", "1", "u1", "张三"),
                perm("p2", "2", "d1", "部门"),
                perm("p3", "3", "r1", "角色")));

        Map<String, Object> result = service.findById("c1");

        assertEquals(1, ((List<Map<String, Object>>) result.get("useUserList")).size());
        assertEquals(1, ((List<Map<String, Object>>) result.get("useOfficeList")).size());
        assertEquals(1, ((List<Map<String, Object>>) result.get("useRoleList")).size());
        assertEquals("张三", ((List<Map<String, Object>>) result.get("useUserList")).get(0).get("targetName"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 分类详情_未知权限类型_丢弃() {
        when(appClassifyRepository.findById("c1")).thenReturn(classify("c1", "0"));
        when(appClassifyPermissionRepository.findPermissionsByClassifyId("c1")).thenReturn(List.of(
                perm("p1", "9", "x1", "未知")));

        Map<String, Object> result = service.findById("c1");

        assertTrue(((List<Map<String, Object>>) result.get("useUserList")).isEmpty());
        assertTrue(((List<Map<String, Object>>) result.get("useOfficeList")).isEmpty());
        assertTrue(((List<Map<String, Object>>) result.get("useRoleList")).isEmpty());
    }

    @Test
    void 分类详情_权限类型为null_抛NPE() {
        when(appClassifyRepository.findById("c1")).thenReturn(classify("c1", "0"));
        when(appClassifyPermissionRepository.findPermissionsByClassifyId("c1")).thenReturn(List.of(
                perm("p1", null, "x1", "未知")));

        // 存量语义：switch(null) 抛 NPE，逐字锁住不修
        assertThrows(NullPointerException.class, () -> service.findById("c1"));
    }

    @Test
    void 分类详情_无权限_不挂三个列表键() {
        when(appClassifyRepository.findById("c1")).thenReturn(classify("c1", "0"));
        when(appClassifyPermissionRepository.findPermissionsByClassifyId("c1")).thenReturn(List.of());

        Map<String, Object> result = service.findById("c1");

        assertFalse(result.containsKey("useUserList"));
        assertFalse(result.containsKey("useOfficeList"));
        assertFalse(result.containsKey("useRoleList"));
    }

    @Test
    void 分类详情_空白id_返回空map() {
        assertTrue(service.findById("  ").isEmpty());
        assertTrue(service.findById(null).isEmpty());
    }

    // ==================== save 缺省与权限类型码 ====================

    @Test
    void 保存_新增_id为带横杠UUID且缺省父级0() {
        Map<String, Object> data = new HashMap<>();
        data.put("groupName", "新分类");

        String error = service.save(data, "u1", "张三");

        assertNull(error);
        ArgumentCaptor<AppClassify> captor = ArgumentCaptor.forClass(AppClassify.class);
        verify(appClassifyRepository).save(captor.capture());
        AppClassify saved = captor.getValue();
        assertTrue(saved.getId().matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"));
        assertEquals("0", saved.getParentId());
        assertEquals(0, saved.getSort());
        assertEquals(0, saved.getTopping());
        assertEquals("1", saved.getPcShow());
        assertEquals("1", saved.getAppShow());
        assertEquals("张三", saved.getCreateBy());
    }

    @Test
    void 保存_父级空白_落0() {
        Map<String, Object> data = new HashMap<>();
        data.put("parentId", "   ");

        service.save(data, "u1", "张三");

        ArgumentCaptor<AppClassify> captor = ArgumentCaptor.forClass(AppClassify.class);
        verify(appClassifyRepository).save(captor.capture());
        assertEquals("0", captor.getValue().getParentId());
    }

    @Test
    void 保存_更新目标不存在_返回分类不存在() {
        when(appClassifyRepository.findById("c1")).thenReturn(null);
        Map<String, Object> data = new HashMap<>();
        data.put("id", "c1");

        assertEquals("分类不存在", service.save(data, "u1", "张三"));
        verify(appClassifyRepository, never()).save(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void 保存_权限三类型逐字写入() {
        Map<String, Object> data = new HashMap<>();
        data.put("useUserList", List.of(Map.of("id", 1, "name", "张三")));
        data.put("useOfficeList", List.of(Map.of("id", 2, "title", "部门")));
        data.put("useRoleList", List.of(Map.of("id", 3, "name", "角色")));

        service.save(data, "u1", "张三");

        ArgumentCaptor<List<Map<String, Object>>> captor = ArgumentCaptor.forClass(List.class);
        verify(appClassifyPermissionRepository).insertPermissions(captor.capture());
        List<Map<String, Object>> perms = captor.getValue();
        assertEquals(3, perms.size());
        assertEquals("1", perms.get(0).get("permissionType"));
        assertEquals("1", perms.get(0).get("targetId"));
        assertEquals("张三", perms.get(0).get("targetName"));
        assertEquals("2", perms.get(1).get("permissionType"));
        assertEquals("2", perms.get(1).get("targetId"));
        assertEquals("部门", perms.get(1).get("targetName"));
        assertEquals("3", perms.get(2).get("permissionType"));
        assertEquals("3", perms.get(2).get("targetId"));
        assertEquals("角色", perms.get(2).get("targetName"));
    }

    // ==================== delete 守卫 ====================

    @Test
    void 删除_存在子分类_返回false() {
        when(appClassifyRepository.countByParentId("c1")).thenReturn(1L);

        assertFalse(service.delete("c1"));
        verify(appClassifyRepository, never()).deleteById(anyString());
    }

    @Test
    void 删除_空白id_返回false() {
        assertFalse(service.delete("  "));
        assertFalse(service.delete(null));
    }
}