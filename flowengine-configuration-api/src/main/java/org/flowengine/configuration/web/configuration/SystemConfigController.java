package org.flowengine.configuration.web.configuration;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.configuration.application.configuration.dto.*;
import org.flowengine.configuration.application.configuration.service.SystemConfigApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟建-系统配置管理 Controller
 * 提供系统配置管理的RESTful API 接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/config")
public class SystemConfigController {

    private final SystemConfigApplicationService configService;

    // ==================== 系统配置 ====================

    /**
     * 查询系统配置
     * GET /config/findData
     */
    @GetMapping("/findData")
    public R<SystemConfigVO> findData() {
        try {
            SystemConfigVO vo = configService.findConfig();
            return R.ok(vo);
        } catch (Exception e) {
            log.error("查询系统配置失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 更新系统配置
     * POST /config/updateInfo
     */
    @PostMapping("/updateInfo")
    @SaCheckPermission("system:config:edit")
    public R<Void> updateInfo(@RequestBody SystemConfigVO vo) {
        try {
            String userId = LoginHelper.getUsername();
            configService.updateConfig(vo, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("更新系统配置失败", e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    // ==================== 自定义皮肤（样式相关菜单） ====================

    /**
     * 保存自定义皮肤
     * POST /config/saveCssSettin
     */
    @PostMapping("/saveCssSettin")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveCssSettin(@RequestBody CssSettingVO vo) {
        try {
            String userId = LoginHelper.getUsername();
            configService.saveCssSetting(vo, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存皮肤配置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除自定义皮肤
     * POST /config/delCssSettin（按 id 删除）
     */
    @PostMapping("/delCssSettin")
    @SaCheckPermission("system:config:edit")
    public R<Void> delCssSettin(@RequestBody CssSettingVO vo) {
        try {
            if (vo.getId() == null) {
                return R.fail("缺少皮肤ID");
            }
            configService.deleteCssSetting(vo.getId());
            return R.ok();
        } catch (Exception e) {
            log.error("删除皮肤配置失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== 首页设置 ====================

    /**
     * 查询首页设置
     * GET /config/findIndexSetting
     */
    @GetMapping("/findIndexSetting")
    public R<List<IndexSettingVO>> findIndexSetting() {
        try {
            List<IndexSettingVO> list = configService.findIndexSettings();
            return R.ok(list);
        } catch (Exception e) {
            log.error("查询首页设置失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 保存首页设置
     * POST /config/saveIndexSetting
     */
    @PostMapping("/saveIndexSetting")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveIndexSetting(@RequestBody IndexSettingVO vo) {
        try {
            String userId = LoginHelper.getUsername();
            configService.saveIndexSetting(vo, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存首页设置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除首页设置
     * DELETE /config/deleteIndexSetting
     */
    @DeleteMapping("/deleteIndexSetting")
    @SaCheckPermission("system:config:edit")
    public R<Void> deleteIndexSetting(@RequestParam Long id) {
        try {
            configService.deleteIndexSetting(id);
            return R.ok();
        } catch (Exception e) {
            log.error("删除首页设置失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== 个人信息 ====================

    /**
     * 获取个人信息
     * GET /config/getPersion
     */
    @GetMapping("/getPersion")
    public R<PersonalInfoVO> getPersonalInfo() {
        try {
            String userId = LoginHelper.getUserIdStr();
            PersonalInfoVO vo = configService.getPersonalInfo(userId);
            return R.ok(vo);
        } catch (Exception e) {
            log.error("获取个人信息失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 保存个人信息
     * POST /config/savePersion
     */
    @PostMapping("/savePersion")
    @SaCheckPermission("system:config:edit")
    public R<Void> savePersonalInfo(@RequestBody PersonalInfoVO vo) {
        try {
            String userId = LoginHelper.getUserIdStr();
            configService.savePersonalInfo(vo, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存个人信息失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    // ==================== 应用图标 ====================

    /**
     * 查询应用图标列表
     * POST /config/findAppIcon
     */
    @PostMapping("/findAppIcon")
    public R<List<AppIconVO>> findAppIcons(@RequestBody AppIconVO vo) {
        try {
            List<AppIconVO> list = configService.findAppIcons(vo);
            return R.ok(list);
        } catch (Exception e) {
            log.error("查询应用图标失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 保存应用图标
     * POST /config/saveAppIcon
     */
    @PostMapping("/saveAppIcon")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveAppIcon(@RequestBody AppIconVO vo) {
        try {
            String userId = LoginHelper.getUsername();
            configService.saveAppIcon(vo, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存应用图标失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除应用图标
     * DELETE /config/deleteAppIcon
     */
    @DeleteMapping("/deleteAppIcon")
    @SaCheckPermission("system:config:edit")
    public R<Void> deleteAppIcon(@RequestParam Long id) {
        try {
            configService.deleteAppIcon(id);
            return R.ok();
        } catch (Exception e) {
            log.error("删除应用图标失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== B 组业务配置（business-setting.vue / service-config-setting.vue 消费，20261002 整改） ====================

    /**
     * 保存工资模块维护/监控人员
     * POST /config/saveWaga
     */
    @PostMapping("/saveWaga")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveWaga(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            boolean ok = configService.saveWaga(body, userId);
            return ok ? R.ok() : R.fail("保存工资配置失败");
        } catch (Exception e) {
            log.error("保存工资配置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 保存合同模块维护/监控人员
     * POST /config/saveContract
     */
    @PostMapping("/saveContract")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveContract(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            boolean ok = configService.saveContract(body, userId);
            return ok ? R.ok() : R.fail("保存合同配置失败");
        } catch (Exception e) {
            log.error("保存合同配置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 保存人事档案模块维护/监控人员
     * POST /config/saveRecord
     */
    @PostMapping("/saveRecord")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveRecord(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            boolean ok = configService.saveRecord(body, userId);
            return ok ? R.ok() : R.fail("保存人事档案配置失败");
        } catch (Exception e) {
            log.error("保存人事档案配置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 保存成员渠道权限
     * POST /config/saveMemberChannl
     */
    @PostMapping("/saveMemberChannl")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveMemberChannl(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            boolean ok = configService.saveMemberChannl(body, userId);
            return ok ? R.ok() : R.fail("保存成员渠道配置失败");
        } catch (Exception e) {
            log.error("保存成员渠道配置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除成员渠道权限
     * POST /config/delMemberChannl
     */
    @PostMapping("/delMemberChannl")
    @SaCheckPermission("system:config:edit")
    public R<Void> delMemberChannl(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            Object id = body.get("id");
            boolean ok = configService.delMemberChannl(id, userId);
            return ok ? R.ok() : R.fail("删除成员渠道配置失败");
        } catch (Exception e) {
            log.error("删除成员渠道配置失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 保存通讯录权限
     * POST /config/saveAddress
     */
    @PostMapping("/saveAddress")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveAddress(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            boolean ok = configService.saveAddress(body, userId);
            return ok ? R.ok() : R.fail("保存通讯录权限失败");
        } catch (Exception e) {
            log.error("保存通讯录权限失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除通讯录权限
     * POST /config/delAddress
     */
    @PostMapping("/delAddress")
    @SaCheckPermission("system:config:edit")
    public R<Void> delAddress(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            Object id = body.get("id");
            boolean ok = configService.delAddress(id, userId);
            return ok ? R.ok() : R.fail("删除通讯录权限失败");
        } catch (Exception e) {
            log.error("删除通讯录权限失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 保存 APP 首页选项卡
     * POST /config/saveAppIndex
     */
    @PostMapping("/saveAppIndex")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveAppIndex(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            boolean ok = configService.saveAppIndex(body, userId);
            return ok ? R.ok() : R.fail("保存APP首页选项卡失败");
        } catch (Exception e) {
            log.error("保存APP首页选项卡失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除 APP 首页选项卡
     * POST /config/dleAppIndex
     */
    @PostMapping("/dleAppIndex")
    @SaCheckPermission("system:config:edit")
    public R<Void> dleAppIndex(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            Object id = body.get("id");
            boolean ok = configService.dleAppIndex(id, userId);
            return ok ? R.ok() : R.fail("删除APP首页选项卡失败");
        } catch (Exception e) {
            log.error("删除APP首页选项卡失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 保存登录链接配置
     * POST /config/saveLoginUrl
     */
    @PostMapping("/saveLoginUrl")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveLoginUrl(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            boolean ok = configService.saveLoginUrl(body, userId);
            return ok ? R.ok() : R.fail("保存登录链接配置失败");
        } catch (Exception e) {
            log.error("保存登录链接配置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除登录链接配置
     * POST /config/delLoginUrl
     */
    @PostMapping("/delLoginUrl")
    @SaCheckPermission("system:config:edit")
    public R<Void> delLoginUrl(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            Object id = body.get("id");
            boolean ok = configService.delLoginUrl(id, userId);
            return ok ? R.ok() : R.fail("删除登录链接配置失败");
        } catch (Exception e) {
            log.error("删除登录链接配置失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20261112-chenweihua：查询帮文库首页配置
     * GET /config/findHelpDocs
     */
    @GetMapping("/findHelpDocs")
    public R<Map<String, Object>> findHelpDocs() {
        return R.ok(configService.findHelpDocs());
    }

    /**
     * 20261112-chenweihua：保存帮文库首页配置
     * POST /config/saveHelpDocs
     */
    @PostMapping("/saveHelpDocs")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveHelpDocs(@RequestBody Map<String, Object> body) {
        String userId = LoginHelper.getUsername();
        boolean ok = configService.saveHelpDocs(body, userId);
        return ok ? R.ok() : R.fail("保存文库配置失败");
    }

    /**
     * 保存 APP 引导页/URL 设置
     * POST /config/saveAppUrlSettin
     */
    @PostMapping("/saveAppUrlSettin")
    @SaCheckPermission("system:config:edit")
    public R<Void> saveAppUrlSettin(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            boolean ok = configService.saveAppUrlSettin(body, userId);
            return ok ? R.ok() : R.fail("保存APP引导页设置失败");
        } catch (Exception e) {
            log.error("保存APP引导页设置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除 APP 引导页/URL 设置
     * POST /config/dleAppUrlSettin
     */
    @PostMapping("/dleAppUrlSettin")
    @SaCheckPermission("system:config:edit")
    public R<Void> dleAppUrlSettin(@RequestBody Map<String, Object> body) {
        try {
            String userId = LoginHelper.getUsername();
            Object id = body.get("id");
            boolean ok = configService.dleAppUrlSettin(id, userId);
            return ok ? R.ok() : R.fail("删除APP引导页设置失败");
        } catch (Exception e) {
            log.error("删除APP引导页设置失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}
