package org.flowengine.app.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemAccessMonitoringConfigBo;
import org.flowengine.app.web.domain.vo.SystemAccessMonitoringConfigVo;
import org.flowengine.app.web.service.ISystemAccessMonitoringConfigService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 访问监控配置管理
 */
@Slf4j
@Tag(name = "访问监控配置管理", description = "访问监控配置CRUD接口")
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/access-monitoring-config")
public class SystemAccessMonitoringConfigController {

    private final ISystemAccessMonitoringConfigService accessMonitoringConfigService;

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建访问监控配置")
    public R<Long> create(@RequestBody SystemAccessMonitoringConfigBo bo) {
        return R.ok("创建成功", accessMonitoringConfigService.create(bo));
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新访问监控配置")
    public R<Void> update(@RequestBody SystemAccessMonitoringConfigBo bo) {
        return accessMonitoringConfigService.update(bo) ? R.ok() : R.fail("更新失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除访问监控配置")
    public R<Void> delete(@RequestParam Long id) {
        return accessMonitoringConfigService.delete(id) ? R.ok() : R.fail("删除失败");
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取访问监控配置详情")
    public R<SystemAccessMonitoringConfigVo> get(@RequestParam Long id) {
        SystemAccessMonitoringConfigVo vo = accessMonitoringConfigService.get(id);
        return vo != null ? R.ok(vo) : R.fail("配置不存在");
    }

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询访问监控配置")
    public R<PageResult<SystemAccessMonitoringConfigVo>> page(SystemAccessMonitoringConfigBo bo) {
        if (bo.getPageNum() == null) bo.setPageNum(1);
        if (bo.getPageSize() == null) bo.setPageSize(20);
        List<SystemAccessMonitoringConfigVo> list = accessMonitoringConfigService.queryPage(bo);
        PageResult<SystemAccessMonitoringConfigVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        pageResult.setPageNo(bo.getPageNum());
        pageResult.setPageSize(bo.getPageSize());
        return R.ok(pageResult);
    }

    @SaCheckLogin
    @GetMapping("/get-matched")
    @Operation(summary = "获取匹配的访问监控配置")
    public R<SystemAccessMonitoringConfigVo> getMatched(
            @RequestParam(required = false) String currentUser,
            @RequestParam(required = false) String currentDepartment,
            @RequestParam(required = false) String currentRole) {
        return R.ok(accessMonitoringConfigService.getMatched(currentUser, currentDepartment, currentRole));
    }
}
