package org.flowengine.app.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemContextmenuConfigBo;
import org.flowengine.app.web.domain.vo.SystemContextmenuConfigVo;
import org.flowengine.app.web.service.ISystemContextmenuConfigService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 右键菜单配置管理
 */
@Slf4j
@Tag(name = "右键菜单配置管理", description = "右键菜单配置CRUD接口")
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/contextmenu-config")
public class SystemContextmenuConfigController {

    private final ISystemContextmenuConfigService contextmenuConfigService;

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建右键菜单配置")
    public R<Long> create(@RequestBody SystemContextmenuConfigBo bo) {
        return R.ok("创建成功", contextmenuConfigService.create(bo));
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新右键菜单配置")
    public R<Void> update(@RequestBody SystemContextmenuConfigBo bo) {
        return contextmenuConfigService.update(bo) ? R.ok() : R.fail("更新失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除右键菜单配置")
    public R<Void> delete(@RequestParam Long id) {
        return contextmenuConfigService.delete(id) ? R.ok() : R.fail("删除失败");
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取右键菜单配置详情")
    public R<SystemContextmenuConfigVo> get(@RequestParam Long id) {
        SystemContextmenuConfigVo vo = contextmenuConfigService.get(id);
        return vo != null ? R.ok(vo) : R.fail("配置不存在");
    }

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询右键菜单配置")
    public R<PageResult<SystemContextmenuConfigVo>> page(SystemContextmenuConfigBo bo) {
        if (bo.getPageNum() == null) bo.setPageNum(1);
        if (bo.getPageSize() == null) bo.setPageSize(20);
        List<SystemContextmenuConfigVo> list = contextmenuConfigService.queryPage(bo);
        PageResult<SystemContextmenuConfigVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        pageResult.setPageNo(bo.getPageNum());
        pageResult.setPageSize(bo.getPageSize());
        return R.ok(pageResult);
    }

    @SaCheckLogin
    @GetMapping("/get-matched")
    @Operation(summary = "获取匹配的右键菜单配置")
    public R<SystemContextmenuConfigVo> getMatched(
            @RequestParam(required = false) String currentUser,
            @RequestParam(required = false) String currentDepartment,
            @RequestParam(required = false) String currentRole) {
        return R.ok(contextmenuConfigService.getMatched(currentUser, currentDepartment, currentRole));
    }
}
