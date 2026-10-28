package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.ApprovalActionCmd;
import org.flowengine.crm.application.cmd.ApprovalCmd;
import org.flowengine.crm.application.service.ApprovalApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.query.ApprovalQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 审批单接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmApprovalController")
@RequestMapping("/crm/approval")
@RequiredArgsConstructor
public class ApprovalController {

    private final ApprovalApplicationService approvalService;

    /** 审批单分页列表 */
    @SaCheckPermission("crm:approval:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmApproval>> page(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               ApprovalQuery query) {
        PageResult<FeCrmApproval> result = approvalService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 审批单列表（下拉选择用） */
    @SaCheckPermission("crm:approval:list")
    @GetMapping("/list")
    public R<List<FeCrmApproval>> list(ApprovalQuery query) {
        return R.ok(approvalService.list(query));
    }

    /** 审批单详情 */
    @SaCheckPermission("crm:approval:query")
    @GetMapping("/{id}")
    public R<FeCrmApproval> detail(@PathVariable Long id) {
        return R.ok(approvalService.detail(id));
    }

    /** 新建审批单 */
    @SaCheckPermission("crm:approval:add")
    @PostMapping
    public R<String> create(@RequestBody ApprovalCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(approvalService.create(cmd)));
    }

    /** 修改审批单 */
    @SaCheckPermission("crm:approval:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody ApprovalCmd cmd) {
        approvalService.update(cmd);
        return R.ok();
    }

    /** 删除审批单 */
    @SaCheckPermission("crm:approval:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        approvalService.remove(id);
        return R.ok();
    }

    /** 审批（通过 / 否决 / 驳回） */
    @SaCheckPermission("crm:approval:approve")
    @PostMapping("/{id}/approve")
    public R<Void> approve(@PathVariable Long id, @RequestBody ApprovalActionCmd cmd) {
        approvalService.approve(id, cmd);
        return R.ok();
    }

    /** 撤销审批 */
    @SaCheckPermission("crm:approval:revoke")
    @PostMapping("/{id}/revoke")
    public R<Void> revoke(@PathVariable Long id) {
        approvalService.revoke(id);
        return R.ok();
    }
}
