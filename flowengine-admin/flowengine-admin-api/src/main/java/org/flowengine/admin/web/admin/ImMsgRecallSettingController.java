package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.ImMsgRecallSetting;
import org.flowengine.admin.infrastructure.business.mapper.ImMsgRecallSettingMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

/**
 * IM设置 - 可撤回配置（设置页 8.3）
 * <p>对应前端 fetchSaveRecallSet / fetchDeleteRecallSet，URL 前缀与参数名沿用前端约定。</p>
 *
 */
@Slf4j
@RestController("feImMsgRecallSettingController")
@RequiredArgsConstructor
@RequestMapping("/admin/imMsgRecallSetting")
@Tag(name = "IM设置-可撤回", description = "可撤回配置的新增/更新/删除")
public class ImMsgRecallSettingController {

    private final ImMsgRecallSettingMapper msgRecallSettingMapper;

    @SaCheckPermission("system:im:edit")
    @PostMapping("/saveImMsgRecallSetting")
    @Operation(summary = "保存可撤回设置", description = "新增或更新一条可撤回配置")
    public R<Void> saveImMsgRecallSetting(@RequestBody ImMsgRecallSetting setting) {
        try {
            if (setting == null) {
                return R.fail("保存失败：参数为空");
            }
            if (setting.getMsgRecallId() == null) {
                msgRecallSettingMapper.insert(setting);
            } else {
                msgRecallSettingMapper.updateById(setting);
            }
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 保存可撤回配置失败: {}", e.getMessage());
            return R.fail("保存可撤回配置失败: " + e.getMessage());
        }
    }

    @SaCheckPermission("system:im:remove")
    @GetMapping("/daleteImMsgRecallSetting")
    @Operation(summary = "删除可撤回设置", description = "按 msgRecallId 逻辑删除（前端参数名 dalete 拼写沿用）")
    public R<Void> daleteImMsgRecallSetting(
            @Parameter(description = "可撤回配置ID") @RequestParam Long msgRecallId) {
        try {
            msgRecallSettingMapper.deleteById(msgRecallId);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 删除可撤回配置失败: {}", e.getMessage());
            return R.fail("删除可撤回配置失败: " + e.getMessage());
        }
    }
}
