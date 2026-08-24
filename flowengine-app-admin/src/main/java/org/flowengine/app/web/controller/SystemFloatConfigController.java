package org.flowengine.app.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemFloatConfigBo;
import org.flowengine.app.web.domain.vo.SystemFloatConfigVo;
import org.flowengine.app.web.service.ISystemFloatConfigService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 悬浮窗配置管理
 */
@Slf4j
@Tag(name = "悬浮窗配置管理", description = "悬浮窗配置CRUD接口")
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/float-config")
public class SystemFloatConfigController {

    private final ISystemFloatConfigService floatConfigService;

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建悬浮窗配置")
    public R<Long> create(@RequestBody SystemFloatConfigBo bo) {
        return R.ok("创建成功", floatConfigService.create(bo));
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新悬浮窗配置")
    public R<Void> update(@RequestBody SystemFloatConfigBo bo) {
        return floatConfigService.update(bo) ? R.ok() : R.fail("更新失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除悬浮窗配置")
    public R<Void> delete(@RequestParam Long id) {
        return floatConfigService.delete(id) ? R.ok() : R.fail("删除失败");
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取悬浮窗配置详情")
    public R<SystemFloatConfigVo> get(@RequestParam Long id) {
        SystemFloatConfigVo vo = floatConfigService.get(id);
        return vo != null ? R.ok(vo) : R.fail("配置不存在");
    }

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询悬浮窗配置")
    public R<PageResult<SystemFloatConfigVo>> page(SystemFloatConfigBo bo) {
        if (bo.getPageNum() == null) bo.setPageNum(1);
        if (bo.getPageSize() == null) bo.setPageSize(20);
        List<SystemFloatConfigVo> list = floatConfigService.queryPage(bo);
        PageResult<SystemFloatConfigVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        pageResult.setPageNo(bo.getPageNum());
        pageResult.setPageSize(bo.getPageSize());
        return R.ok(pageResult);
    }

    @SaCheckLogin
    @GetMapping("/get-matched")
    @Operation(summary = "获取匹配的悬浮窗配置")
    public R<SystemFloatConfigVo> getMatched(
            @RequestParam(required = false) String currentUser,
            @RequestParam(required = false) String currentDepartment,
            @RequestParam(required = false) String currentRole) {
        return R.ok(floatConfigService.getMatched(currentUser, currentDepartment, currentRole));
    }
}
