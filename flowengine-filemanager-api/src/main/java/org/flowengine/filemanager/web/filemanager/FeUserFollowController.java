package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeUserFollowService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 20260603-用户关注 Controller
 */
@Slf4j
@RestController
@RequestMapping("/fe/file")
public class FeUserFollowController {

    private final FeUserFollowService followService;

    public FeUserFollowController(FeUserFollowService followService) {
        this.followService = followService;
    }

    // ==================== 关注操作 ====================

    /**
     * 20260603-关注
     * @param followType 关注类型: 1-关注用户 2-关注文件 3-关注文库
     * @param followId 被关注目标ID
     * @return 结果
     */
    @PostMapping("/follow")
    public R<?>  follow(@RequestParam String followType,
                               @RequestParam String followId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            boolean result = followService.follow(userId, followType, followId, userName);
            return R.ok(result);
        } catch (Exception e) {
            log.error("关注失败", e);
            return R.fail("关注失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-取消关注
     * @param followType 关注类型: 1-关注用户 2-关注文件 3-关注文库
     * @param followId 被关注目标ID
     * @return 结果
     */
    @PostMapping("/unfollow")
    public R<?>  unfollow(@RequestParam String followType,
                                 @RequestParam String followId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            boolean result = followService.unfollow(userId, followType, followId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("取消关注失败", e);
            return R.fail("取消关注失败: " + e.getMessage());
        }
    }

    // ==================== 列表查询 ====================

    /**
     * 20260603-获取粉丝列表
     * @param followId 被关注目标ID
     * @param followType 关注类型: 1-关注用户 2-关注文件 3-关注文库
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 粉丝列表
     */
    @GetMapping("/followers")
    public R<?>  getFollowers(
            @RequestParam String followId,
            @RequestParam(required = false, defaultValue = "1") String followType,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            Map<String, Object> result = followService.getFollowersList(followId, followType, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取粉丝列表失败", e);
            return R.fail("获取粉丝列表失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取关注列表
     * @param followType 关注类型: 1-关注用户 2-关注文件 3-关注文库
     * @param pageNo 页码
     * @param pageSize 每页数量
     * @return 关注列表
     */
    @GetMapping("/following")
    public R<?>  getFollowing(
            @RequestParam(required = false, defaultValue = "1") String followType,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = followService.getFollowingList(userId, followType, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取关注列表失败", e);
            return R.fail("获取关注列表失败: " + e.getMessage());
        }
    }

    // ==================== 统计查询 ====================

    /**
     * 20260603-获取关注/粉丝数
     * @param userId 用户ID（可选，默认当前用户）
     * @param followId 被关注目标ID（可选，用于获取粉丝数）
     * @param followType 关注类型
     * @return 关注/粉丝统计
     */
    @GetMapping("/follow/count")
    public R<?>  getFollowCount(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String followId,
            @RequestParam(required = false, defaultValue = "1") String followType) {
        try {
            String currentUserId = LoginHelper.getUserIdStr();
            // 如果没有指定userId，使用当前用户
            // 20261029-S-7安全审计评估：这里 userId 入参是「查谁的关注统计」而非「以谁的身份」，
            // 关注/粉丝数是社交平台公开展示的数据（j 系统对齐口径同样允许访客查看他人粉丝数），
            // 不存在越权写路径；与 FileAuthController.final-permissions 的「以他人身份做权限判定」
            // 本质不同，故保留入参、不做 LoginHelper 强制回落。若日后统计加入私密字段，需重新评估。
            String targetUserId = (userId != null && !userId.isEmpty()) ? userId : currentUserId;
            Map<String, Object> result = followService.getFollowStats(targetUserId, followId, followType);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取关注统计失败", e);
            return R.fail("获取关注统计失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-检查是否已关注
     * @param followType 关注类型: 1-关注用户 2-关注文件 3-关注文库
     * @param followId 被关注目标ID
     * @return 是否已关注
     */
    @GetMapping("/follow/check")
    public R<?>  checkFollowing(@RequestParam String followType,
                                     @RequestParam String followId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            boolean result = followService.isFollowing(userId, followType, followId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("检查关注状态失败", e);
            return R.fail("检查关注状态失败: " + e.getMessage());
        }
    }

    // ==================== 20260603 粉丝数统计（对应对j系统 getFansCount） ====================

    /**
     * 20260603-获取指定用户的粉丝数（对应对j系统 getFansCount）
     * @param userId 用户ID
     * @return 粉丝数量
     */
    @GetMapping("/fans/count")
    public R<?>  getFansCount(@RequestParam String userId) {
        try {
            // 关注类型 1 表示"关注用户"，该用户的粉丝就是关注类型为1且follow_id为该用户ID的记录数
            int count = followService.getFollowersCount(userId, FeUserFollowService.FOLLOW_TYPE_USER);
            return R.ok(count);
        } catch (Exception e) {
            log.error("获取粉丝数失败", e);
            return R.fail("获取粉丝数失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取当前用户的粉丝数
     * @return 粉丝数量
     */
    @GetMapping("/fans/count/me")
    public R<?>  getMyFansCount() {
        try {
            String userId = LoginHelper.getUserIdStr();
            int count = followService.getFollowersCount(userId, FeUserFollowService.FOLLOW_TYPE_USER);
            return R.ok(count);
        } catch (Exception e) {
            log.error("获取粉丝数失败", e);
            return R.fail("获取粉丝数失败: " + e.getMessage());
        }
    }
}
