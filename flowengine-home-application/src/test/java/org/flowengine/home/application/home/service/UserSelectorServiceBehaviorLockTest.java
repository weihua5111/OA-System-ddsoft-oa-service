package org.flowengine.home.application.home.service;

import org.flowengine.domain.model.dept.aggregate.Dept;
import org.flowengine.domain.model.user.aggregate.User;
import org.flowengine.domain.model.user.value.UserStatus;
import org.flowengine.domain.repository.dept.DeptRepository;
import org.flowengine.domain.repository.user.UserRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 用户选择器服务行为锁定测试（重构前先写先绿，home 域首批测试）。
 *
 * <p>锁定公共入口的<b>当前</b>行为：type 前缀路由口径（startsWith 而非精确匹配）、
 * 非法 ID 的 NumberFormatException 文案、关键词过滤的 isEmpty 口径（空白串仍参与过滤）、
 * 手机号用 lowercase 关键词匹配原始值的存量不对称、行字段默认值（null→""/0L）、
 * 分页越界与负页码的存量表现。规则搬进领域值对象后本文件一行不改，仍须全绿。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class UserSelectorServiceBehaviorLockTest {

    private static final String UID = "u1";

    @Mock
    private UserRepository userRepository;
    @Mock
    private DeptRepository deptRepository;
    @Mock
    private UserGroupService userGroupService;
    @Mock
    private UserFavoriteService userFavoriteService;
    @Mock
    private UserOftenService userOftenService;

    private UserSelectorService service() {
        return new UserSelectorService(userRepository, deptRepository,
                userGroupService, userFavoriteService, userOftenService);
    }

    private User user(Long id, String userName, String nickName, UserStatus status, Long deptId) {
        return User.builder().id(id).userName(userName).nickName(nickName)
                .status(status).deptId(deptId).build();
    }

    // ==================== type 路由 ====================

    @Test
    void 路由_often前缀透传常用服务() {
        Map<String, Object> expected = new HashMap<>();
        when(userOftenService.getOftenUsers(UID, "kw", 2, 10)).thenReturn(expected);
        assertSame(expected, service().getUserList(UID, "$often", "kw", 2, 10));
        // startsWith 口径：带后缀仍命中常用
        assertSame(expected, service().getUserList(UID, "$often:extra", "kw", 2, 10));
    }

    @Test
    void 路由_fav前缀透传收藏服务() {
        Map<String, Object> expected = new HashMap<>();
        when(userFavoriteService.getFavorites(UID, "kw", 1, 20)).thenReturn(expected);
        assertSame(expected, service().getUserList(UID, "$fav", "kw", 1, 20));
        assertSame(expected, service().getUserList(UID, "$favorite", "kw", 1, 20));
    }

    @Test
    void 路由_grp前缀解析组ID透传分组服务() {
        Map<String, Object> expected = new HashMap<>();
        when(userGroupService.getGroupUsers(12L, "kw", 1, 20)).thenReturn(expected);
        assertSame(expected, service().getUserList(UID, "$grp:12", "kw", 1, 20));
    }

    @Test
    void 路由_dept前缀解析部门ID走部门查询() {
        when(userRepository.findByDeptId(10L)).thenReturn(List.of(
                user(1L, "zhangsan", "张三", UserStatus.NORMAL, 10L)));
        when(deptRepository.findById(10L)).thenReturn(Optional.of(new Dept(10L, "研发部")));
        Map<String, Object> result = service().getUserList(UID, "$dept:10", null, 1, 20);
        assertEquals(1, result.get("total"));
        verify(userRepository).findByDeptId(10L);
        verifyNoInteractions(userOftenService, userFavoriteService, userGroupService);
    }

    @Test
    void 路由_空串与未知类型走全员搜索() {
        when(userRepository.findAllByStatus("0")).thenReturn(List.of(
                user(1L, "zhangsan", "张三", UserStatus.NORMAL, 10L)));
        when(deptRepository.findById(10L)).thenReturn(Optional.empty());
        Map<String, Object> result = service().getUserList(UID, "", null, 1, 20);
        assertEquals(1, result.get("total"));
        Map<String, Object> result2 = service().getUserList(UID, "abc", null, 1, 20);
        assertEquals(1, result2.get("total"));
    }

    @Test
    void 路由_null类型抛NullPointerException() {
        assertThrows(NullPointerException.class, () -> service().getUserList(UID, null, null, 1, 20));
    }

    @Test
    void 路由_grp非法ID抛NumberFormatException文案逐字() {
        NumberFormatException e = assertThrows(NumberFormatException.class,
                () -> service().getUserList(UID, "$grp:abc", null, 1, 20));
        assertEquals("For input string: \"abc\"", e.getMessage());
    }

    @Test
    void 路由_dept空ID抛NumberFormatException文案逐字() {
        NumberFormatException e = assertThrows(NumberFormatException.class,
                () -> service().getUserList(UID, "$dept:", null, 1, 20));
        assertEquals("For input string: \"\"", e.getMessage());
    }

    // ==================== 部门用户查询 ====================

    @Test
    @SuppressWarnings("unchecked")
    void 部门查询_过滤停用且行字段默认值锁定() {
        User full = User.builder().id(1L).userName("zhangsan").nickName("张三")
                .status(UserStatus.NORMAL).deptId(10L).avatar("a.png").build();
        User bare = user(2L, null, null, UserStatus.NORMAL, null);
        User disabled = user(3L, "lisi", "李四", UserStatus.DISABLED, 10L);
        when(userRepository.findByDeptId(10L)).thenReturn(List.of(full, bare, disabled));
        when(deptRepository.findById(10L)).thenReturn(Optional.of(new Dept(10L, "研发部")));

        Map<String, Object> result = service().getUserList(UID, "$dept:10", null, 1, 20);
        assertEquals(2, result.get("total"));
        assertEquals(1, result.get("pageNo"));
        assertEquals(20, result.get("pageSize"));
        List<Map<String, Object>> list = (List<Map<String, Object>>) result.get("list");
        Map<String, Object> row1 = list.get(0);
        assertEquals(1L, row1.get("userId"));
        assertEquals("zhangsan", row1.get("userName"));
        assertEquals("张三", row1.get("nickName"));
        assertEquals(10L, row1.get("deptId"));
        assertEquals("研发部", row1.get("deptName"));
        assertEquals("a.png", row1.get("avatar"));
        assertEquals("dept", row1.get("type"));
        Map<String, Object> row2 = list.get(1);
        assertEquals("", row2.get("userName"));
        assertEquals("", row2.get("nickName"));
        assertEquals(0L, row2.get("deptId"));
        assertEquals("", row2.get("deptName"));
        assertEquals("", row2.get("avatar"));
    }

    @Test
    void 部门查询_关键词大小写不敏感匹配账号或昵称() {
        when(userRepository.findByDeptId(10L)).thenReturn(List.of(
                user(1L, "ZhangSan", "张三", UserStatus.NORMAL, 10L),
                user(2L, "lisi", "LiSi", UserStatus.NORMAL, 10L),
                user(3L, "wangwu", "王五", UserStatus.NORMAL, 10L)));
        when(deptRepository.findById(10L)).thenReturn(Optional.empty());
        Map<String, Object> result = service().getUserList(UID, "$dept:10", "LISI", 1, 20);
        assertEquals(1, result.get("total"));
    }

    @Test
    void 部门查询_空白关键词仍参与过滤_isEmpty口径() {
        when(userRepository.findByDeptId(10L)).thenReturn(List.of(
                user(1L, "zhang san", "张三", UserStatus.NORMAL, 10L),
                user(2L, "lisi", "李四", UserStatus.NORMAL, 10L)));
        when(deptRepository.findById(10L)).thenReturn(Optional.empty());
        // " " 非 empty，按字面空格过滤：只有账号含空格的命中
        Map<String, Object> result = service().getUserList(UID, "$dept:10", " ", 1, 20);
        assertEquals(1, result.get("total"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 部门查询_分页越界返回空列表但total保留() {
        when(userRepository.findByDeptId(10L)).thenReturn(List.of(
                user(1L, "a", "甲", UserStatus.NORMAL, 10L),
                user(2L, "b", "乙", UserStatus.NORMAL, 10L)));
        Map<String, Object> result = service().getUserList(UID, "$dept:10", null, 3, 10);
        assertEquals(2, result.get("total"));
        assertTrue(((List<Map<String, Object>>) result.get("list")).isEmpty());
    }

    @Test
    void 部门查询_负页码抛IndexOutOfBounds存量口径() {
        when(userRepository.findByDeptId(10L)).thenReturn(List.of(
                user(1L, "a", "甲", UserStatus.NORMAL, 10L)));
        assertThrows(IndexOutOfBoundsException.class,
                () -> service().getUserList(UID, "$dept:10", null, 0, 10));
    }

    // ==================== 全员搜索 ====================

    @Test
    @SuppressWarnings("unchecked")
    void 搜索_匹配账号昵称手机号且type为user() {
        User u1 = User.builder().id(1L).userName("zhangsan").nickName("张三")
                .status(UserStatus.NORMAL).deptId(10L).phonenumber("13800000000").build();
        User u2 = User.builder().id(2L).userName("lisi").nickName("李四")
                .status(UserStatus.NORMAL).phonenumber("13911111111").build();
        when(userRepository.findAllByStatus("0")).thenReturn(List.of(u1, u2));

        Map<String, Object> result = service().getUserList(UID, "", "13911", 1, 20);
        assertEquals(1, result.get("total"));
        List<Map<String, Object>> list = (List<Map<String, Object>>) result.get("list");
        Map<String, Object> row = list.get(0);
        assertEquals("user", row.get("type"));
        assertEquals("13911111111", row.get("phonenumber"));
        assertEquals("", row.get("avatar"));
        assertEquals(0L, row.get("deptId"));
        assertEquals("", row.get("deptName"));
    }

    @Test
    void 搜索_手机号用lowercase关键词匹配原始值存量不对称() {
        User lowerPhone = User.builder().id(1L).userName("a").nickName("甲")
                .status(UserStatus.NORMAL).phonenumber("138abc").build();
        User upperPhone = User.builder().id(2L).userName("b").nickName("乙")
                .status(UserStatus.NORMAL).phonenumber("138ABC").build();
        when(userRepository.findAllByStatus("0")).thenReturn(List.of(lowerPhone, upperPhone));
        // 关键词 "ABC" 先 lowercase 成 "abc"，手机号原样 contains：只有小写手机号命中
        Map<String, Object> result = service().getUserList(UID, "", "ABC", 1, 20);
        assertEquals(1, result.get("total"));
    }

    @Test
    void 搜索_null关键词返回全部有效用户() {
        when(userRepository.findAllByStatus("0")).thenReturn(List.of(
                user(1L, "a", "甲", UserStatus.NORMAL, null),
                user(2L, "b", "乙", UserStatus.NORMAL, null)));
        Map<String, Object> result = service().getUserList(UID, "", null, 1, 20);
        assertEquals(2, result.get("total"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 搜索_分页截取与total口径() {
        when(userRepository.findAllByStatus("0")).thenReturn(List.of(
                user(1L, "a", "甲", UserStatus.NORMAL, null),
                user(2L, "b", "乙", UserStatus.NORMAL, null),
                user(3L, "c", "丙", UserStatus.NORMAL, null)));
        Map<String, Object> result = service().getUserList(UID, "", null, 2, 2);
        assertEquals(3, result.get("total"));
        List<Map<String, Object>> list = (List<Map<String, Object>>) result.get("list");
        assertEquals(1, list.size());
        assertEquals(3L, list.get(0).get("userId"));
    }

    // ==================== 部门树 ====================

    @Test
    @SuppressWarnings("unchecked")
    void 部门树_分组非空时挂收藏分组节点且顺序固定() {
        Map<String, Object> g1 = new HashMap<>();
        g1.put("id", 1L);
        g1.put("groupName", "好友");
        g1.put("userCount", 3);
        when(userGroupService.getGroupListWithCount(UID)).thenReturn(List.of(g1));
        when(userOftenService.getOftenCount(UID)).thenReturn(5);
        when(userRepository.findAllByStatus("0")).thenReturn(List.of());

        List<Map<String, Object>> tree = service().getDeptTree(UID);
        assertEquals(3, tree.size());
        Map<String, Object> grp = tree.get(0);
        assertEquals("$grp", grp.get("key"));
        assertEquals("收藏分组", grp.get("title"));
        List<Map<String, Object>> children = (List<Map<String, Object>>) grp.get("children");
        assertEquals("$grp:1", children.get(0).get("key"));
        assertEquals("好友", children.get(0).get("title"));
        assertEquals(3, children.get(0).get("count"));
        assertEquals("$often", tree.get(1).get("key"));
        assertEquals("常用联系人", tree.get(1).get("title"));
        assertEquals(5, tree.get(1).get("count"));
        assertEquals("$dept", tree.get(2).get("key"));
        assertEquals("部门", tree.get(2).get("title"));
    }

    @Test
    void 部门树_分组为空时不挂分组节点() {
        when(userGroupService.getGroupListWithCount(UID)).thenReturn(List.of());
        when(userOftenService.getOftenCount(UID)).thenReturn(0);
        when(userRepository.findAllByStatus("0")).thenReturn(List.of());
        List<Map<String, Object>> tree = service().getDeptTree(UID);
        assertEquals(2, tree.size());
        assertEquals("$often", tree.get(0).get("key"));
        assertEquals("$dept", tree.get(1).get("key"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 部门树_部门按有效用户去重且名称缺失落空串() {
        when(userGroupService.getGroupListWithCount(UID)).thenReturn(List.of());
        when(userOftenService.getOftenCount(UID)).thenReturn(0);
        when(userRepository.findAllByStatus("0")).thenReturn(List.of(
                user(1L, "a", "甲", UserStatus.NORMAL, 10L),
                user(2L, "b", "乙", UserStatus.NORMAL, 10L),
                user(3L, "c", "丙", UserStatus.NORMAL, null),
                user(4L, "d", "丁", UserStatus.NORMAL, 20L)));
        when(deptRepository.findById(10L)).thenReturn(Optional.of(new Dept(10L, "研发部")));
        when(deptRepository.findById(20L)).thenReturn(Optional.empty());

        List<Map<String, Object>> tree = service().getDeptTree(UID);
        List<Map<String, Object>> depts = (List<Map<String, Object>>) tree.get(1).get("children");
        assertEquals(2, depts.size());
        Map<String, Map<String, Object>> byKey = new HashMap<>();
        for (Map<String, Object> d : depts) {
            byKey.put((String) d.get("key"), d);
        }
        assertEquals("研发部", byKey.get("$dept:10").get("title"));
        assertEquals("", byKey.get("$dept:20").get("title"));
    }

    // ==================== 在线统计 ====================

    @Test
    void 在线统计_恒为零值桩() {
        Map<String, Object> stats = service().getOnlineStats();
        assertEquals(0, stats.get("totalOnline"));
        assertEquals(0, stats.get("totalUsers"));
        assertEquals("0%", stats.get("onlineRate"));
        verifyNoInteractions(userRepository, deptRepository);
    }
}