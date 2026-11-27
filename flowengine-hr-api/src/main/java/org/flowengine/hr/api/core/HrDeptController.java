package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.service.HrDeptProjectionService;
import org.flowengine.hr.domain.core.projection.HrDeptView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 部门接口（B0 核心域资源 dept，sys_dept 只读投影）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:roster:list；无写端点（部门主数据写属系统管理域）。
 * list 直接返回 TableDataInfo（顶层 rows，全量列表前端组树）；显式 bean 名。
 *
 * <p>T4 投影服务仅 list(keyword,status) 无 detail 方法，按需求说明「若 T4 无对应方法则不建端点」只建 list。
 */
@Slf4j
@RestController("hrDeptController")
@RequestMapping("/hr/dept")
@RequiredArgsConstructor
public class HrDeptController {

    private final HrDeptProjectionService deptProjectionService;

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/list")
    public TableDataInfo<HrDeptView> list(@RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) String status) {
        List<HrDeptView> rows = deptProjectionService.list(keyword, status);
        return TableDataInfo.build(rows);
    }
}
