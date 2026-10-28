package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.TargetCmd;
import org.flowengine.crm.application.service.TargetApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTarget;
import org.flowengine.crm.domain.query.TargetQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 业绩目标接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmTargetController")
@RequestMapping("/crm/target")
@RequiredArgsConstructor
public class TargetController {

    private final TargetApplicationService targetService;

    /** 业绩目标分页列表 */
    @SaCheckPermission("crm:target:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmTarget>> page(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              TargetQuery query) {
        PageResult<FeCrmTarget> result = targetService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 业绩目标列表（下拉选择用） */
    @SaCheckPermission("crm:target:list")
    @GetMapping("/list")
    public R<List<FeCrmTarget>> list(TargetQuery query) {
        return R.ok(targetService.list(query));
    }

    /** 业绩目标详情 */
    @SaCheckPermission("crm:target:query")
    @GetMapping("/{id}")
    public R<FeCrmTarget> detail(@PathVariable Long id) {
        return R.ok(targetService.detail(id));
    }

    /** 新建业绩目标 */
    @SaCheckPermission("crm:target:add")
    @PostMapping
    public R<String> create(@RequestBody TargetCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(targetService.create(cmd)));
    }

    /** 修改业绩目标 */
    @SaCheckPermission("crm:target:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody TargetCmd cmd) {
        targetService.update(cmd);
        return R.ok();
    }

    /** 删除业绩目标 */
    @SaCheckPermission("crm:target:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        targetService.remove(id);
        return R.ok();
    }
}
