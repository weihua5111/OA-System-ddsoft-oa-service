package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.lang.tree.Tree;
import cn.hutool.core.convert.Convert;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.idempotent.annotation.RepeatSubmit;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.system.domain.bo.SysDeptBo;
import org.flowengine.system.domain.vo.SysDeptVo;
import org.flowengine.system.service.ISysDeptService;
import org.flowengine.system.service.ISysPostService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 部门信息
 *
 * @author 陈伟华
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/dept")
public class SysDeptController extends BaseController {

    private final ISysDeptService deptService;
    private final ISysPostService postService;

    /**
     * 获取部门列表
     */
    @SaCheckPermission("system:dept:list")
    @GetMapping("/list")
    public R<List<SysDeptVo>> list(SysDeptBo dept) {
        List<SysDeptVo> depts = deptService.selectDeptList(dept);
        return R.ok(depts);
    }

    /**
     * 查询部门列表（排除节点）
     *
     * @param deptId 部门ID
     */
    @SaCheckPermission("system:dept:list")
    @GetMapping("/list/exclude/{deptId}")
    public R<List<SysDeptVo>> excludeChild(@PathVariable(value = "deptId", required = false) Long deptId) {
        List<SysDeptVo> depts = deptService.selectDeptList(new SysDeptBo());
        depts.removeIf(d -> d.getDeptId().equals(deptId)
            || StringUtils.splitList(d.getAncestors()).contains(Convert.toStr(deptId)));
        return R.ok(depts);
    }

    /**
     * 根据部门编号获取详细信息
     *
     * @param deptId 部门ID
     */
    @SaCheckPermission("system:dept:query")
    @GetMapping(value = "/{deptId}")
    public R<SysDeptVo> getInfo(@PathVariable Long deptId) {
        deptService.checkDeptDataScope(deptId);
        return R.ok(deptService.selectDeptById(deptId));
    }

    /**
     * 新增部门
     */
    @SaCheckPermission("system:dept:add")
    @Log(title = "部门管理", businessType = BusinessType.INSERT)
    @RepeatSubmit()
    @PostMapping
    public R<Void> add(@Validated @RequestBody SysDeptBo dept) {
        if (!deptService.checkDeptNameUnique(dept)) {
            return R.fail("新增部门'" + dept.getDeptName() + "'失败，部门名称已存在");
        }
        return toAjax(deptService.insertDept(dept));
    }

    /**
     * 修改部门
     */
    @SaCheckPermission("system:dept:edit")
    @Log(title = "部门管理", businessType = BusinessType.UPDATE)
    @RepeatSubmit()
    @PutMapping
    public R<Void> edit(@Validated @RequestBody SysDeptBo dept) {
        Long deptId = dept.getDeptId();
        deptService.checkDeptDataScope(deptId);
        if (!deptService.checkDeptNameUnique(dept)) {
            return R.fail("修改部门'" + dept.getDeptName() + "'失败，部门名称已存在");
        } else if (dept.getParentId().equals(deptId)) {
            return R.fail("修改部门'" + dept.getDeptName() + "'失败，上级部门不能是自己");
        } else if (StringUtils.equals(SystemConstants.DISABLE, dept.getStatus())) {
            if (deptService.selectNormalChildrenDeptById(deptId) > 0) {
                return R.fail("该部门包含未停用的子部门!");
            } else if (deptService.checkDeptExistUser(deptId)) {
                return R.fail("该部门下存在已分配用户，不能禁用!");
            }
        }
        return toAjax(deptService.updateDept(dept));
    }

    /**
     * 删除部门
     *
     * @param deptId 部门ID
     */
    @SaCheckPermission("system:dept:remove")
    @Log(title = "部门管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{deptId}")
    public R<Void> remove(@PathVariable Long deptId) {
        if (SystemConstants.DEFAULT_DEPT_ID.equals(deptId)) {
            return R.warn("默认部门,不允许删除");
        }
        if (deptService.hasChildByDeptId(deptId)) {
            return R.warn("存在下级部门,不允许删除");
        }
        if (deptService.checkDeptExistUser(deptId)) {
            return R.warn("部门存在用户,不允许删除");
        }
        if (postService.countPostByDeptId(deptId) > 0) {
            return R.warn("部门存在岗位,不允许删除");
        }
        deptService.checkDeptDataScope(deptId);
        return toAjax(deptService.deleteDeptById(deptId));
    }

    /**
     * 获取部门选择框列表
     *
     * @param deptIds 部门ID串
     */
    @SaCheckPermission("system:dept:query")
    @GetMapping("/optionselect")
    public R<List<SysDeptVo>> optionselect(@RequestParam(required = false) Long[] deptIds) {
        return R.ok(deptService.selectDeptByIds(deptIds == null ? null : List.of(deptIds)));
    }

    /**
     * 懒加载部门树（兼容oa-jees…系统前端）
     * GET /system/dept/lazyTree?parentId=xxx
     */
    @SaCheckPermission("system:dept:query")
    @GetMapping("/lazyTree")
    public R<List<Tree<Long>>> lazyTree(@RequestParam(required = false) Long parentId) {
        SysDeptBo bo = new SysDeptBo();
        bo.setParentId(parentId);
        List<Tree<Long>> trees = deptService.selectDeptTreeList(bo);
        return R.ok(trees);
    }

    /**
     * 获取全量部门列表（不受 @DataPermission 数据权限过滤）。
     * 用途：新增/编辑部门时「上级部门」下拉需要看到所有可选父部门（包括其他顶级部门）。
     * 鉴权：必须拥有 system:dept:add 或 system:dept:edit 权限（按 OR 模式）。
     * GET /system/dept/listAll
     */
    @SaCheckPermission(value = {"system:dept:add", "system:dept:edit"}, mode = SaMode.OR)
    @GetMapping("/listAll")
    public R<List<SysDeptVo>> listAll() {
        // 直接调用基础 selectList（不走有 @DataPermission 注解的 selectDeptList）
        return R.ok(deptService.selectDeptListAll());
    }

    /**
     * 全部部门扁平列表（兼容原 admin 的 /fe/admin/sys/dept/all）。
     *
     * <p>20261118 部门去重：原 admin 的 getTree/getAll 是「只需登录」的读端点，
     * 供设计器部门选择器 / 会议部门树 / 桌面端可见性候选使用。迁到 system 后保持
     * 「只要求登录、不加 @SaCheckPermission」的口径，避免普通用户下拉框拿不到数据。
     * 取数与 {@link #listAll()} 同源（selectDeptListAll，跨租户、无数据权限过滤）。</p>
     */
    @GetMapping("/all")
    public R<List<SysDeptVo>> all() {
        return R.ok(deptService.selectDeptListAll());
    }

    /**
     * 部门树（children 嵌套，兼容原 admin 的 /fe/admin/sys/dept/tree）。
     *
     * <p>20261118：按 parentId 组装 {@link SysDeptVo#getChildren()}，
     * 节点字段与扁平列表一致，前端 mapDeptTree / DepartmentSelector 无需改字段。</p>
     */
    @GetMapping("/tree")
    public R<List<SysDeptVo>> tree() {
        List<SysDeptVo> all = deptService.selectDeptListAll();
        return R.ok(buildTree(all));
    }

    /** 由扁平列表按 parentId=0 组装树；无 parentId 匹配的节点挂到根。 */
    private List<SysDeptVo> buildTree(List<SysDeptVo> all) {
        java.util.Map<Long, SysDeptVo> byId = new java.util.LinkedHashMap<>();
        for (SysDeptVo d : all) {
            if (d != null && d.getDeptId() != null) {
                d.setChildren(new java.util.ArrayList<>());
                byId.put(d.getDeptId(), d);
            }
        }
        List<SysDeptVo> roots = new java.util.ArrayList<>();
        for (SysDeptVo d : all) {
            if (d == null || d.getDeptId() == null) continue;
            Long pid = d.getParentId();
            SysDeptVo parent = (pid == null) ? null : byId.get(pid);
            if (parent == null || java.util.Objects.equals(pid, d.getDeptId())) {
                roots.add(d);
            } else {
                parent.getChildren().add(d);
            }
        }
        return roots;
    }

}
