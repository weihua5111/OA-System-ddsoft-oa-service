package org.flowengine.admin.web.admin;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.service.SysRoleApplicationService;
import org.flowengine.admin.domain.entity.SysRoleEntity;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色管理 - 老前端路径兼容层
 *
 * 老前端（trunk / RoleSelector 等组件）调用的角色接口是
 *   GET /admin/api/role/findList
 * 新后端的角色接口是
 *   GET /fe/admin/sys/role/list（不分页）/page（分页）
 *
 * 前端的 setSystem.ts 写死了 /admin/api/role/findList，本 controller
 * 单独提供这个老路径，做最小修改的兼容。
 *
 * @author Cursor
 */
@Slf4j
@RestController("feSysRoleCompatController")
@RequiredArgsConstructor
@RequestMapping("/admin/api/role")
@Tag(name = "角色管理兼容接口", description = "兼容老前端 /admin/api/role/* 系列 URL")
public class SysRoleCompatController {

    private final SysRoleApplicationService roleService;

    /**
     * 兼容老接口：GET /admin/api/role/findList
     * 参数：name（关键字，可选）、pageNo（页码，默认 1）、pageSize（每页条数，默认 10）
     * 返回：扁平的角色列表（前端 RoleSelector 期望的格式）
     */
    @GetMapping("/findList")
    @Operation(summary = "查询角色列表（兼容老前端）")
    public R<List<SysRoleEntity>> findList(
            @Parameter(description = "角色名称") @RequestParam(required = false) String name,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNo,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize) {
        log.info("【角色兼容接口 /admin/api/role/findList】name={}, pageNo={}, pageSize={}", name, pageNo, pageSize);
        IPage<SysRoleEntity> page = roleService.findPage(name, null, "0", pageNo, pageSize);
        return R.ok(page.getRecords());
    }
}
