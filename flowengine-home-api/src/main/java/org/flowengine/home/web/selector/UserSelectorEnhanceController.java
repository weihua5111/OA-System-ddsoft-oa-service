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
import org.flowengine.home.domain.model.home.entity.FeUserGroupPO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * User selector enhanced controller
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "UserSelector", description = "User selector enhanced interface")
@RequestMapping("/admin/userselector/enhance")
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
     * Create favorite group
     * POST /admin/userselector/enhance/group/add
     */
    @PostMapping("/group/add")
    @Operation(summary = "Create group", description = "Create user favorite group")
    public R<Map<String, Object>> addGroup(@RequestBody FeUserGroupPO group) {
        String userId = LoginHelper.getUserId().toString();
        if (group.getGroupName() == null || group.getGroupName().trim().isEmpty()) {
            return R.fail("Group name cannot be empty");
        }
        Long id = aggregatorService.createGroup(userId, group.getGroupName(), group.getSortOrder());
        log.debug("[Selector] Group created: userId={}, groupName={}", userId, group.getGroupName());
        return R.ok(Map.of("id", id, "name", group.getGroupName()));
    }

    /**
     * Update favorite group
     * POST /admin/userselector/enhance/group/update
     */
    @PostMapping("/group/update")
    @Operation(summary = "Update group", description = "Update user favorite group")
    public R<Void> updateGroup(@RequestBody FeUserGroupPO group) {
        String userId = LoginHelper.getUserId().toString();
        if (group.getId() == null) {
            return R.fail("Group ID cannot be empty");
        }
        boolean result = aggregatorService.updateGroup(group.getId(), userId, group.getGroupName(), group.getSortOrder());
        if (result) {
            log.debug("[Selector] Group updated: groupId={}", group.getId());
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
}
