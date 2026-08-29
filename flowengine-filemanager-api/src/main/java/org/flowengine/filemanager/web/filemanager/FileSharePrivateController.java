package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotEmpty;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ✅ 20260604-100%对齐j系统API路径
 * 文件分享功能Controller
 * 路径改为 /admin/file_share/private (避免与 AdminFileManagerController 冲突)
 * 
 * j系统API路径（实际路径）：
 * - GET  /admin/file_share/private/getMeShareFile   - 我分享的文件
 * - GET  /admin/file_share/private/getToMeShare    - 分享给我的文件
 * - POST /admin/file_share/private/shareToUser     - 分享给用户
 * - GET  /admin/file_share/private/readShareDir     - 标记已读
 * 
 * j系统返回结构：
 * - getMeShareFile:  { code: '0', data: { fileDatas: [{ fileManager: {...} }, ...] } }
 * - getToMeShare:    { code: '0', data: { fileDatas: [...], hasUnRead: true/false } }
 */
@Slf4j
@Validated
@Tag(name = "文件分享(j系统兼容)", description = "100%对齐j系统API路径和返回结构")
@RestController
@RequestMapping("/admin/file_share/private")
public class FileSharePrivateController {

    private final FeFileAuthShareService authShareService;

    public FileSharePrivateController(FeFileAuthShareService authShareService) {
        this.authShareService = authShareService;
    }

    /**
     * ✅ 20260604-100%对齐：我分享的文件
     * 
     * j系统路径: GET /admin/file_manager/private/getMeShareFile
     * j系统返回: { code: '0', data: { fileDatas: [{ fileManager: {...} }, ...] } }
     */
    @Operation(summary = "我分享的文件", description = "获取当前用户分享的文件列表，100%对齐j系统返回结构")
    @GetMapping("/getMeShareFile")
    public R<Map<String, Object>> getMeShareFile() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            log.info("[我分享的文件] userId={}", userId);
            
            // ✅ 20260604-100%对齐：调用Service获取数据
            Map<String, Object> result = authShareService.findMyShareListForOld(userId);
            
            // ✅ 20260604-100%对齐：包装成j系统返回格式 { fileDatas: [...] }
            // 其中每个元素的 fileManager 包含文件详情
            return R.ok(result);
        } catch (Exception e) {
            log.error("[我分享的文件] 失败", e);
            return R.fail("获取我分享的文件失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：分享给我的文件
     * 
     * j系统路径: GET /admin/file_manager/private/getToMeShare
     * j系统返回: { code: '0', data: { fileDatas: [...], hasUnRead: true/false } }
     */
    @Operation(summary = "分享给我的文件", description = "获取分享给我的文件列表，100%对齐j系统返回结构")
    @GetMapping("/getToMeShare")
    public R<Map<String, Object>> getToMeShare() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            log.info("[分享给我的文件] userId={}", userId);
            
            // ✅ 20260604-100%对齐：调用Service获取数据
            Map<String, Object> result = authShareService.findToMeShareListForOld(userId);
            
            // ✅ 20260604-100%对齐：返回 hasUnRead 全局未读状态
            return R.ok(result);
        } catch (Exception e) {
            log.error("[分享给我的文件] 失败", e);
            return R.fail("获取分享给我的文件失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：分享文件给指定用户
     * 
     * j系统路径: POST /admin/file_manager/private/shareToUser
     * j系统参数: { fileId, users: [id1, id2...], pcAccessUrl: '/file', appAccessUrl: '/FileSystem' }
     * j系统返回: { code: '0', message: '文件分享成功' }
     */
    @Operation(summary = "分享文件给用户", description = "将文件分享给指定用户，100%对齐j系统参数")
    @PostMapping("/shareToUser")
    public R<Map<String, Object>> shareToUser(@RequestBody @Validated ShareToUserRequest request) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();
            
            log.info("[分享给用户] fileId={}, users={}, pcAccessUrl={}, appAccessUrl={}, operator={}",
                    request.getFileId(), request.getUsers(), request.getPcAccessUrl(), 
                    request.getAppAccessUrl(), userId);
            
            // ✅ 20260604-100%对齐：支持 users 数组参数
            Map<String, Object> result = authShareService.shareToUsersForOld(
                    request.getFileId(),
                    request.getUsers(),
                    request.getPcAccessUrl(),
                    request.getAppAccessUrl(),
                    userId,
                    userName
            );
            
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            log.warn("[分享给用户] 参数错误: {}", e.getMessage());
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[分享给用户] 失败", e);
            return R.fail("分享失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：标记分享文件夹已读
     * 
     * j系统路径: GET /admin/file_manager/private/readShareDir
     * j系统行为: 进入文件夹时自动调用
     * 
     * @param shareId 分享ID
     */
    @Operation(summary = "标记分享已读", description = "标记分享给我的文件夹为已读状态")
    @GetMapping("/readShareDir")
    public R<Boolean> readShareDir(
            @Parameter(description = "分享ID", required = true)
            @RequestParam @NotNull(message = "分享ID不能为空") Long shareId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            log.info("[标记已读] shareId={}, userId={}", shareId, userId);
            
            authShareService.markShareRead(shareId, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("[标记已读] 失败", e);
            return R.fail("标记已读失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 20260604-100%对齐：分享给用户请求参数
     */
    public static class ShareToUserRequest {
        /** 文件ID */
        @NotNull(message = "文件ID不能为空")
        private Long fileId;
        
        /** 用户ID数组 */
        @NotEmpty(message = "用户不能为空")
        private List<Long> users;
        
        /** PC端访问URL */
        private String pcAccessUrl = "/file";
        
        /** APP端访问URL */
        private String appAccessUrl = "/FileSystem";

        public Long getFileId() { return fileId; }
        public void setFileId(Long fileId) { this.fileId = fileId; }
        public List<Long> getUsers() { return users; }
        public void setUsers(List<Long> users) { this.users = users; }
        public String getPcAccessUrl() { return pcAccessUrl; }
        public void setPcAccessUrl(String pcAccessUrl) { this.pcAccessUrl = pcAccessUrl; }
        public String getAppAccessUrl() { return appAccessUrl; }
        public void setAppAccessUrl(String appAccessUrl) { this.appAccessUrl = appAccessUrl; }
    }
}
