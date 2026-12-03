package org.flowengine.home.web.selector;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.home.application.home.service.HomeAggregatorService;
import org.flowengine.home.application.home.vo.CacheStatsVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * User selector enhanced controller
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "UserSelector", description = "User selector enhanced interface")
@RequestMapping("/admin/userselector/enhance")
@SaCheckLogin
public class UserSelectorEnhanceController {

    private final HomeAggregatorService aggregatorService;

    /**
     * Get organizational tree structure
     * GET /admin/userselector/enhance/tree
     */
    @GetMapping("/tree")
    @Operation(summary = "Organizational tree", description = "Get organizational tree structure including department and user info")
    public R<List<Map<String, Object>>> getTree() {
        String userId = LoginHelper.getUserId().toString();
        List<Map<String, Object>> tree = aggregatorService.getSelectorDeptTree(userId);
        return R.ok(tree);
    }

    /**
     * Get user list with filters
     * GET /admin/userselector/enhance/list
     */
    @GetMapping("/list")
    @Operation(summary = "User list", description = "Get user list with type filter ($often=favorites $fav=collection $grp:ID=group $dept:ID=dept ALL=all)")
    public R<Map<String, Object>> getUserList(
            @Parameter(description = "Filter type") @RequestParam(defaultValue = "") String type,
            @Parameter(description = "Search keyword") @RequestParam(required = false) String keyword,
            @Parameter(description = "Page number") @RequestParam(defaultValue = "1") Integer pageNo,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") Integer pageSize) {
        String userId = LoginHelper.getUserId().toString();
        Map<String, Object> result = aggregatorService.getSelectorUserList(userId, type, keyword, pageNo, pageSize);
        return R.ok(result);
    }

    /**
     * 创建用户收藏分组。
     *
     * 说明:
     * - 接收 Map 而非强类型 PO,避免 API 层依赖 domain 实体类,严格分层
     * - 必填字段 groupName 在此校验,业务校验下沉到 Application 层
     *
     * @param group 客户端分组参数
     * @return 新建分组的 id 与名称
     */
    @PostMapping("/group/add")
    @Operation(summary = "创建分组", description = "创建用户收藏分组")
    public R<Map<String, Object>> addGroup(@RequestBody Map<String, Object> group) {
        String userId = LoginHelper.getUserId().toString();
        Object nameRaw = group.get("groupName");
        String groupName = nameRaw == null ? null : nameRaw.toString();
        if (groupName == null || groupName.trim().isEmpty()) {
            return R.fail("分组名称不能为空");
        }
        Integer sortOrder = toInteger(group.get("sortOrder"));
        Long id = aggregatorService.createGroup(userId, groupName, sortOrder);
        log.debug("[Selector] 分组已创建: userId={}, groupName={}", userId, groupName);
        return R.ok(Map.of("id", id, "name", groupName));
    }

    /**
     * Update favorite group
     * POST /admin/userselector/enhance/group/update
     */
    @PostMapping("/group/update")
    @Operation(summary = "Update group", description = "Update user favorite group")
    public R<Void> updateGroup(@RequestBody Map<String, Object> group) {
        String userId = LoginHelper.getUserId().toString();
        Object idRaw = group.get("id");
        Long groupId = toLong(idRaw);
        if (groupId == null) {
            return R.fail("Group ID cannot be empty");
        }
        Object nameRaw = group.get("groupName");
        String groupName = nameRaw == null ? null : nameRaw.toString();
        Integer sortOrder = toInteger(group.get("sortOrder"));
        boolean result = aggregatorService.updateGroup(groupId, userId, groupName, sortOrder);
        if (result) {
            log.debug("[Selector] Group updated: groupId={}", groupId);
            return R.ok();
        }
        return R.fail("Update failed");
    }

    /**
     * Delete favorite group
     * POST /admin/userselector/enhance/group/delete
     */
    @PostMapping("/group/delete")
    @Operation(summary = "Delete group", description = "Delete user favorite group")
    public R<Void> deleteGroup(@Parameter(description = "Group ID") @RequestParam Long groupId) {
        String userId = LoginHelper.getUserId().toString();
        boolean result = aggregatorService.deleteGroup(groupId, userId);
        if (result) {
            log.debug("[Selector] Group deleted: groupId={}", groupId);
            return R.ok();
        }
        return R.fail("Delete failed");
    }

    /**
     * Get favorite group list
     * GET /admin/userselector/enhance/group/list
     */
    @GetMapping("/group/list")
    @Operation(summary = "Group list", description = "Get user favorite group list")
    @SuppressWarnings("unchecked")
    public R<List<Map<String, Object>>> getGroupList() {
        String userId = LoginHelper.getUserId().toString();
        List<Map<String, Object>> groups = (List<Map<String, Object>>) aggregatorService.getHomeModules(userId, List.of("groups")).get("groups");
        return R.ok(groups != null ? groups : List.of());
    }

    /**
     * Add favorite user
     * POST /admin/userselector/enhance/favorite/add
     */
    @PostMapping("/favorite/add")
    @Operation(summary = "Add favorite", description = "Add user to favorite list")
    public R<Void> addFavorite(
            @Parameter(description = "Favorite user ID") @RequestParam String favoriteUserId,
            @Parameter(description = "Favorite user name") @RequestParam String favoriteUserName) {
        String userId = LoginHelper.getUserId().toString();
        boolean result = aggregatorService.addFavorite(userId, favoriteUserId, favoriteUserName);
        if (result) {
            log.debug("[Selector] Favorite added: userId={}, favoriteUserId={}", userId, favoriteUserId);
            return R.ok();
        }
        return R.fail("Add favorite failed");
    }

    /**
     * Remove favorite user
     * POST /admin/userselector/enhance/favorite/remove
     */
    @PostMapping("/favorite/remove")
    @Operation(summary = "Remove favorite", description = "Remove user from favorite list")
    public R<Void> removeFavorite(@Parameter(description = "Favorite user ID") @RequestParam String favoriteUserId) {
        String userId = LoginHelper.getUserId().toString();
        aggregatorService.removeFavorite(userId, favoriteUserId);
        log.debug("[Selector] Favorite removed: favoriteUserId={}", favoriteUserId);
        return R.ok();
    }

    /**
     * Batch set often users
     * POST /admin/userselector/enhance/often/set
     */
    @PostMapping("/often/set")
    @Operation(summary = "Batch set often", description = "Batch set often user list")
    @SuppressWarnings("unchecked")
    public R<Void> setOftenUser(@RequestBody Map<String, Object> data) {
        String userId = LoginHelper.getUserId().toString();
        List<String> userIds = (List<String>) data.get("userIds");
        if (userIds == null || userIds.isEmpty()) {
            return R.fail("User ID list cannot be empty");
        }
        aggregatorService.setOftenUsers(userId, userIds);
        log.debug("[Selector] Often users set: userId={}, count={}", userId, userIds.size());
        return R.ok();
    }

    /**
     * Add often user
     * POST /admin/userselector/enhance/often/add
     */
    @PostMapping("/often/add")
    @Operation(summary = "Add often", description = "Add single user to often list")
    public R<Void> addOftenUser(
            @Parameter(description = "Often user ID") @RequestParam String oftenUserId,
            @Parameter(description = "Often user name") @RequestParam String oftenUserName) {
        String userId = LoginHelper.getUserId().toString();
        aggregatorService.addOftenUser(userId, oftenUserId, oftenUserName);
        log.debug("[Selector] Often user added: userId={}, oftenUserId={}", userId, oftenUserId);
        return R.ok();
    }

    /**
     * Remove often user
     * POST /admin/userselector/enhance/often/remove
     */
    @PostMapping("/often/remove")
    @Operation(summary = "Remove often", description = "Remove user from often list")
    public R<Void> removeOftenUser(@Parameter(description = "Often user ID") @RequestParam String oftenUserId) {
        String userId = LoginHelper.getUserId().toString();
        aggregatorService.removeOftenUser(userId, oftenUserId);
        log.debug("[Selector] Often user removed: oftenUserId={}", oftenUserId);
        return R.ok();
    }

    /**
     * Get online user statistics
     * GET /admin/userselector/enhance/online/stats
     */
    @GetMapping("/online/stats")
    @Operation(summary = "Online statistics", description = "Get current online user statistics")
    public R<Map<String, Object>> getOnlineStats() {
        Map<String, Object> stats = aggregatorService.getOnlineStats();
        return R.ok(stats);
    }

    /**
     * Get cache statistics
     * GET /admin/userselector/enhance/cache/stats
     */
    @GetMapping("/cache/stats")
    @Operation(summary = "Cache statistics", description = "Get user selector cache statistics")
    public R<CacheStatsVO> getCacheStats() {
        String userId = LoginHelper.getUserId().toString();
        CacheStatsVO stats = aggregatorService.getCacheStats(userId);
        return R.ok(stats);
    }

    /**
     * 把任意 JSON 值安全转换为 Long。
     *
     * 说明:
     * - 前端可能把整数写成 Number/Boolean/String,统一在此兼容
     * - 转换失败返回 null,由调用方按业务决定是否报错
     *
     * @param raw 原始值,可能为 null/Number/String
     * @return Long 值或 null
     */
    private static Long toLong(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number n) {
            return n.longValue();
        }
        if (raw instanceof String s && !s.isBlank()) {
            return Long.parseLong(s.trim());
        }
        return null;
    }

    /**
     * 把任意 JSON 值安全转换为 Integer。
     *
     * 说明:
     * - 与 toLong 同思路,前端整数字段常见 Number/String
     * - 转换失败返回 null,由调用方决定后续行为
     *
     * @param raw 原始值,可能为 null/Number/String
     * @return Integer 值或 null
     */
    private static Integer toInteger(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number n) {
            return n.intValue();
        }
        if (raw instanceof String s && !s.isBlank()) {
            return Integer.parseInt(s.trim());
        }
        return null;
    }
}
