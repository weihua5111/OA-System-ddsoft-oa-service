package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.ImMsgJinyanSetting;
import org.flowengine.admin.infrastructure.business.mapper.ImMsgJinyanSettingMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

/**
 * IM设置 - 全局禁言配置（设置页 8.5）
 * <p>对应前端 fetchSaveJinyanSet / fetchDeleteJinyanSet，URL 前缀与参数名沿用前端约定。</p>
 *
 */
@Slf4j
@RestController("feImMsgJinyanSettingController")
@RequiredArgsConstructor
@RequestMapping("/admin/imMsgJinyanSetting")
@Tag(name = "IM设置-全局禁言", description = "全局禁言配置的新增/更新/删除")
public class ImMsgJinyanSettingController {

    private final ImMsgJinyanSettingMapper msgJinyanSettingMapper;

    @SaCheckPermission("system:im:edit")
    @PostMapping("/saveImMsgJinyanSetting")
    @Operation(summary = "保存全局禁言设置", description = "新增或更新一条全局禁言配置")
    public R<Void> saveImMsgJinyanSetting(@RequestBody ImMsgJinyanSetting setting) {
        try {
            if (setting == null) {
                return R.fail("保存失败：参数为空");
            }
            if (setting.getMsgJinyanId() == null) {
                msgJinyanSettingMapper.insert(setting);
            } else {
                msgJinyanSettingMapper.updateById(setting);
            }
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 保存全局禁言配置失败: {}", e.getMessage());
            return R.fail("保存全局禁言配置失败: " + e.getMessage());
        }
    }

    @SaCheckPermission("system:im:remove")
    @GetMapping("/deleteImMsgJinyanSettingAllById")
    @Operation(summary = "删除全局禁言设置", description = "按 msgJinyanId 逻辑删除")
    public R<Void> deleteImMsgJinyanSettingAllById(
            @Parameter(description = "全局禁言配置ID") @RequestParam Long msgJinyanId) {
        try {
            msgJinyanSettingMapper.deleteById(msgJinyanId);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 删除全局禁言配置失败: {}", e.getMessage());
            return R.fail("删除全局禁言配置失败: " + e.getMessage());
        }
    }
}
