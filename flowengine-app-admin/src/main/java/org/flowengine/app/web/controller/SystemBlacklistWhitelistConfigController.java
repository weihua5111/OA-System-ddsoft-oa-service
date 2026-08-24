package org.flowengine.app.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemBlacklistWhitelistConfigBo;
import org.flowengine.app.web.domain.vo.SystemBlacklistWhitelistConfigVo;
import org.flowengine.app.web.service.ISystemBlacklistWhitelistConfigService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 黑白名单配置管理
 */
@Slf4j
@Tag(name = "黑白名单配置管理", description = "黑白名单配置CRUD接口")
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/blacklist-whitelist-config")
public class SystemBlacklistWhitelistConfigController {

    private final ISystemBlacklistWhitelistConfigService blacklistWhitelistConfigService;

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建黑白名单配置")
    public R<Long> create(@RequestBody SystemBlacklistWhitelistConfigBo bo) {
        return R.ok("创建成功", blacklistWhitelistConfigService.create(bo));
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新黑白名单配置")
    public R<Void> update(@RequestBody SystemBlacklistWhitelistConfigBo bo) {
        return blacklistWhitelistConfigService.update(bo) ? R.ok() : R.fail("更新失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除黑白名单配置")
    public R<Void> delete(@RequestParam Long id) {
        return blacklistWhitelistConfigService.delete(id) ? R.ok() : R.fail("删除失败");
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取黑白名单配置详情")
    public R<SystemBlacklistWhitelistConfigVo> get(@RequestParam Long id) {
        SystemBlacklistWhitelistConfigVo vo = blacklistWhitelistConfigService.get(id);
        return vo != null ? R.ok(vo) : R.fail("配置不存在");
    }

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询黑白名单配置")
    public R<PageResult<SystemBlacklistWhitelistConfigVo>> page(SystemBlacklistWhitelistConfigBo bo) {
        if (bo.getPageNum() == null) bo.setPageNum(1);
        if (bo.getPageSize() == null) bo.setPageSize(20);
        List<SystemBlacklistWhitelistConfigVo> list = blacklistWhitelistConfigService.queryPage(bo);
        PageResult<SystemBlacklistWhitelistConfigVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        pageResult.setPageNo(bo.getPageNum());
        pageResult.setPageSize(bo.getPageSize());
        return R.ok(pageResult);
    }

    @SaCheckLogin
    @GetMapping("/get-matched")
    @Operation(summary = "获取匹配的黑白名单配置")
    public R<SystemBlacklistWhitelistConfigVo> getMatched(
            @RequestParam(required = false) String currentUser,
            @RequestParam(required = false) String currentDepartment,
            @RequestParam(required = false) String currentRole) {
        return R.ok(blacklistWhitelistConfigService.getMatched(currentUser, currentDepartment, currentRole));
    }
}
