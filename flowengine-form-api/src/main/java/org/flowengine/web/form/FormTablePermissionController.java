package org.flowengine.web.form;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.application.form.dto.FormPermissionDTO;
import org.flowengine.application.form.service.FormPermissionApplicationService;
import org.flowengine.infrastructure.form.mapper.FormTablePermissionMapper;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-表格设计权限 Controller
 * 迁移自 jeespring-formdesign/FormTableDesignController.java
 * 前端API: /tableDesign/* 和 /fe/tableDesign/*
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/tableDesign")
@Tag(name = "表格设计接口", description = "表格设计权限管理")
public class FormTablePermissionController {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormTablePermissionController.class);

    private final FormTablePermissionMapper formTablePermissionMapper;
    private final FormPermissionApplicationService formPermissionService;

    /**
     * 20260328-陈伟华-获取表格可使用人员列表
     */
    @GetMapping("/getTableUserList")
    public R<List<Map<String, Object>>> getTableUserList(@RequestParam Integer formId) {
        try {
            var list = formTablePermissionMapper.getTableUserList(formId);
            return R.ok(list);
        } catch (Exception e) {
            log.error("获取表格可使用人员列表失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-保存表格可使用人员
     */
    // R2-F-03：授权名单写操作收口到表单设计权限（复用已注册权限点 form:design:edit），防止普通用户自我授权
    @SaCheckPermission("form:design:edit")
    @PostMapping("/saveUser")
    public R<Void> saveUser(@RequestParam Integer formId, @RequestParam String userId) {
        try {
            formTablePermissionMapper.saveTableUser(formId, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存表格可使用人员失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-批量保存表格可使用人员
     */
    @SaCheckPermission("form:design:edit")
    @PostMapping("/batchSaveUsers")
    public R<Void> batchSaveUsers(@RequestParam Integer formId, @RequestBody List<String> userIds) {
        try {
            formTablePermissionMapper.batchSaveTableUser(formId, userIds);
            return R.ok();
        } catch (Exception e) {
            log.error("批量保存表格可使用人员失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-删除表格可使用人员
     */
    @SaCheckPermission("form:design:edit")
    @DeleteMapping("/deleteUser")
    public R<Void> deleteUser(@RequestParam Integer formId, @RequestParam String userId) {
        try {
            formTablePermissionMapper.deleteTableUser(formId, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("删除表格可使用人员失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-删除表格所有可使用人员
     */
    @SaCheckPermission("form:design:edit")
    @DeleteMapping("/deleteAllUser")
    public R<Void> deleteAllUser(@RequestParam Integer formId) {
        try {
            formTablePermissionMapper.deleteAllTableUser(formId);
            return R.ok();
        } catch (Exception e) {
            log.error("删除表格所有可使用人员失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-检查用户是否有表格访问权限
     */
    @GetMapping("/checkUser")
    public R<Boolean> checkUser(@RequestParam Integer formId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Integer count = formTablePermissionMapper.existsTableUser(formId, userId);
            return R.ok(count != null && count > 0);
        } catch (Exception e) {
            log.error("检查表格访问权限失败", e);
            return R.fail("检查失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取表格设计权限
     */
    @GetMapping("/getPermission")
    public R<FormPermissionDTO> getPermission(@RequestParam Integer formId) {
        try {
            var permission = formPermissionService.getPermission(formId);
            return R.ok(permission);
        } catch (Exception e) {
            log.error("获取表格设计权限失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-保存表格设计权限
     */
    @SaCheckPermission("form:design:edit")
    @PostMapping("/savePermission")
    public R<Void> savePermission(@RequestBody FormPermissionDTO dto) {
        try {
            String userId = LoginHelper.getUserIdStr();
            formPermissionService.savePermission(dto, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存表格设计权限失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 20260604-表格设计分页查询（兼容前端 /fe/tableDesign/findPage）
     */
    @SaCheckLogin
    @GetMapping("/findPage")
    @Operation(summary = "表格设计分页查询", description = "分页查询表格设计列表")
    public R<Map<String, Object>> findPage(
            @Parameter(description = "表单名称") @RequestParam(required = false) String formName,
            @Parameter(description = "表单分类") @RequestParam(required = false) String formGroup,
            @Parameter(description = "表单类型") @RequestParam(required = false) Integer type,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNo,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize) {
        try {
            Map<String, Object> result = formPermissionService.findFormPage(formName, formGroup, type, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("分页查询表格设计失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }
}
