package org.flowengine.home.application.home.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.dept.aggregate.Dept;
import org.flowengine.domain.model.user.aggregate.User;
import org.flowengine.domain.repository.dept.DeptRepository;
import org.flowengine.domain.repository.user.UserRepository;
import org.flowengine.home.domain.model.home.view.UserFavoriteSummary;
import org.flowengine.home.domain.model.home.view.UserOftenSummary;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 设计端用户选择器查询服务。
 *
 * 依赖：UserSelectorService / UserOftenService / UserFavoriteService / UserSelectorCacheService（同层编排）、
 *       UserRepository / DeptRepository（领域仓储端口）。
 * 被依赖：SysUserSelectorController。
 * 约束：只做查询编排与展示字段组装；PII 脱敏由接口层按登录身份处理；
 *       数据库是常用/收藏的权威副本，Redis 只缓存 ID 列表用于加速；
 *       缓存命中直接用 ID 批量取人，未命中回源数据库并回填缓存。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserSelectorDesignService {

    /** 与缓存上限一致；前端单次最多展示 100 人，留出余量 */
    private static final int MAX_SELECTOR_USERS = 200;

    private final UserSelectorService userSelectorService;
    private final UserOftenService userOftenService;
    private final UserFavoriteService userFavoriteService;
    private final UserSelectorCacheService cacheService;
    private final UserRepository userRepository;
    private final DeptRepository deptRepository;

    /** 选择器列表：兼容旧接口的 {total, data} 契约；deptId 只对普通搜索生效 */
    public Map<String, Object> getUserList(String userId, String id, String keyword, Long deptId,
                                           int pageNum, int pageSize) {
        boolean favorite = "$favorite".equals(id);
        if ("$often".equals(id) || favorite) {
            List<String> ids = cacheService.getIds(userId, favorite);
            if (ids == null) {
                // 20261201-chenweihua：缓存未命中回源数据库，并把名单回填缓存；
                // 这里不按 keyword 取数，保证缓存的是全集，搜索在内存中按同一口径过滤。
                Map<String, Object> source = favorite
                    ? userFavoriteService.getFavorites(userId, null, 1, MAX_SELECTOR_USERS)
                    : userOftenService.getOftenUsers(userId, null, 1, MAX_SELECTOR_USERS);
                List<?> raw = (List<?>) source.getOrDefault("list", List.of());
                ids = raw.stream().map(item -> {
                    if (item instanceof UserOftenSummary often) return often.oftenUserId();
                    if (item instanceof UserFavoriteSummary fav) return fav.favoriteUserId();
                    return null;
                }).filter(Objects::nonNull).toList();
                cacheService.setIds(userId, favorite, ids);
                cacheService.markBackfilled(userId, favorite);
            } else if (cacheService.shouldBackfill(userId, favorite)) {
                // 旧实现只写 Redis；首次命中时把存量名单补写进数据库，之后不再比对。
                backfillFromCache(userId, favorite, ids);
                cacheService.markBackfilled(userId, favorite);
            }
            return pageRecordsByIds(ids, keyword, pageNum, pageSize);
        }

        Map<String, Object> source;
        if (deptId != null) {
            source = getDeptPage(deptId, keyword, pageNum, pageSize);
        } else {
            source = userSelectorService.getUserList(userId, "", keyword, pageNum, pageSize);
        }

        List<?> raw = (List<?>) source.getOrDefault("list", List.of());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", source.getOrDefault("total", 0));
        result.put("data", raw.stream().map(this::toRecord).toList());
        return result;
    }

    /** 按缓存 ID 顺序批量取人并内存分页，缓存命中时不再查询联表视图 */
    private Map<String, Object> pageRecordsByIds(List<String> ids, String keyword, int pageNum, int pageSize) {
        Set<Long> userIds = parseIds(ids);
        Map<Long, User> users = loadUsers(userIds);
        List<User> ordered = new ArrayList<>();
        for (Long id : userIds) {
            User user = users.get(id);
            if (user != null) {
                ordered.add(user);
            }
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.toLowerCase();
            ordered = ordered.stream().filter(u ->
                containsIgnoreCase(u.getUserName(), kw) || containsIgnoreCase(u.getNickName(), kw)
            ).toList();
        }
        int total = ordered.size();
        int size = pageSize <= 0 ? 20 : pageSize;
        int from = Math.max(pageNum - 1, 0) * size;
        List<Map<String, Object>> page = from >= total
            ? List.of()
            : ordered.subList(from, Math.min(from + size, total)).stream().map(this::toSimpleMap).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("data", page);
        return result;
    }

    /** 把旧缓存中数据库尚不存在的名单补写进权威副本；单条失败不影响其余记录与查询 */
    private void backfillFromCache(String userId, boolean favorite, List<String> ids) {
        Set<String> dbIds = new HashSet<>(
            favorite ? userFavoriteService.getAllUserIds(userId) : userOftenService.getAllUserIds(userId));
        Map<Long, User> users = loadUsers(parseIds(ids));
        for (String id : ids) {
            if (dbIds.contains(id)) {
                continue;
            }
            User user;
            try {
                user = users.get(Long.valueOf(id));
            } catch (NumberFormatException e) {
                continue;
            }
            if (user == null) {
                continue;
            }
            String name = user.getNickName() != null && !user.getNickName().isBlank()
                ? user.getNickName() : user.getUserName();
            try {
                if (favorite) {
                    userFavoriteService.addFavorite(userId, id, name, userId);
                } else {
                    userOftenService.addOftenUser(userId, id, name, userId);
                }
            } catch (Exception e) {
                log.warn("[selector] 回填名单失败 userId={} favorite={} target={}", userId, favorite, id, e);
            }
        }
    }

    private Set<Long> parseIds(List<String> ids) {
        Set<Long> result = new LinkedHashSet<>();
        for (String id : ids == null ? List.<String>of() : ids) {
            try {
                result.add(Long.valueOf(id.trim()));
            } catch (NumberFormatException | NullPointerException e) {
                log.warn("[selector] 忽略非法名单 ID: {}", id);
            }
        }
        return result;
    }

    private Map<Long, User> loadUsers(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userRepository.findByIds(ids).stream()
            .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a, LinkedHashMap::new));
    }

    private static boolean containsIgnoreCase(String value, String keyword) {
        return value != null && value.toLowerCase().contains(keyword);
    }

    private Map<String, Object> getDeptPage(Long deptId, String keyword, int pageNum, int pageSize) {
        List<User> users = userRepository.findByDeptId(deptId).stream().filter(User::isAvailable).toList();
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.toLowerCase();
            users = users.stream().filter(u ->
                (u.getUserName() != null && u.getUserName().toLowerCase().contains(kw))
                    || (u.getNickName() != null && u.getNickName().toLowerCase().contains(kw))
            ).toList();
        }
        int total = users.size();
        int from = (pageNum - 1) * pageSize;
        List<User> page = from >= total ? List.of() : users.subList(from, Math.min(from + pageSize, total));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", page.stream().map(this::toSimpleMap).toList());
        result.put("total", total);
        return result;
    }

    private Map<String, Object> toRecord(Object item) {
        Map<String, Object> row = new LinkedHashMap<>();
        if (item instanceof UserOftenSummary often) {
            putIdentity(row, often.oftenUserId(), often.userName(), often.nickName());
            row.put("avatar", often.avatar());
            row.put("deptId", often.deptId());
            row.put("deptName", often.deptName());
        } else if (item instanceof UserFavoriteSummary favorite) {
            putIdentity(row, favorite.favoriteUserId(), favorite.userName(), favorite.nickName());
            row.put("avatar", favorite.avatar());
            row.put("deptId", favorite.deptId());
            row.put("deptName", favorite.deptName());
        } else if (item instanceof Map<?, ?> map) {
            Object uid = map.get("userId");
            putIdentity(row, uid == null ? null : String.valueOf(uid),
                (String) map.get("userName"), (String) map.get("nickName"));
            row.put("phonenumber", map.get("phonenumber"));
            row.put("email", map.get("email"));
            row.put("avatar", map.get("avatar"));
            row.put("deptId", map.get("deptId"));
            row.put("deptName", map.get("deptName"));
        }
        return row;
    }

    private static void putIdentity(Map<String, Object> row, Object id, String userName, String nickName) {
        row.put("id", id);
        row.put("userId", id);
        row.put("username", userName);
        row.put("nickname", nickName);
        row.put("name", nickName != null && !nickName.isBlank() ? nickName : userName);
    }

    /** 组织树：部门 num 含子部门递归累计，对齐前端展示口径 */
    public List<Map<String, Object>> getTree() {
        List<Dept> depts = deptRepository.findAllEffective();
        Map<Long, List<User>> usersByDept = userRepository.findAllByStatus("0").stream()
            .filter(u -> u.getDeptId() != null)
            .collect(Collectors.groupingBy(User::getDeptId));

        Map<Long, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (Dept dept : depts) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("key", String.valueOf(dept.getId()));
            node.put("name", dept.getDeptName());
            node.put("deptId", dept.getId());
            node.put("parentId", dept.getParentId());
            List<Map<String, Object>> users = usersByDept.getOrDefault(dept.getId(), List.of()).stream()
                .map(this::toTreeNode)
                .toList();
            node.put("users", users);
            node.put("list", users);
            node.put("num", users.size());
            node.put("children", new ArrayList<Map<String, Object>>());
            nodes.put(dept.getId(), node);
        }

        List<Map<String, Object>> roots = new ArrayList<>();
        for (Dept dept : depts) {
            Map<String, Object> node = nodes.get(dept.getId());
            Map<String, Object> parent = dept.getParentId() == null ? null : nodes.get(dept.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                children.add(node);
            }
        }

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("key", "$dept");
        root.put("name", "Organization");
        root.put("children", roots);
        // 20261201-chenweihua：部门列表按 orderNum 排序，父子顺序不保证；
        // 挂树后统一自底向上累计，避免父节点先于子节点处理时漏算子树人数。
        calculateNum(root);
        return List.of(root);
    }

    @SuppressWarnings("unchecked")
    private static int calculateNum(Map<String, Object> node) {
        int self = ((Number) node.getOrDefault("num", 0)).intValue();
        int childrenTotal = 0;
        Object children = node.get("children");
        if (children instanceof List<?> list) {
            for (Object child : list) {
                childrenTotal += calculateNum((Map<String, Object>) child);
            }
        }
        int total = self + childrenTotal;
        node.put("num", total);
        return total;
    }

    private Map<String, Object> toTreeNode(User user) {
        Map<String, Object> row = new LinkedHashMap<>();
        putIdentity(row, user.getId(), user.getUserName(), user.getNickName());
        row.put("avatar", user.getAvatar());
        row.put("sex", user.getGender() == null ? null : user.getGender().getCode());
        row.put("deptId", user.getDeptId());
        row.put("deptName", getDeptName(user.getDeptId()));
        row.put("phonenumber", user.getPhonenumber());
        row.put("email", user.getEmail());
        return row;
    }

    private String getDeptName(Long deptId) {
        if (deptId == null) {
            return null;
        }
        return deptRepository.findById(deptId).map(Dept::getDeptName).orElse(null);
    }

    /** 整体替换常用名单：数据库先落盘，再刷新缓存；缓存失败不影响成功响应 */
    public void setOftenUsers(String userId, List<String> userIds) {
        userOftenService.setOftenUsers(userId, userIds, userId);
        cacheService.setIds(userId, false, userIds);
        cacheService.markBackfilled(userId, false);
    }

    /** 整体替换收藏名单：数据库先落盘，再刷新缓存；缓存失败不影响成功响应 */
    public void setFavoriteUsers(String userId, List<String> userIds) {
        userFavoriteService.replaceAll(userId, userIds, userId);
        cacheService.setIds(userId, true, userIds);
        cacheService.markBackfilled(userId, true);
    }

    /** 人员分页查询（simple-page 兼容路径），同时按账号与昵称过滤 */
    public Map<String, Object> getSimplePage(String username, String nickname, int pageNum, int pageSize) {
        List<User> users = userRepository.findAllByStatus("0").stream()
            .filter(u -> username == null || username.isBlank()
                || (u.getUserName() != null && u.getUserName().contains(username)))
            .filter(u -> nickname == null || nickname.isBlank()
                || (u.getNickName() != null && u.getNickName().contains(nickname)))
            .toList();
        int total = users.size();
        int from = (pageNum - 1) * pageSize;
        List<User> page = from >= total ? List.of() : users.subList(from, Math.min(from + pageSize, total));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("data", page.stream().map(this::toSimpleMap).toList());
        result.put("pageNo", pageNum);
        result.put("pageSize", pageSize);
        return result;
    }

    private Map<String, Object> toSimpleMap(User user) {
        Map<String, Object> row = new LinkedHashMap<>();
        putIdentity(row, user.getId(), user.getUserName(), user.getNickName());
        row.put("avatar", user.getAvatar());
        row.put("phonenumber", user.getPhonenumber());
        row.put("email", user.getEmail());
        row.put("deptId", user.getDeptId());
        row.put("deptName", getDeptName(user.getDeptId()));
        return row;
    }

    /** 按 ID 列表批量取人（simple-list 兼容路径，避免循环单条查询） */
    public List<Map<String, Object>> getSimpleList(String ids) {
        if (ids == null || ids.isBlank()) {
            return List.of();
        }
        Set<Long> userIds = java.util.Arrays.stream(ids.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .map(s -> {
                try {
                    return Long.valueOf(s);
                } catch (NumberFormatException e) {
                    return null;
                }
            })
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return List.of();
        }
        return userRepository.findByIds(userIds).stream().map(this::toSimpleMap).toList();
    }
}
