package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.SysUser;
import org.flowengine.system.domain.SysDept;
import org.flowengine.system.mapper.SysDeptMapper;
import org.flowengine.system.mapper.SysUserMapper;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Design user selector controller - Compatible with srjeeping frontend
 * Provides missing /admin/userselector/* endpoints for design frontend
 *
 * Frontend user.ts usage:
 * GET  /admin/userselector/list     - User list
 * GET  /admin/userselector/tree     - User tree
 * POST /admin/userselector/setfavuser  - Set favorite users
 * POST /admin/userselector/setoftenuser - Set frequent users
 */
@Slf4j
@RequiredArgsConstructor
@Tag(description = "SysUserSelectorController", name = "Design User Selector API")
@RestController
@RequestMapping("/admin/userselector")
public class SysUserSelectorController {

    private final SysUserMapper userMapper;
    private final SysDeptMapper deptMapper;

    private static final String FAV_USER_KEY = "design:selector:fav:";
    private static final String OFTEN_USER_KEY = "design:selector:often:";

    /**
     * Get user list (compatible with srjeeping)
     * GET /admin/userselector/list
     * @param id Special: $often=frequent users, $favorite=favorite users, other=search users
     */
    @Operation(summary = "User list", description = "Compatible with srjeeping, supports $often and $favorite")
    @GetMapping("/list")
    @SaCheckLogin
    public R<Map<String, Object>> list(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long deptId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {

        // Get frequent users
        if ("$often".equals(id)) {
            String key = OFTEN_USER_KEY + LoginHelper.getUserId();
            // 20261016 修复：缓存值经 toLongIds 归一化（存量脏数据可能是字符串 ID，
            // 直接进 selectBatchIds 会触发 PG「bigint = character varying」500）
            List<Long> oftenIds = toLongIds(RedisUtils.getCacheObject(key));
            if (oftenIds.isEmpty()) {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("total", 0);
                result.put("data", new ArrayList<>());
                return R.ok(result);
            }
            List<SysUser> users = userMapper.selectBatchIds(oftenIds);
            List<Map<String, Object>> records = users.stream().map(u -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", u.getUserId());
                item.put("userId", u.getUserId());
                item.put("username", u.getUserName());
                item.put("nickname", u.getNickName());
                item.put("name", u.getNickName() != null ? u.getNickName() : u.getUserName());
                item.put("phonenumber", LoginHelper.isAdmin() ? u.getPhonenumber() : maskPhone(u.getPhonenumber()));
                item.put("email", LoginHelper.isAdmin() ? u.getEmail() : maskEmail(u.getEmail()));
                item.put("avatar", u.getAvatar());
                item.put("deptId", u.getDeptId());
                item.put("deptName", u.getDeptId() != null ? getDeptName(u.getDeptId()) : null);
                return item;
            }).toList();
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("total", records.size());
            result.put("data", records);
            return R.ok(result);
        }

        // Get favorite users
        if ("$favorite".equals(id)) {
            String key = FAV_USER_KEY + LoginHelper.getUserId();
            // 20261016 修复：同 $often，读出值经 toLongIds 归一化，兼容存量字符串 ID
            List<Long> favIds = toLongIds(RedisUtils.getCacheObject(key));
            if (favIds.isEmpty()) {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("total", 0);
                result.put("data", new ArrayList<>());
                return R.ok(result);
            }
            List<SysUser> users = userMapper.selectBatchIds(favIds);
            List<Map<String, Object>> records = users.stream().map(u -> {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", u.getUserId());
                item.put("userId", u.getUserId());
                item.put("username", u.getUserName());
                item.put("nickname", u.getNickName());
                item.put("name", u.getNickName() != null ? u.getNickName() : u.getUserName());
                item.put("phonenumber", LoginHelper.isAdmin() ? u.getPhonenumber() : maskPhone(u.getPhonenumber()));
                item.put("email", LoginHelper.isAdmin() ? u.getEmail() : maskEmail(u.getEmail()));
                item.put("avatar", u.getAvatar());
                item.put("deptId", u.getDeptId());
                item.put("deptName", u.getDeptId() != null ? getDeptName(u.getDeptId()) : null);
                return item;
            }).toList();
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("total", records.size());
            result.put("data", records);
            return R.ok(result);
        }

        // Normal user search
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getStatus, "0");
        wrapper.orderByAsc(SysUser::getUserName);

        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w
                .like(SysUser::getUserName, keyword)
                .or()
                .like(SysUser::getNickName, keyword)
                .or()
                .like(SysUser::getPhonenumber, keyword)
            );
        }
        if (deptId != null) {
            wrapper.eq(SysUser::getDeptId, deptId);
        }

        List<SysUser> users = userMapper.selectList(wrapper);

        int total = users.size();
        int fromIndex = (pageNum - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, total);
        List<SysUser> page = fromIndex < total ? users.subList(fromIndex, toIndex) : new ArrayList<>();

        List<Map<String, Object>> records = page.stream().map(u -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", u.getUserId());
            item.put("userId", u.getUserId());
            item.put("username", u.getUserName());
            item.put("nickname", u.getNickName());
            item.put("name", u.getNickName() != null ? u.getNickName() : u.getUserName());
            item.put("phonenumber", LoginHelper.isAdmin() ? u.getPhonenumber() : maskPhone(u.getPhonenumber()));
            item.put("email", LoginHelper.isAdmin() ? u.getEmail() : maskEmail(u.getEmail()));
            item.put("avatar", u.getAvatar());
            item.put("deptId", u.getDeptId());
            item.put("deptName", u.getDeptId() != null ? getDeptName(u.getDeptId()) : null);
            return item;
        }).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("data", records);
        return R.ok(result);
    }

    /**
     * Get user tree grouped by department (compatible with srjeeping)
     * GET /admin/userselector/tree
     * Returns: [{ key: "$dept", children: [{ key: "deptId", name: "deptName", users: [...], children: [...] }] }]
     * 2026-08-09 Fix: 改为按 parent_id 递归构建真实树形结构，而非按 deptId 扁平分组
     */
    @Operation(summary = "User tree by department", description = "Compatible with srjeeping")
    @GetMapping("/tree")
    @SaCheckLogin
    public R<List<Map<String, Object>>> tree() {
        // 1. 查询所有有效部门，按 orderNum 排序
        LambdaQueryWrapper<SysDept> deptWrapper = new LambdaQueryWrapper<>();
        deptWrapper.eq(SysDept::getDelFlag, "0");
        deptWrapper.orderByAsc(SysDept::getOrderNum);
        List<SysDept> allDepts = deptMapper.selectList(deptWrapper);
        log.info("[tree] Found {} departments", allDepts.size());

        // 2. 查询所有有效用户
        LambdaQueryWrapper<SysUser> userWrapper = new LambdaQueryWrapper<>();
        userWrapper.eq(SysUser::getStatus, "0");
        userWrapper.orderByAsc(SysUser::getUserName);
        List<SysUser> allUsers = userMapper.selectList(userWrapper);
        log.info("[tree] Found {} users", allUsers.size());

        // 3. 按 deptId 分组用户
        Map<Long, List<SysUser>> deptUserMap = allUsers.stream()
                .filter(u -> u.getDeptId() != null)
                .collect(Collectors.groupingBy(SysUser::getDeptId));

        // 4. 构建部门节点 Map (deptId -> 节点)
        Map<Long, Map<String, Object>> deptNodeMap = new LinkedHashMap<>();
        for (SysDept dept : allDepts) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("key", String.valueOf(dept.getDeptId()));
            node.put("name", dept.getDeptName());
            node.put("deptId", dept.getDeptId());
            node.put("parentId", dept.getParentId());

            // 挂载本部门用户
            List<SysUser> deptUsers = deptUserMap.get(dept.getDeptId());
            if (deptUsers != null && !deptUsers.isEmpty()) {
                List<Map<String, Object>> userList = deptUsers.stream().map(u -> {
                    Map<String, Object> userNode = new LinkedHashMap<>();
                    userNode.put("id", u.getUserId());
                    userNode.put("userId", u.getUserId());
                    userNode.put("username", u.getUserName());
                    userNode.put("nickname", u.getNickName() != null ? u.getNickName() : u.getUserName());
                    userNode.put("name", u.getNickName() != null ? u.getNickName() : u.getUserName());
                    userNode.put("avatar", u.getAvatar());
                    userNode.put("sex", u.getSex());
                    userNode.put("deptId", u.getDeptId());
                    userNode.put("deptName", dept.getDeptName());
                    userNode.put("phonenumber", LoginHelper.isAdmin() ? u.getPhonenumber() : maskPhone(u.getPhonenumber()));
                    userNode.put("email", LoginHelper.isAdmin() ? u.getEmail() : maskEmail(u.getEmail()));
                    return userNode;
                }).toList();
                node.put("users", userList);
                node.put("list", userList);
                node.put("num", userList.size());
            } else {
                node.put("num", 0);
            }

            // 先预留 children 列表，后面递归填充
            node.put("children", new ArrayList<Map<String, Object>>());
            deptNodeMap.put(dept.getDeptId(), node);
        }

        // 5. 递归构建子树
        List<Map<String, Object>> deptTree = buildSubTree(0L, allDepts, deptNodeMap);

        Map<String, Object> rootNode = new LinkedHashMap<>();
        rootNode.put("key", "$dept");
        rootNode.put("name", "Organization");
        rootNode.put("children", deptTree);

        return R.ok(List.of(rootNode));
    }

    /**
     * Set favorite users (compatible with srjeeping)
     * POST /admin/userselector/setfavuser
     */
    @Operation(summary = "Set favorite users", description = "Compatible with srjeeping")
    @PostMapping("/setfavuser")
    @SaCheckLogin
    public R<Void> setFavUser(@RequestBody Map<String, Object> data) {
        Long userId = LoginHelper.getUserId();
        String key = FAV_USER_KEY + userId;
        // 20261016 修复：请求体是 Map<String,Object>，Jackson 泛型擦除后 userIds 实际
        // 可能是 List<String>（前端历史版本发字符串 ID），原 (List<Long>) 无检查强转
        // 直接把脏类型写进 Redis，后续 selectBatchIds 在 PG 上报
        // 「操作符不存在: bigint = character varying」→ 500。此处统一归一化为 Long 再存。
        List<Long> favIds = toLongIds(data.get("userIds"));
        RedisUtils.setCacheObject(key, favIds, Duration.ofDays(90));
        log.debug("[setFavUser] User:{} set favorite users:{}", userId, favIds);
        return R.ok();
    }

    /**
     * Set frequent users (compatible with srjeeping)
     * POST /admin/userselector/setoftenuser
     */
    @Operation(summary = "Set frequent users", description = "Compatible with srjeeping")
    @PostMapping("/setoftenuser")
    @SaCheckLogin
    public R<Void> setOftenUser(@RequestBody Map<String, Object> data) {
        Long userId = LoginHelper.getUserId();
        String key = OFTEN_USER_KEY + userId;
        // 20261016 修复：同 setFavUser，userIds 归一化为 List<Long> 后再全量覆盖缓存
        List<Long> oftenIds = toLongIds(data.get("userIds"));
        RedisUtils.setCacheObject(key, oftenIds, Duration.ofDays(90));
        log.debug("[setOftenUser] User:{} set frequent users:{}", userId, oftenIds);
        return R.ok();
    }

    // ============== electronChromium 前端兼容路径 ==============
    // 前端 user-selector.ts 调用:
    //   GET /system/user/simple-page  → 分页查询用户列表
    //   GET /system/user/simple-list → 根据ID列表查询用户

    /**
     * 分页查询用户列表
     * GET /system/user/simple-page
     */
    @Operation(summary = "分页查询用户列表")
    @GetMapping("/simple-page")
    @SaCheckLogin
    public R<Map<String, Object>> simplePage(
            @RequestParam(required = false) String nickname,
            @RequestParam(required = false) String username,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "20") Integer pageSize) {

        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getStatus, "0");
        wrapper.orderByAsc(SysUser::getUserName);

        if (username != null && !username.isBlank()) {
            wrapper.like(SysUser::getUserName, username);
        }
        if (nickname != null && !nickname.isBlank()) {
            wrapper.like(SysUser::getNickName, nickname);
        }

        List<SysUser> allUsers = userMapper.selectList(wrapper);
        int total = allUsers.size();
        int fromIndex = (pageNo - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, total);
        List<SysUser> page = fromIndex < total ? allUsers.subList(fromIndex, toIndex) : new ArrayList<>();

        List<Map<String, Object>> records = page.stream().map(u -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", u.getUserId());
            item.put("userId", u.getUserId());
            item.put("username", u.getUserName());
            item.put("nickname", u.getNickName());
            item.put("name", u.getNickName() != null ? u.getNickName() : u.getUserName());
            item.put("avatar", u.getAvatar());
            item.put("phonenumber", LoginHelper.isAdmin() ? u.getPhonenumber() : maskPhone(u.getPhonenumber()));
            item.put("email", LoginHelper.isAdmin() ? u.getEmail() : maskEmail(u.getEmail()));
            item.put("deptId", u.getDeptId());
            item.put("deptName", u.getDeptId() != null ? getDeptName(u.getDeptId()) : null);
            return item;
        }).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("data", records);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return R.ok(result);
    }

    /**
     * 根据ID列表查询用户
     * GET /system/user/simple-list
     */
    @Operation(summary = "根据ID列表查询用户")
    @GetMapping("/simple-list")
    @SaCheckLogin
    public R<List<Map<String, Object>>> simpleList(@RequestParam String ids) {
        if (ids == null || ids.isBlank()) {
            return R.ok(List.of());
        }
        List<Long> userIds = Arrays.stream(ids.split(","))
                .filter(s -> !s.isBlank())
                .map(Long::parseLong)
                .toList();

        if (userIds.isEmpty()) {
            return R.ok(List.of());
        }

        List<SysUser> users = userMapper.selectBatchIds(userIds);
        List<Map<String, Object>> records = users.stream().map(u -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", u.getUserId());
            item.put("userId", u.getUserId());
            item.put("username", u.getUserName());
            item.put("nickname", u.getNickName());
            item.put("name", u.getNickName() != null ? u.getNickName() : u.getUserName());
            item.put("avatar", u.getAvatar());
            item.put("phonenumber", LoginHelper.isAdmin() ? u.getPhonenumber() : maskPhone(u.getPhonenumber()));
            item.put("email", LoginHelper.isAdmin() ? u.getEmail() : maskEmail(u.getEmail()));
            item.put("deptId", u.getDeptId());
            item.put("deptName", u.getDeptId() != null ? getDeptName(u.getDeptId()) : null);
            return item;
        }).toList();

        return R.ok(records);
    }

    /**
     * 20261016 修复：把「数字或字符串混合」的 userId 集合归一化为 List<Long>。
     * 背景：PostgreSQL 严格类型，selectBatchIds 收到 String 元素会报
     * 「操作符不存在: bigint = character varying」→ 接口 500（线上已实证）。
     * 脏数据来源有二：① Jackson 把 JSON 请求体里的 userIds 绑定为 List<String>
     * 后经无检查强转存入 Redis；② 前端历史版本直接上行字符串 ID。
     * 故写入缓存与读取缓存两侧都调用本方法，存量脏数据无需清理即可自愈。
     * 非数字元素记录警告后跳过，避免单个坏数据打挂整个查询。
     */
    private static List<Long> toLongIds(Object raw) {
        List<Long> ids = new ArrayList<>();
        if (!(raw instanceof List<?> list)) {
            return ids;
        }
        for (Object o : list) {
            if (o == null) {
                continue;
            }
            if (o instanceof Number n) {
                ids.add(n.longValue());
                continue;
            }
            try {
                ids.add(Long.valueOf(String.valueOf(o).trim()));
            } catch (NumberFormatException e) {
                log.warn("[toLongIds] 忽略非法 userId 元素: {}", o);
            }
        }
        return ids;
    }

    /**
     * R2-E 修复：非管理员枚举用户时对手机号/邮箱脱敏（普通用户仅可见账号/昵称/部门，避免全量 PII 泄露）。
     */
    private String maskPhone(String phone) {
        if (phone == null || phone.isBlank() || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        int at = email.indexOf('@');
        return email.charAt(0) + "***" + email.substring(at);
    }

    private String getDeptName(Long deptId) {
        if (deptId == null) return null;
        try {
            Object dept = deptMapper.selectById(deptId);
            if (dept != null) {
                var method = dept.getClass().getMethod("getDeptName");
                return (String) method.invoke(dept);
            }
        } catch (Exception e) {
            log.trace("Failed to get dept name: deptId={}", deptId);
        }
        return null;
    }

    /**
     * 递归构建部门子树（替代方法内局部类，避免增量编译时局部类文件丢失导致NoClassDefFoundError）
     */
    private List<Map<String, Object>> buildSubTree(Long parentId, List<SysDept> allDepts, Map<Long, Map<String, Object>> deptNodeMap) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (SysDept dept : allDepts) {
            if (parentId.equals(dept.getParentId())) {
                Map<String, Object> node = deptNodeMap.get(dept.getDeptId());
                // 递归挂子部门
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) node.get("children");
                children.addAll(buildSubTree(dept.getDeptId(), allDepts, deptNodeMap));
                // 重新计算 num = 本部门用户 + 子部门用户递归累计
                if (!children.isEmpty()) {
                    int childNum = children.stream()
                            .filter(c -> c.get("num") != null)
                            .mapToInt(c -> ((Number) c.get("num")).intValue())
                            .sum();
                    int selfNum = ((Number) node.getOrDefault("num", 0)).intValue();
                    node.put("num", selfNum + childNum);
                }
                result.add(node);
            }
        }
        return result;
    }
}
