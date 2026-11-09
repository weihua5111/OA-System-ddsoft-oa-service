package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.AppClassifyService;
import org.flowengine.admin.application.business.service.AppService;
import org.flowengine.admin.application.dto.AppClassifyPageDTO;
import org.flowengine.admin.application.dto.AppClassifySaveDTO;
import org.flowengine.admin.application.vo.AppClassifyTreeVO;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.AppClassifyEntity;
import org.flowengine.admin.domain.model.business.entity.AppEntity;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 个人设置 - 应用分类管理控制器
 * 路径：/sys/appClassify/*
 * 参照oa-jees… AppClassifyController实现
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feAppClassifyAdminController")
@RequiredArgsConstructor
@Tag(name = "个人设置-应用分类管理", description = "应用分类管理相关接口")
@RequestMapping("/sys/appClassify")
public class AppClassifyAdminController {

    private final AppClassifyService appClassifyService;
    private final AppService appService;

    // ==================== 查询接口 ====================

    /**
     * 分类分页列表
     * 参照旧：POST /sys/appClassify/list
     */
    @SaCheckLogin
    @PostMapping("/list")
    @Operation(summary = "分类分页列表")
    public R<PageVO<AppClassifyEntity>> list(@RequestBody AppClassifyPageDTO dto) {
        log.info("分类分页列表: pageNum={}, pageSize={}", dto.getPageNum(), dto.getPageSize());
        return R.ok(appClassifyService.page(dto));
    }

    /**
     * 获取分类列表
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取分类列表")
    public R<List<AppClassifyEntity>> listAll() {
        log.info("获取分类列表");
        return R.ok(appClassifyService.list());
    }

    /**
     * 获取显示的分类列表
     */
    @SaCheckLogin
    @GetMapping("/show")
    @Operation(summary = "获取显示的分类列表")
    public R<List<AppClassifyEntity>> listShow() {
        log.info("获取显示的分类列表");
        return R.ok(appClassifyService.listShow());
    }

    /**
     * 获取应用页面可见的分类列表
     * 只返回应用分类表单里「在应用页面显示」开关打开的分类，供 /wecom/apps-standalone 使用；
     * 分类不返回时其下应用也不会被前端拉取，从数据入口保证「分类不显示则应用不显示」。
     */
    @SaCheckLogin
    @GetMapping("/listForAppPage")
    @Operation(summary = "获取应用页面可见的分类列表")
    public R<List<AppClassifyEntity>> listForAppPage() {
        return R.ok(appClassifyService.listForAppPage());
    }

    /**
     * 获取分类树形结构
     * 参照旧：GET /sys/appClassify/getTree
     */
    @SaCheckLogin
    @PostMapping("/getTree")
    @Operation(summary = "获取分类树形结构")
    public R<List<AppClassifyTreeVO>> getTree() {
        log.info("获取分类树形结构");
        return R.ok(appClassifyService.getTree());
    }

    /**
     * 根据业务类型获取分类树
     * 用于表单分类等场景
     */
    @SaCheckLogin
    @GetMapping("/tree")
    @Operation(summary = "根据业务类型获取分类树")
    public R<List<AppClassifyTreeVO>> getTreeByBusinessType(@Parameter(description = "业务类型") @RequestParam(required = false) String businessType) {
        log.info("根据业务类型获取分类树: businessType={}", businessType);
        return R.ok(appClassifyService.getTreeByBusinessType(businessType));
    }

    /**
     * 检查一级分类的业务类型是否重复
     */
    @SaCheckLogin
    @GetMapping("/checkBusinessType")
    @Operation(summary = "检查一级分类的业务类型是否重复")
    public R<Boolean> checkBusinessTypeUnique(
            @Parameter(description = "业务类型") @RequestParam String businessType,
            @Parameter(description = "排除的分类ID") @RequestParam(required = false) Long excludeId) {
        log.info("检查业务类型唯一性: businessType={}, excludeId={}", businessType, excludeId);
        boolean unique = appClassifyService.checkBusinessTypeUnique(businessType, excludeId);
        return R.ok(unique);
    }

    /**
     * 获取分类详情
     * 参照旧：GET /sys/appClassify/get
     */
    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取分类详情")
    public R<AppClassifyEntity> getById(@Parameter(description = "分类ID") @RequestParam Long id) {
        log.info("获取分类详情: id={}", id);
        return R.ok(appClassifyService.getById(id));
    }

    /**
     * 根据父级ID获取子分类
     */
    @SaCheckLogin
    @GetMapping("/children")
    @Operation(summary = "根据父级ID获取子分类")
    public R<List<AppClassifyTreeVO>> getChildren(@RequestParam Long parentId) {
        log.info("根据父级ID获取子分类: parentId={}", parentId);
        return R.ok(appClassifyService.getChildrenByParentId(parentId));
    }

    /**
     * 根据ID列表获取分类
     * 参照旧：GET /sys/appClassify/getListByIds
     */
    @SaCheckLogin
    @GetMapping("/getListByIds")
    @Operation(summary = "根据ID列表获取分类")
    public R<List<AppClassifyEntity>> getListByIds(@RequestParam List<Long> ids) {
        log.info("根据ID列表获取分类: ids={}", ids);
        return R.ok(appClassifyService.listByIds(ids));
    }

    /**
     * 获取分类下的应用
     */
    @SaCheckLogin
    @GetMapping("/{id}/apps")
    @Operation(summary = "获取分类下的应用")
    public R<List<AppEntity>> getAppsByClassifyId(@PathVariable Long id) {
        log.info("获取分类下的应用: id={}", id);
        return R.ok(appService.listByClassifyId(id));
    }

    // ==================== 保存接口 ====================

    /**
     * 保存分类
     * 参照旧：POST /sys/appClassify/save
     */
    @SaCheckPermission("sys:appClassify:add")
    @PostMapping("/save")
    @Operation(summary = "保存分类")
    public R<Void> save(@Validated @RequestBody AppClassifySaveDTO dto) {
        appClassifyService.saveClassify(dto);
        return R.ok();
    }

    // ==================== 删除接口 ====================

    /**
     * 删除分类
     * 参照旧：POST /sys/appClassify/del
     */
    @SaCheckPermission("sys:appClassify:remove")
    @PostMapping("/del")
    @Operation(summary = "删除分类")
    public R<Void> delete(@Parameter(description = "分类ID") @RequestParam Long id) {
        log.info("删除分类: id={}", id);
        return toAjax(appClassifyService.deleteClassify(id));
    }

    /**
     * 批量删除分类
     * 参照旧：POST /sys/appClassify/delBatch
     */
    @SaCheckPermission("sys:appClassify:remove")
    @PostMapping("/delBatch")
    @Operation(summary = "批量删除分类")
    public R<Void> deleteBatch(@RequestBody List<Long> ids) {
        log.info("批量删除分类: ids={}", ids);
        return toAjax(appClassifyService.deleteBatch(ids));
    }

    // ==================== 辅助方法 ====================

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
