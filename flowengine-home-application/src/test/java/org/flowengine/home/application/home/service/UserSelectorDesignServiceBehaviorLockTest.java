package org.flowengine.home.application.home.service;

import org.flowengine.domain.model.dept.aggregate.Dept;
import org.flowengine.domain.model.user.aggregate.User;
import org.flowengine.domain.model.user.value.UserGender;
import org.flowengine.domain.model.user.value.UserStatus;
import org.flowengine.domain.repository.dept.DeptRepository;
import org.flowengine.domain.repository.user.UserRepository;
import org.flowengine.home.domain.model.home.view.UserFavoriteSummary;
import org.flowengine.home.domain.model.home.view.UserOftenSummary;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 设计端用户选择器行为锁定测试（重构前先写先绿，home 域首批测试）。
 *
 * <p>锁定公共入口的<b>当前</b>行为：$often/$favorite 精确匹配（区别于运行时前缀路由）、
 * 缓存命中/未命中/回填三条路径的副作用顺序、ID 解析的 trim 与忽略口径、
 * 关键词 isBlank 口径、页大小非正回落 20、页码小于 1 按第一页、
 * dept 路径记录映射丢失 username/nickname 的存量表现、组织树 num 自底向上累计。
 * 规则搬进领域值对象后本文件一行不改，仍须全绿。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class UserSelectorDesignServiceBehaviorLockTest {

    private static final String UID = "u1";

    @Mock
    private UserSelectorService userSelectorService;
    @Mock
    private UserOftenService userOftenService;
    @Mock
    private UserFavoriteService userFavoriteService;
    @Mock
    private UserSelectorCacheService cacheService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private DeptRepository deptRepository;

    private UserSelectorDesignService service() {
        return new UserSelectorDesignService(userSelectorService, userOftenService,
                userFavoriteService, cacheService, userRepository, deptRepository);
    }

    private User user(Long id, String userName, String nickName) {
        return User.builder().id(id).userName(userName).nickName(nickName)
                .status(UserStatus.NORMAL).build();
    }

    private UserOftenSummary oftenSummary(String oftenUserId) {
        return new UserOftenSummary(1L, oftenUserId, "冗余名", 1, null,
                "un", "nn", null, null, null);
    }

    private UserFavoriteSummary favoriteSummary(String favoriteUserId) {
        return new UserFavoriteSummary(1L, favoriteUserId, "冗余名",
                "un", "nn", null, null, null, null);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> data(Map<String, Object> result) {
        return (List<Map<String, Object>>) result.get("data");
    }

    // ==================== 缓存命中路径 ====================

    @Test
    void 缓存命中_按缓存顺序批量取人并内存分页() {
        when(cacheService.getIds(UID, false)).thenReturn(List.of("2", "1", "3"));
        when(cacheService.shouldBackfill(UID, false)).thenReturn(false);
        when(userRepository.findByIds(Set.of(1L, 2L, 3L))).thenReturn(List.of(
                user(1L, "a", "甲"), user(2L, "b", "乙")));

        Map<String, Object> page1 = service().getUserList(UID, "$often", null, null, 1, 1);
        assertEquals(2, page1.get("total"));
        assertEquals(2L, data(page1).get(0).get("id"));
        Map<String, Object> page2 = service().getUserList(UID, "$often", null, null, 2, 1);
        assertEquals(1L, data(page2).get(0).get("id"));
    }

    @Test
    void 缓存命中_非法重复与null的ID忽略且trim() {
        List<String> ids = new ArrayList<>();
        ids.add("1");
        ids.add(" 2 ");
        ids.add("x");
        ids.add("1");
        ids.add(null);
        when(cacheService.getIds(UID, false)).thenReturn(ids);
        when(cacheService.shouldBackfill(UID, false)).thenReturn(false);
        when(userRepository.findByIds(Set.of(1L, 2L))).thenReturn(List.of(
                user(1L, "a", "甲"), user(2L, "b", "乙")));

        Map<String, Object> result = service().getUserList(UID, "$often", null, null, 1, 20);
        assertEquals(2, result.get("total"));
    }

    @Test
    void 缓存命中_关键词按账号昵称过滤大小写不敏感() {
        when(cacheService.getIds(UID, false)).thenReturn(List.of("1", "2"));
        when(cacheService.shouldBackfill(UID, false)).thenReturn(false);
        when(userRepository.findByIds(Set.of(1L, 2L))).thenReturn(List.of(
                user(1L, "ZhangSan", "张三"), user(2L, "lisi", "李四")));

        Map<String, Object> result = service().getUserList(UID, "$often", "ZHANG", null, 1, 20);
        assertEquals(1, result.get("total"));
        assertEquals(1L, data(result).get(0).get("id"));
    }

    @Test
    void 缓存命中_空白关键词不过滤_isBlank口径() {
        when(cacheService.getIds(UID, false)).thenReturn(List.of("1", "2"));
        when(cacheService.shouldBackfill(UID, false)).thenReturn(false);
        when(userRepository.findByIds(Set.of(1L, 2L))).thenReturn(List.of(
                user(1L, "a", "甲"), user(2L, "b", "乙")));

        Map<String, Object> result = service().getUserList(UID, "$often", "  ", null, 1, 20);
        assertEquals(2, result.get("total"));
    }

    @Test
    void 缓存命中_页大小非正回落20() {
        List<String> ids = LongStream.rangeClosed(1, 25).mapToObj(String::valueOf).toList();
        List<User> users = LongStream.rangeClosed(1, 25).mapToObj(i -> user(i, "u" + i, "用户" + i)).toList();
        when(cacheService.getIds(UID, false)).thenReturn(ids);
        when(cacheService.shouldBackfill(UID, false)).thenReturn(false);
        when(userRepository.findByIds(anySet())).thenReturn(users);

        Map<String, Object> result = service().getUserList(UID, "$often", null, null, 1, 0);
        assertEquals(25, result.get("total"));
        assertEquals(20, data(result).size());
    }

    @Test
    void 缓存命中_页码小于1按第一页() {
        when(cacheService.getIds(UID, false)).thenReturn(List.of("1", "2"));
        when(cacheService.shouldBackfill(UID, false)).thenReturn(false);
        when(userRepository.findByIds(Set.of(1L, 2L))).thenReturn(List.of(
                user(1L, "a", "甲"), user(2L, "b", "乙")));

        Map<String, Object> result = service().getUserList(UID, "$often", null, null, 0, 1);
        assertEquals(1L, data(result).get(0).get("id"));
    }

    @Test
    void 缓存命中_越界页返回空数据但total保留() {
        when(cacheService.getIds(UID, false)).thenReturn(List.of("1", "2"));
        when(cacheService.shouldBackfill(UID, false)).thenReturn(false);
        when(userRepository.findByIds(Set.of(1L, 2L))).thenReturn(List.of(
                user(1L, "a", "甲"), user(2L, "b", "乙")));

        Map<String, Object> result = service().getUserList(UID, "$often", null, null, 5, 10);
        assertEquals(2, result.get("total"));
        assertTrue(data(result).isEmpty());
    }

    @Test
    void 缓存命中_favorite精确匹配走收藏缓存() {
        when(cacheService.getIds(UID, true)).thenReturn(List.of("1"));
        when(cacheService.shouldBackfill(UID, true)).thenReturn(false);
        when(userRepository.findByIds(Set.of(1L))).thenReturn(List.of(user(1L, "a", "甲")));

        Map<String, Object> result = service().getUserList(UID, "$favorite", null, null, 1, 20);
        assertEquals(1, result.get("total"));
        verify(cacheService).getIds(UID, true);
    }

    @Test
    void 缓存命中_id非精确匹配走普通搜索() {
        Map<String, Object> expected = new HashMap<>();
        expected.put("total", 3);
        expected.put("list", List.of());
        when(userSelectorService.getUserList(UID, "", "kw", 1, 20)).thenReturn(expected);

        Map<String, Object> result = service().getUserList(UID, "$favoriteX", "kw", null, 1, 20);
        assertEquals(3, result.get("total"));
        Map<String, Object> result2 = service().getUserList(UID, "$oftenX", "kw", null, 1, 20);
        assertEquals(3, result2.get("total"));
        verifyNoInteractions(cacheService);
    }

    // ==================== 缓存未命中路径 ====================

    @Test
    void 缓存未命中_回源常用服务取全集并回填缓存() {
        when(cacheService.getIds(UID, false)).thenReturn(null);
        Map<String, Object> source = new HashMap<>();
        List<Object> list = new ArrayList<>();
        list.add(oftenSummary("1"));
        list.add(oftenSummary("2"));
        list.add(oftenSummary(null));
        list.add(Map.of("other", "x"));
        source.put("list", list);
        when(userOftenService.getOftenUsers(UID, null, 1, 200)).thenReturn(source);
        when(userRepository.findByIds(Set.of(1L, 2L))).thenReturn(List.of(
                user(1L, "a", "甲"), user(2L, "b", "乙")));

        Map<String, Object> result = service().getUserList(UID, "$often", null, null, 1, 20);
        assertEquals(2, result.get("total"));
        verify(cacheService).setIds(UID, false, List.of("1", "2"));
        verify(cacheService).markBackfilled(UID, false);
    }

    @Test
    void 缓存未命中_收藏回源收藏服务并回填缓存() {
        when(cacheService.getIds(UID, true)).thenReturn(null);
        Map<String, Object> source = new HashMap<>();
        source.put("list", List.of(favoriteSummary("7")));
        when(userFavoriteService.getFavorites(UID, null, 1, 200)).thenReturn(source);
        when(userRepository.findByIds(Set.of(7L))).thenReturn(List.of(user(7L, "g", "庚")));

        Map<String, Object> result = service().getUserList(UID, "$favorite", null, null, 1, 20);
        assertEquals(1, result.get("total"));
        verify(cacheService).setIds(UID, true, List.of("7"));
        verify(cacheService).markBackfilled(UID, true);
    }

    // ==================== 缓存命中后的数据库回填 ====================

    @Test
    void 回填_补写数据库缺失名单且昵称空白回落账号() {
        when(cacheService.getIds(UID, false)).thenReturn(List.of("1", "2", "x", "3"));
        when(cacheService.shouldBackfill(UID, false)).thenReturn(true);
        when(userOftenService.getAllUserIds(UID)).thenReturn(List.of("1"));
        when(userRepository.findByIds(Set.of(1L, 2L, 3L))).thenReturn(List.of(
                user(1L, "a", "甲"), user(2L, "b", "乙"), user(3L, "c", " ")));

        Map<String, Object> result = service().getUserList(UID, "$often", null, null, 1, 20);
        assertEquals(3, result.get("total"));
        verify(userOftenService).addOftenUser(UID, "2", "乙", UID);
        verify(userOftenService).addOftenUser(UID, "3", "c", UID);
        verify(userOftenService, never()).addOftenUser(eq(UID), eq("1"), anyString(), eq(UID));
        verify(userOftenService, never()).addOftenUser(eq(UID), eq("x"), anyString(), eq(UID));
        verify(cacheService).markBackfilled(UID, false);
    }

    @Test
    void 回填_单条失败不影响其余记录与查询() {
        when(cacheService.getIds(UID, false)).thenReturn(List.of("2", "3"));
        when(cacheService.shouldBackfill(UID, false)).thenReturn(true);
        when(userOftenService.getAllUserIds(UID)).thenReturn(List.of());
        when(userRepository.findByIds(Set.of(2L, 3L))).thenReturn(List.of(
                user(2L, "b", "乙"), user(3L, "c", "丙")));
        doThrow(new RuntimeException("db down")).when(userOftenService)
                .addOftenUser(UID, "2", "乙", UID);

        Map<String, Object> result = service().getUserList(UID, "$often", null, null, 1, 20);
        assertEquals(2, result.get("total"));
        verify(userOftenService).addOftenUser(UID, "3", "丙", UID);
        verify(cacheService).markBackfilled(UID, false);
    }

    @Test
    void 回填_带空格ID被跳过_回填口径不trim() {
        when(cacheService.getIds(UID, false)).thenReturn(List.of(" 2"));
        when(cacheService.shouldBackfill(UID, false)).thenReturn(true);
        when(userOftenService.getAllUserIds(UID)).thenReturn(List.of());
        when(userRepository.findByIds(Set.of(2L))).thenReturn(List.of(user(2L, "b", "乙")));

        // parseIds trim 后能取到人，但回填用原始串 Long.valueOf(" 2") 抛 NFE 被跳过
        Map<String, Object> result = service().getUserList(UID, "$often", null, null, 1, 20);
        assertEquals(1, result.get("total"));
        verify(userOftenService, never()).addOftenUser(anyString(), anyString(), anyString(), anyString());
        verify(cacheService).markBackfilled(UID, false);
    }

    @Test
    void 回填_已标记则不再比对数据库() {
        when(cacheService.getIds(UID, false)).thenReturn(List.of("1"));
        when(cacheService.shouldBackfill(UID, false)).thenReturn(false);
        when(userRepository.findByIds(Set.of(1L))).thenReturn(List.of(user(1L, "a", "甲")));

        service().getUserList(UID, "$often", null, null, 1, 20);
        verify(userOftenService, never()).getAllUserIds(anyString());
        verify(cacheService, never()).markBackfilled(UID, false);
    }

    @Test
    void 回填_收藏名单走收藏服务() {
        when(cacheService.getIds(UID, true)).thenReturn(List.of("5"));
        when(cacheService.shouldBackfill(UID, true)).thenReturn(true);
        when(userFavoriteService.getAllUserIds(UID)).thenReturn(List.of());
        when(userRepository.findByIds(Set.of(5L))).thenReturn(List.of(user(5L, "e", "戊")));

        service().getUserList(UID, "$favorite", null, null, 1, 20);
        verify(userFavoriteService).addFavorite(UID, "5", "戊", UID);
        verify(cacheService).markBackfilled(UID, true);
    }

    // ==================== 普通搜索与部门路径 ====================

    @Test
    void 部门路径_过滤停用且记录映射丢失username为存量口径() {
        User full = User.builder().id(1L).userName("zhangsan").nickName("张三")
                .status(UserStatus.NORMAL).deptId(10L).phonenumber("13800000000")
                .email("z@x.com").avatar("a.png").build();
        User disabled = User.builder().id(2L).userName("lisi").nickName("李四")
                .status(UserStatus.DISABLED).deptId(10L).build();
        when(userRepository.findByDeptId(10L)).thenReturn(List.of(full, disabled));
        when(deptRepository.findById(10L)).thenReturn(Optional.of(new Dept(10L, "研发部")));

        Map<String, Object> result = service().getUserList(UID, "x", null, 10L, 1, 20);
        assertEquals(1, result.get("total"));
        Map<String, Object> row = data(result).get(0);
        // toSimpleMap 写 username/nickname，toRecord 读 userName/nickName：存量键名错位，锁住不修
        assertEquals("1", row.get("id"));
        assertEquals("1", row.get("userId"));
        assertNull(row.get("username"));
        assertNull(row.get("nickname"));
        assertNull(row.get("name"));
        assertEquals("13800000000", row.get("phonenumber"));
        assertEquals("z@x.com", row.get("email"));
        assertEquals("a.png", row.get("avatar"));
        assertEquals(10L, row.get("deptId"));
        assertEquals("研发部", row.get("deptName"));
    }

    @Test
    void 部门路径_空白关键词不过滤_isBlank口径() {
        when(userRepository.findByDeptId(10L)).thenReturn(List.of(
                user(1L, "a", "甲"), user(2L, "b", "乙")));

        Map<String, Object> result = service().getUserList(UID, "x", "  ", 10L, 1, 20);
        assertEquals(2, result.get("total"));
    }

    @Test
    void 部门路径_负页码抛IndexOutOfBounds存量口径() {
        when(userRepository.findByDeptId(10L)).thenReturn(List.of(user(1L, "a", "甲")));
        assertThrows(IndexOutOfBoundsException.class,
                () -> service().getUserList(UID, "x", null, 10L, 0, 10));
    }

    @Test
    void 普通搜索_记录映射与total透传() {
        Map<String, Object> source = new HashMap<>();
        Map<String, Object> row1 = new HashMap<>();
        row1.put("userId", 5L);
        row1.put("userName", "zhangsan");
        row1.put("nickName", "张三");
        row1.put("phonenumber", "138");
        row1.put("email", "z@x.com");
        row1.put("avatar", "a.png");
        row1.put("deptId", 10L);
        row1.put("deptName", "研发部");
        Map<String, Object> row2 = new HashMap<>();
        row2.put("userId", 6L);
        row2.put("userName", "lisi");
        row2.put("nickName", "");
        source.put("list", List.of(row1, row2));
        source.put("total", 7);
        when(userSelectorService.getUserList(UID, "", "kw", 1, 20)).thenReturn(source);

        Map<String, Object> result = service().getUserList(UID, "x", "kw", null, 1, 20);
        assertEquals(7, result.get("total"));
        Map<String, Object> r1 = data(result).get(0);
        assertEquals("5", r1.get("id"));
        assertEquals("5", r1.get("userId"));
        assertEquals("zhangsan", r1.get("username"));
        assertEquals("张三", r1.get("nickname"));
        assertEquals("张三", r1.get("name"));
        assertEquals("138", r1.get("phonenumber"));
        assertEquals("研发部", r1.get("deptName"));
        Map<String, Object> r2 = data(result).get(1);
        assertEquals("lisi", r2.get("name"));
    }

    @Test
    void 普通搜索_缺total落0缺list落空() {
        when(userSelectorService.getUserList(UID, "", null, 1, 20)).thenReturn(new HashMap<>());
        Map<String, Object> result = service().getUserList(UID, "x", null, null, 1, 20);
        assertEquals(0, result.get("total"));
        assertTrue(data(result).isEmpty());
    }

    // ==================== 组织树 ====================

    @Test
    @SuppressWarnings("unchecked")
    void 组织树_num自底向上累计含子部门() {
        Dept d1 = new Dept(1L, "总部");
        Dept d2 = new Dept(2L, "研发部");
        d2.setParentId(1L);
        Dept d3 = new Dept(3L, "平台组");
        d3.setParentId(2L);
        when(deptRepository.findAllEffective()).thenReturn(List.of(d1, d2, d3));
        User u1 = User.builder().id(1L).userName("a").nickName("甲")
                .status(UserStatus.NORMAL).deptId(1L).gender(UserGender.MALE).build();
        User u2 = User.builder().id(2L).userName("b").nickName("乙")
                .status(UserStatus.NORMAL).deptId(2L).build();
        User u3 = User.builder().id(3L).userName("c").nickName("丙")
                .status(UserStatus.NORMAL).deptId(2L).build();
        User u4 = User.builder().id(4L).userName("d").nickName("丁")
                .status(UserStatus.NORMAL).deptId(3L).build();
        User noDept = user(5L, "e", "戊");
        when(userRepository.findAllByStatus("0")).thenReturn(List.of(u1, u2, u3, u4, noDept));
        when(deptRepository.findById(1L)).thenReturn(Optional.of(d1));
        when(deptRepository.findById(2L)).thenReturn(Optional.of(d2));
        when(deptRepository.findById(3L)).thenReturn(Optional.of(d3));

        List<Map<String, Object>> tree = service().getTree();
        assertEquals(1, tree.size());
        Map<String, Object> root = tree.get(0);
        assertEquals("$dept", root.get("key"));
        assertEquals("Organization", root.get("name"));
        assertEquals(4, root.get("num"));
        List<Map<String, Object>> roots = (List<Map<String, Object>>) root.get("children");
        Map<String, Object> n1 = roots.get(0);
        assertEquals("1", n1.get("key"));
        assertEquals(4, n1.get("num"));
        List<Map<String, Object>> n1Users = (List<Map<String, Object>>) n1.get("users");
        assertEquals(1, n1Users.size());
        assertSame(n1Users, n1.get("list"));
        Map<String, Object> uRow = n1Users.get(0);
        assertEquals(1L, uRow.get("id"));
        assertEquals("甲", uRow.get("name"));
        assertEquals("0", uRow.get("sex"));
        assertEquals("总部", uRow.get("deptName"));
        List<Map<String, Object>> n1Children = (List<Map<String, Object>>) n1.get("children");
        Map<String, Object> n2 = n1Children.get(0);
        assertEquals(3, n2.get("num"));
        List<Map<String, Object>> n2Users = (List<Map<String, Object>>) n2.get("users");
        assertNull(n2Users.get(0).get("sex"));
        List<Map<String, Object>> n2Children = (List<Map<String, Object>>) n2.get("children");
        assertEquals(1, n2Children.get(0).get("num"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 组织树_父部门缺失的节点挂根() {
        Dept d1 = new Dept(1L, "总部");
        Dept orphan = new Dept(2L, "游离部门");
        orphan.setParentId(99L);
        when(deptRepository.findAllEffective()).thenReturn(List.of(d1, orphan));
        when(userRepository.findAllByStatus("0")).thenReturn(List.of());

        List<Map<String, Object>> tree = service().getTree();
        List<Map<String, Object>> roots = (List<Map<String, Object>>) tree.get(0).get("children");
        assertEquals(2, roots.size());
        assertEquals(0, tree.get(0).get("num"));
    }

    // ==================== 名单整体替换 ====================

    @Test
    void 替换常用_先落库后刷缓存并标记() {
        List<String> ids = List.of("1", "2");
        service().setOftenUsers(UID, ids);
        InOrder order = inOrder(userOftenService, cacheService);
        order.verify(userOftenService).setOftenUsers(UID, ids, UID);
        order.verify(cacheService).setIds(UID, false, ids);
        order.verify(cacheService).markBackfilled(UID, false);
    }

    @Test
    void 替换收藏_先落库后刷缓存并标记() {
        List<String> ids = List.of("3");
        service().setFavoriteUsers(UID, ids);
        InOrder order = inOrder(userFavoriteService, cacheService);
        order.verify(userFavoriteService).replaceAll(UID, ids, UID);
        order.verify(cacheService).setIds(UID, true, ids);
        order.verify(cacheService).markBackfilled(UID, true);
    }

    // ==================== simple-page ====================

    @Test
    void simplePage_账号昵称区分大小写过滤() {
        when(userRepository.findAllByStatus("0")).thenReturn(List.of(
                user(1L, "zhangsan", "张三"), user(2L, "lisi", "李丽")));

        Map<String, Object> byUpper = service().getSimplePage("Zhang", null, 1, 20);
        assertEquals(0, byUpper.get("total"));
        Map<String, Object> byNick = service().getSimplePage(null, "丽", 1, 20);
        assertEquals(1, byNick.get("total"));
        assertEquals(2L, data(byNick).get(0).get("id"));
    }

    @Test
    void simplePage_空白过滤词不过滤且返回键齐全() {
        when(userRepository.findAllByStatus("0")).thenReturn(List.of(
                user(1L, "a", "甲"), user(2L, "b", "乙")));
        Map<String, Object> result = service().getSimplePage(" ", "", 1, 20);
        assertEquals(2, result.get("total"));
        assertEquals(1, result.get("pageNo"));
        assertEquals(20, result.get("pageSize"));
        assertEquals(2, data(result).size());
    }

    @Test
    void simplePage_负页码抛IndexOutOfBounds存量口径() {
        when(userRepository.findAllByStatus("0")).thenReturn(List.of(user(1L, "a", "甲")));
        assertThrows(IndexOutOfBoundsException.class, () -> service().getSimplePage(null, null, 0, 10));
    }

    // ==================== simple-list ====================

    @Test
    void simpleList_null与空白返回空列表() {
        assertTrue(service().getSimpleList(null).isEmpty());
        assertTrue(service().getSimpleList("  ").isEmpty());
        verifyNoInteractions(userRepository);
    }

    @Test
    void simpleList_逗号分隔trim去重忽略非法() {
        when(userRepository.findByIds(Set.of(1L, 2L))).thenReturn(List.of(
                user(1L, "a", "甲"), user(2L, "b", "乙")));
        List<Map<String, Object>> rows = service().getSimpleList("1, 2 ,x,,2");
        assertEquals(2, rows.size());
        assertEquals(1L, rows.get(0).get("id"));
        assertEquals("甲", rows.get(0).get("name"));
    }

    @Test
    void simpleList_全非法返回空列表且不查库() {
        assertTrue(service().getSimpleList("x,y").isEmpty());
        verifyNoInteractions(userRepository);
    }

    @Test
    void simpleList_部门名缺省为null() {
        User noDept = user(1L, "a", "甲");
        User missingDept = User.builder().id(2L).userName("b").nickName("乙")
                .status(UserStatus.NORMAL).deptId(99L).build();
        when(userRepository.findByIds(Set.of(1L, 2L))).thenReturn(List.of(noDept, missingDept));
        when(deptRepository.findById(99L)).thenReturn(Optional.empty());

        List<Map<String, Object>> rows = service().getSimpleList("1,2");
        assertNull(rows.get(0).get("deptName"));
        assertNull(rows.get(1).get("deptName"));
        verify(deptRepository, never()).findById(1L);
    }
}