package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FileQuotaService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 03 存储配额端点。
 * GET /quota 返回当前用户已用/上限；POST /quota/set 管理员设置指定用户配额。
 */
@Slf4j
@RestController
@RequestMapping("/fe/file-manager/quota")
@Tag(name = "文件存储配额", description = "配额查询/设置")
@SaCheckLogin
public class FileQuotaController {

    private final FileQuotaService quotaService;

    public FileQuotaController(FileQuotaService quotaService) {
        this.quotaService = quotaService;
    }

    @GetMapping("")
    @Operation(summary = "当前用户配额概览", description = "已用/上限/百分比")
    public R<Map<String, Object>> myQuota() {
        return R.ok(quotaService.getQuota(LoginHelper.getUserIdStr()));
    }

    @PostMapping("/set")
    @Operation(summary = "设置用户配额（管理员）", description = "quotaBytes=-1 不限制")
    public R<Boolean> setQuota(@RequestParam String userId, @RequestParam long quotaBytes) {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可设置配额");
        }
        quotaService.setQuota(userId, quotaBytes, LoginHelper.getUserIdStr());
        return R.ok(true);
    }
}