package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.FeFileShareDTO;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerSharePO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260401-文件分享控制器
 * 高性能拆分：使用FeFileAuthShareService
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/share-legacy")
public class FileShareController {

    private final FeFileAuthShareService authShareService;

    public FileShareController(FeFileAuthShareService authShareService) {
        this.authShareService = authShareService;
    }

    @PostMapping("/create")
    public R<?>  createShare(@RequestBody FeFileShareDTO dto) {
        try {
            String userId = LoginHelper.getUserIdStr();
            // 20261111-chenweihua：createShare 新增分享人姓名入参——内部分享要给接收人发通知
            String shareCode = authShareService.createShare(dto, userId, LoginHelper.getUsername());
            return R.ok(shareCode);
        } catch (Exception e) {
            log.error("创建分享失败", e);
            return R.fail("创建失败: " + e.getMessage());
        }
    }

    @GetMapping("/get")
    public R<?> getShare(@RequestParam String shareCode,
                         @RequestParam(required = false) String password) {
        try {
            FeFileManagerSharePO share = authShareService.findShareByCode(shareCode);
            if (share == null) {
                return R.fail("分享不存在或已过期");
            }
            if (share.getPassword() != null && !share.getPassword().isEmpty()
                    && !share.getPassword().equals(password)) {
                return R.fail("密码错误");
            }
            List<Map<String, Object>> files = authShareService.findShareFiles(shareCode);
            Map<String, Object> result = new java.util.HashMap<>();
            // 20261019-安全整改：隐藏口令。同库 DatabaseConnController#detail 已有「隐藏密码」的先例。
            // 调用方在第 43 行已经自己传了 password 并通过了比对，响应里再回显一遍没有任何用途，
            // 却会随响应体落进浏览器历史、代理日志与前端埋点。取出比对所需的值后立即置空。
            share.setPassword(null);
            result.put("share", share);
            result.put("files", files);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取分享失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @GetMapping("/toMe")
    public R<?>  getToMeShareList(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = authShareService.findToMeShareList(userId, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询发给我的分享失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    @PostMapping("/delete")
    public R<?>  deleteShare(@RequestParam String shareCode) {
        try {
            // ✅ R2-C 审计 C-09：传登录态，Service 内校验仅分享创建本人可删除
            String userId = LoginHelper.getUserIdStr();
            authShareService.deleteShare(shareCode, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("删除分享失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}
