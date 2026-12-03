package org.flowengine.tool.web.tool;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.tool.application.tool.service.ToolQrcodeApplicationService;
import org.flowengine.tool.domain.model.tool.entity.ToolQrcode;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 二维码 Controller
 * 迁移自 jeespring-framework/qrcode/QRCodeController.java
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/tool/qrcode")
@SaCheckLogin
public class ToolQrcodeController {

    private final ToolQrcodeApplicationService qrcodeService;

    /**
     * 查询二维码列表
     */
    @GetMapping("/list")
    public R<List<ToolQrcode>> list(@RequestParam(required = false) String name) {
        try {
            return R.ok(qrcodeService.list(name));
        } catch (Exception e) {
            log.error("查询二维码列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 查询二维码详情
     */
    @GetMapping("/detail/{id}")
    public R<ToolQrcode> detail(@PathVariable String id) {
        try {
            ToolQrcode qrcode = qrcodeService.getById(id);
            if (qrcode == null) {
                return R.fail("记录不存在");
            }
            return R.ok(qrcode);
        } catch (Exception e) {
            log.error("查询二维码详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 新增/更新二维码
     */
    @PostMapping
    public R<Void> save(@RequestBody ToolQrcode qrcode) {
        try {
            String userId = LoginHelper.getUserIdStr();
            qrcodeService.save(qrcode, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存二维码失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除二维码
     */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            // R2-F-16：个人偏好记录删除校验归属（createBy = 登录人），管理员放行
            ToolQrcode existing = qrcodeService.getById(id);
            if (existing == null) {
                return R.fail("记录不存在");
            }
            if (!LoginHelper.isAdmin() && !LoginHelper.getUserIdStr().equals(existing.getCreateBy())) {
                return R.fail("无权删除他人二维码配置");
            }
            if (!qrcodeService.delete(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除二维码失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 生成二维码图片
     */
    @GetMapping("/generate")
    public R<Map<String, String>> generate(
            @RequestParam String content,
            @RequestParam(defaultValue = "300") int width,
            @RequestParam(defaultValue = "300") int height) {
        try {
            String base64 = qrcodeService.generateQrcode(content, width, height);
            Map<String, String> result = new HashMap<>();
            result.put("base64", base64);
            result.put("dataUrl", "data:image/png;base64," + base64);
            return R.ok(result);
        } catch (Exception e) {
            log.error("生成二维码失败", e);
            return R.fail("生成失败: " + e.getMessage());
        }
    }
}
