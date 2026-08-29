package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.ImAssistantService;
import org.flowengine.admin.domain.model.business.entity.ImAssistant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * IM 小助手设置兼容控制器
 * 路径：/imAssistantSetting
 *
 * <p>目的：兼顾 j/trunk 前端 personal_setting 相关页面（开场白设置、聊天回复设置、IM配置）
 * 需要的小助手下拉列表接口 GET /imAssistantSetting/getSettingAll，
 * 该接口返回 [{ imAssistantSettingId, name }] 结构，供"生效小助手"多选使用。
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequestMapping("/imAssistantSetting")
@RequiredArgsConstructor
public class ImAssistantSettingCompatController {

    private final ImAssistantService service;

    /**
     * 获取全部小助手设置（供下拉/多选使用）
     * 输出字段名对其对齐 j 前端：imAssistantSettingId（实际取 id）、name
     */
    @SaCheckPermission("system:imAssistant:list")
    @GetMapping("/getSettingAll")
    public R<List<ImAssistantSettingOption>> getSettingAll() {
        List<ImAssistantSettingOption> options = service.listAll().stream()
                .map(a -> new ImAssistantSettingOption(a.getId(), a.getName()))
                .toList();
        return R.ok(options);
    }

    /**
     * 下拉选项组件
     */
    public record ImAssistantSettingOption(Long imAssistantSettingId, String name) {
        public static ImAssistantSettingOption of(ImAssistant assistant) {
            return new ImAssistantSettingOption(assistant.getId(), assistant.getName());
        }
    }
}