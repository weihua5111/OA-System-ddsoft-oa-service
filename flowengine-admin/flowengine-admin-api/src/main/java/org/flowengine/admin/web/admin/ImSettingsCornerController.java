package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.ImSettingsCorner;
import org.flowengine.admin.infrastructure.business.mapper.ImSettingsCornerMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

/**
 * IM设置 - 左上角自定义（设置页 8.8）
 * <p>对应前端 fetchSaveLeftCorner / fetchDeleteLeftCorner，URL 前缀与参数名沿用前端约定。
 * 与 V2 角标表 im_top_left_corner 字段模型不同，本 Controller 服务设置页快捷链接功能。</p>
 *
 */
@Slf4j
@RestController("feImSettingsCornerController")
@RequiredArgsConstructor
@RequestMapping("/admin/imTopLeftCornerCustom")
@Tag(name = "IM设置-左上角自定义", description = "左上角快捷链接自定义的新增/更新/删除")
public class ImSettingsCornerController {

    private final ImSettingsCornerMapper settingsCornerMapper;

    @SaCheckLogin
    @PostMapping("/add")
    @Operation(summary = "新增/更新左上角自定义", description = "leftCornerId 为空新增，否则更新")
    public R<Void> add(@RequestBody ImSettingsCorner setting) {
        try {
            if (setting == null) {
                return R.fail("保存失败：参数为空");
            }
            if (setting.getLeftCornerId() == null || setting.getLeftCornerId().isEmpty()) {
                settingsCornerMapper.insert(setting);
            } else {
                settingsCornerMapper.updateById(setting);
            }
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 保存左上角自定义失败: {}", e.getMessage());
            return R.fail("保存左上角自定义失败: " + e.getMessage());
        }
    }

    @SaCheckLogin
    @GetMapping("/deleteById")
    @Operation(summary = "删除左上角自定义", description = "按 id 逻辑删除")
    public R<Void> deleteById(
            @Parameter(description = "左上角自定义ID") @RequestParam String id) {
        try {
            settingsCornerMapper.deleteById(id);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 删除左上角自定义失败: {}", e.getMessage());
            return R.fail("删除左上角自定义失败: " + e.getMessage());
        }
    }
}
