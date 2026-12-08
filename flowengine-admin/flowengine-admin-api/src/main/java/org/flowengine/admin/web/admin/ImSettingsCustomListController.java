package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.ImSettingsCustomList;
import org.flowengine.admin.infrastructure.business.mapper.ImSettingsCustomListMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

/**
 * IM设置 - 列表自定义（首页快捷链接，设置页 8.7）
 * <p>对应前端 fetchSaveCustomList / fetchDeleteCustomList，URL 前缀与参数名沿用前端约定。
 * 与 V2 联系人分组表 im_custom_list 字段模型不同，本 Controller 服务设置页快捷链接功能。</p>
 *
 */
@Slf4j
@RestController("feImSettingsCustomListController")
@RequiredArgsConstructor
@RequestMapping("/admin/imCustomList")
@Tag(name = "IM设置-列表自定义", description = "首页快捷链接自定义的新增/更新/删除")
public class ImSettingsCustomListController {

    private final ImSettingsCustomListMapper settingsCustomListMapper;

    @SaCheckLogin
    @PostMapping("/add")
    @Operation(summary = "新增/更新列表自定义", description = "customListId 为空新增，否则更新")
    public R<Void> add(@RequestBody ImSettingsCustomList setting) {
        try {
            if (setting == null) {
                return R.fail("保存失败：参数为空");
            }
            if (setting.getCustomListId() == null || setting.getCustomListId().isEmpty()) {
                settingsCustomListMapper.insert(setting);
            } else {
                settingsCustomListMapper.updateById(setting);
            }
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 保存列表自定义失败: {}", e.getMessage());
            return R.fail("保存列表自定义失败: " + e.getMessage());
        }
    }

    @SaCheckLogin
    @GetMapping("/deleteById")
    @Operation(summary = "删除列表自定义", description = "按 id 逻辑删除")
    public R<Void> deleteById(
            @Parameter(description = "列表自定义ID") @RequestParam String id) {
        try {
            settingsCustomListMapper.deleteById(id);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 删除列表自定义失败: {}", e.getMessage());
            return R.fail("删除列表自定义失败: " + e.getMessage());
        }
    }
}
