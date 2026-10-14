package org.flowengine.web.form;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.application.form.dto.*;
import org.flowengine.application.form.service.FormDesignApplicationService;
import org.flowengine.domain.model.form.aggregate.FormDesignGroup;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-表单设计 Controller（兼容旧版 API）
 * 迁移自 jeespring-formdesign/FormDesignController.java
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/formDesign")
public class FormDesignController {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormDesignController.class);

    private final FormDesignApplicationService formDesignService;

    // ==================== 表单基本信息操作 ====================

    /**
     * 20260328-陈伟华-保存表单基本信息
     * <p>
     * 加权限码：表单设计内容里可携带宏控件回调脚本，前端 macroCommon 会以 eval 执行它。
     * 因此"能写表单设计"实际上等价于"能在其他用户浏览器里执行 JS"，必须收口到授权角色，
     * 不能停留在"已登录即可调用"。
     */
    @SaCheckPermission("form:design:edit")
    @PostMapping("/formSave")
    public R<Integer> formSave(@RequestBody FormDesignSaveDTO dto) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            FormDesignVO result = formDesignService.saveForm(dto, userId, userName);
            return R.ok(result.getFormId());
        } catch (Exception e) {
            log.error("保存表单失败", e);
            return R.fail("保存失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取表单信息
     */
    @GetMapping("/getFormInfo")
    public R<FormDesignVO> getFormInfo(@RequestParam Integer formId) {
        try {
            FormDesignVO result = formDesignService.getById(formId);
            if (result != null) {
                return R.ok(result);
            } else {
                return R.fail("表单不存在");
            }
        } catch (Exception e) {
            log.error("获取表单信息失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-查询表单列表
     */
    @GetMapping("/findFormList")
    public R<List<FormDesignVO>> findFormList(
            @RequestParam(required = false) String formName,
            @RequestParam(required = false) String formGroup,
            @RequestParam(required = false) String description,
            @RequestParam(required = false, defaultValue = "updateTime desc") String order) {
        try {
            List<FormDesignVO> result = formDesignService.findAll(formName, formGroup, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询表单列表失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-删除表单
     */
    @SaCheckPermission("form:design:remove")
    @DeleteMapping("/formDelete")
    public R<Void> formDelete(@RequestParam Integer... formId) {
        try {
            boolean result = formDesignService.deleteByIds(formId);
            if (result) {
                return R.ok();
            } else {
                return R.fail("删除失败");
            }
        } catch (Exception e) {
            log.error("删除表单失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }

    // ==================== 表单内容操作 ====================

    /**
     * 20260328-陈伟华-保存表单内容
     * 20260628-陈伟华-返回 {version}，便于前端确认实际保存的版本
     */
    // 与 formSave 同源：内容 JSON 含宏回调脚本，前端 eval 执行，必须鉴权
    @SaCheckPermission("form:design:edit")
    @PostMapping("/formContentSave")
    public R<Map<String, Integer>> formContentSave(@RequestBody FormDesignContentSaveDTO dto) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Integer savedVersion = formDesignService.saveContent(dto, userId);
            return R.ok("保存成功", Map.of("version", savedVersion));
        } catch (Exception e) {
            log.error("保存表单内容失败", e);
            String detail = e.getMessage();
            if (e.getCause() != null && e.getCause().getMessage() != null) {
                detail = detail + " | cause: " + e.getCause().getMessage();
            }
            return R.fail("保存失败：" + detail);
        }
    }

    /**
     * 20260328-陈伟华-获取表单内容
     */
    @GetMapping("/getFormContent")
    public R<String> getFormContent(
            @RequestParam Integer formId,
            @RequestParam(required = false, defaultValue = "-1") Integer version) {
        try {
            String content = formDesignService.getContent(formId, version);
            if (content != null) {
                return R.ok("获取成功", content);
            } else {
                return R.fail("表单内容不存在");
            }
        } catch (Exception e) {
            log.error("获取表单内容失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取表单内容（包含版本信息）
     */
    @GetMapping("/getFormContentByFormId")
    public R<Map<String, Object>> getFormContentByFormId(@RequestParam Integer formId) {
        try {
            String content = formDesignService.getContent(formId, null);
            FormDesignVO form = formDesignService.getById(formId);
            if (content != null || form != null) {
                return R.ok(Map.of(
                        "content", content != null ? content : "",
                        "version", form != null ? form.getFormVersion() : 1
                ));
            } else {
                return R.fail("表单不存在");
            }
        } catch (Exception e) {
            log.error("获取表单内容失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-删除表单内容
     */
    @SaCheckPermission("form:design:remove")
    @DeleteMapping("/formContentDelete")
    public R<Void> formContentDelete(
            @RequestParam Integer formId,
            @RequestParam Integer formVersion) {
        try {
            boolean result = formDesignService.deleteContent(formId, formVersion);
            if (result) {
                return R.ok();
            } else {
                return R.fail("删除失败");
            }
        } catch (Exception e) {
            log.error("删除表单内容失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }

    // ==================== 历史版本 ====================

    /**
     * 20260328-陈伟华-获取表单版本列表
     */
    @GetMapping("/getFormVersionList")
    public R<List<String>> getFormVersionList(@RequestParam Integer formId) {
        try {
            List<String> versions = formDesignService.getFormVersionList(formId);
            return R.ok(versions);
        } catch (Exception e) {
            log.error("获取表单版本列表失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-查看历史版本
     */
    @GetMapping("/versionHistory")
    public R<Map<String, Object>> versionHistory(
            @RequestParam Integer formId,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        try {
            Map<String, Object> result = formDesignService.getVersionHistory(formId, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取历史版本失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-表单预览（包含动态数据）
     */
    @GetMapping("/formContentView")
    public R<String> formContentView(
            @RequestParam Integer formId,
            @RequestParam(required = false, defaultValue = "-1") Integer version) {
        try {
            String content = formDesignService.getFormPreview(formId, version);
            if (content != null) {
                return R.ok("预览成功", content);
            } else {
                return R.fail("表单不存在");
            }
        } catch (Exception e) {
            log.error("表单预览失败", e);
            return R.fail("预览失败：" + e.getMessage());
        }
    }

    /**
     * 20260706-陈伟华-获取表单字段列表（对齐前端 FormManagementPanel.vue 的调用）
     * <p>
     * 响应体：{@code R<List<FormFieldVO>>}，前端拿到的是 {@code { code, msg, data: [FormFieldVO] }}，
     * 经过 request 包装层解包后是 List<FormFieldVO>，FormManagementPanel 的 normalizeFormField()
     * 能直接识别 fieldId/fieldName/fieldType/parentId/readonly/display/required。
     * </p>
     */
    @GetMapping("/getFormFields")
    public R<List<FormFieldVO>> getFormFields(
            @RequestParam Integer formId,
            @RequestParam(required = false, defaultValue = "-1") Integer version) {
        try {
            List<FormFieldVO> fields = formDesignService.getFormFields(formId, version);
            return R.ok(fields);
        } catch (Exception e) {
            log.error("获取表单字段失败: formId={}, version={}", formId, version, e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-表单树形结构
     */
    @GetMapping("/treeData")
    public R<List<Map<String, Object>>> treeData(
            @RequestParam(required = false, defaultValue = "updateTime desc") String order) {
        try {
            List<Map<String, Object>> tree = formDesignService.getFormTree(order);
            return R.ok(tree);
        } catch (Exception e) {
            log.error("获取表单树失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-表单分页列表
     *
     * 20261014-chenweihua：可见范围收敛在应用服务内完成——
     * 管理员看全部，非管理员只看自己创建的（按 form_design.create_by 过滤）。
     */
    @PostMapping("/findFormPage")
    public R<Map<String, Object>> findFormPage(@RequestBody FormDesignQueryDTO query) {
        try {
            Map<String, Object> result = formDesignService.findFormPage(query);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询表单分页列表失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20261014-chenweihua-当前登录用户是否为管理员
     *
     * 用途：表单选择器（如项目配置页「绑定表单」）据此决定展示全部表单还是仅本人创建的表单，
     * 并给出对应提示文案。数据可见范围仍由后端强制控制，此接口仅用于前端展示层适配。
     */
    @GetMapping("/isAdmin")
    public R<Boolean> isAdmin() {
        try {
            return R.ok(formDesignService.isCurrentUserAdmin());
        } catch (Exception e) {
            log.error("判断当前用户管理员身份失败", e);
            return R.fail("判断失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-趋势分析
     */
    @GetMapping("/formDataTrendAnalysis")
    public R<Map<String, Object>> formDataTrendAnalysis(
            @RequestParam(required = false) String userId,
            @RequestParam Integer formId,
            @RequestParam(required = false) String paramDeptId) {
        try {
            Map<String, Object> result = formDesignService.getFormDataTrendAnalysis(formId, userId, paramDeptId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("趋势分析失败", e);
            return R.fail("分析失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取宏控件值
     */
    @GetMapping("/getMacroValue")
    public R<String> getMacroValue(
            @RequestParam Integer formId,
            @RequestParam String content) {
        try {
            String result = formDesignService.getMacroValue(content);
            return R.ok("获取成功", result);
        } catch (Exception e) {
            log.error("获取宏控件值失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    // ==================== 发布生命周期 ====================

    /**
     * 20260405-发布表单
     * 包含：校验表单 JSON 完整性、版本控制、发布时间戳记录
     * 
     * 状态流转：草稿(DRAFT) → 已发布(PUBLISHED) 或 已下线(DEPRECATED) → 已发布(PUBLISHED)
     */
    // 发布会把宏脚本推向所有填表用户，收口到授权角色
    @SaCheckPermission("form:design:edit")
    @PostMapping("/publish/{formId}")
    public R<FormDesignVO> publish(@PathVariable Integer formId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            FormDesignVO result = formDesignService.publish(formId, userId, userName);
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            log.warn("发布表单失败-不存在: formId={}", formId, e);
            return R.fail(e.getMessage());
        } catch (IllegalStateException e) {
            log.warn("发布表单失败-状态不允许: formId={}", formId, e);
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("发布表单失败: formId={}", formId, e);
            return R.fail("发布失败：" + e.getMessage());
        }
    }

    /**
     * 20260405-下线表单
     * 将表单从已发布状态切换为已下线状态
     * 
     * 状态流转：已发布(PUBLISHED) → 已下线(DEPRECATED)
     */
    @SaCheckPermission("form:design:edit")
    @PostMapping("/undeploy/{formId}")
    public R<FormDesignVO> undeploy(@PathVariable Integer formId) {
        try {
            FormDesignVO result = formDesignService.undeploy(formId);
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            log.warn("下线表单失败-不存在: formId={}", formId, e);
            return R.fail(e.getMessage());
        } catch (IllegalStateException e) {
            log.warn("下线表单失败-状态不允许: formId={}", formId, e);
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("下线表单失败: formId={}", formId, e);
            return R.fail("下线失败：" + e.getMessage());
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * 20260328-陈伟华-检查表单组件属性是否重复
     */
    private boolean checkComponentProp(String formContent) {
        // 简化实现，假设无重复
        return true;
    }
}
