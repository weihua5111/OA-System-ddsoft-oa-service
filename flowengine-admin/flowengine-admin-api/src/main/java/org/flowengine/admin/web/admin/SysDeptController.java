package org.flowengine.admin.web.admin;

import com.baomidou.mybatisplus.core.metadata.IPage;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.SysDeptSaveDTO;
import org.flowengine.admin.application.service.SysDeptApplicationService;
import org.flowengine.admin.domain.entity.SysDeptEntity;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 系统部门管理REST API
 * 参照oa-jees… jeespring OfficeController实现
 */
@Slf4j
@RestController("feSysDeptController")
@RequiredArgsConstructor
@RequestMapping("/fe/admin/sys/dept")
@Tag(name = "系统部门管理", description = "部门管理相关接口")
public class SysDeptController {

    private final SysDeptApplicationService deptService;

    @GetMapping("/tree")
    @Operation(summary = "获取部门树")
    public R<List<SysDeptEntity>> getTree() {
        List<SysDeptEntity> tree = deptService.findTree();
        return R.ok(tree);
    }

    @GetMapping("/tree/exclude/{deptId}")
    @Operation(summary = "获取部门树（排除指定部门）")
    public R<List<SysDeptEntity>> getTreeExclude(
            @Parameter(description = "要排除的部门ID") @PathVariable Long deptId) {
        List<SysDeptEntity> tree = deptService.findTreeExclude(deptId);
        return R.ok(tree);
    }

    @GetMapping("/all")
    @Operation(summary = "获取所有部门列表")
    public R<List<SysDeptEntity>> getAll() {
        List<SysDeptEntity> depts = deptService.findAll();
        return R.ok(depts);
    }

    @GetMapping("/page")
    @Operation(summary = "分页查询部门列表")
    public R<IPage<SysDeptEntity>> page(
            @Parameter(description = "部门名称") @RequestParam(required = false) String deptName,
            @Parameter(description = "状态") @RequestParam(required = false) String status,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize) {
        IPage<SysDeptEntity> page = deptService.findPage(deptName, status, pageNum, pageSize);
        return R.ok(page);
    }

    @GetMapping("/{deptId}")
    @Operation(summary = "获取部门详情")
    public R<SysDeptEntity> getDetail(
            @Parameter(description = "部门ID") @PathVariable Long deptId) {
        SysDeptEntity dept = deptService.getById(deptId);
        return R.ok(dept);
    }

    @GetMapping("/parent/{parentId}")
    @Operation(summary = "获取父部门下的子部门")
    public R<List<SysDeptEntity>> getByParentId(
            @Parameter(description = "父部门ID") @PathVariable Long parentId) {
        List<SysDeptEntity> depts = deptService.findByParentId(parentId);
        return R.ok(depts);
    }

    // 20261017-chenweihua-安全加固（N-07，审计报告 P1）：本类原先「@SaCheck 注解数为 0」，
    // 而全局 Sa-Token 拦截器只做 checkLogin()，于是任意登录用户可增删改部门、批量删除。
    // 部门是数据权限的维度，部门树被篡改/删除会让大量用户的可见数据范围错乱。
    //
    // 本轮只给「写」端点加注解（add/edit/remove），权限码取自 sys_menu 实测存在的值。
    // 读端点（/tree、/all、/page、/{deptId}、/parent/*）本轮刻意不加：它们是各类表单
    // 「部门选择器」的数据来源，若一并收紧会让没有 dept 权限的普通员工打开表单即 403，
    // 属于用一次安全修复换一个可用性回归。是否收紧读端点需先与前端确认调用方，见报告建议。
    @SaCheckPermission("system:dept:add")
    @PostMapping
    @Operation(summary = "创建部门")
    public R<SysDeptEntity> create(@Validated @RequestBody SysDeptSaveDTO dto) {
        SysDeptEntity dept = deptService.create(dto);
        return R.ok(dept);
    }

    @SaCheckPermission("system:dept:edit")
    @PutMapping("/{deptId}")
    @Operation(summary = "更新部门")
    public R<SysDeptEntity> update(
            @Parameter(description = "部门ID") @PathVariable Long deptId,
            @Validated @RequestBody SysDeptSaveDTO dto) {
        SysDeptEntity dept = deptService.update(deptId, dto);
        return R.ok(dept);
    }

    @SaCheckPermission("system:dept:remove")
    @DeleteMapping("/{deptId}")
    @Operation(summary = "删除部门")
    public R<Void> delete(
            @Parameter(description = "部门ID") @PathVariable Long deptId) {
        deptService.delete(deptId);
        return R.ok();
    }

    @SaCheckPermission("system:dept:remove")
    @DeleteMapping("/batch")
    @Operation(summary = "批量删除部门")
    public R<Integer> deleteBatch(
            @Parameter(description = "部门ID，多个用逗号分隔") @RequestParam String ids) {
        int count = deptService.deleteBatch(ids);
        return R.ok(count);
    }

    @GetMapping("/check/deptName")
    @Operation(summary = "检查部门名称是否唯一")
    public R<Boolean> checkDeptNameUnique(
            @Parameter(description = "父部门ID") @RequestParam Long parentId,
            @Parameter(description = "部门名称") @RequestParam String deptName,
            @Parameter(description = "排除的部门ID") @RequestParam(required = false) Long excludeDeptId) {
        // 功能待实现：需要注入 DeptService 并实现唯一性检查
        // 依赖：deptService.checkNameUnique(parentId, deptName, excludeDeptId)
        log.warn("部门名称唯一性检查功能待实现: parentId={}, deptName={}", parentId, deptName);
        return R.ok(true);
    }
}
