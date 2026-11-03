package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.FinanceApproveCmd;
import org.flowengine.crm.application.cmd.ReimbursementCmd;
import org.flowengine.crm.application.service.ReimbursementApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmReimbursement;
import org.flowengine.crm.domain.query.ReimbursementQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRM 报销单接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@RestController("crmReimbursementController")
@RequestMapping("/crm/reimbursement")
@RequiredArgsConstructor
public class ReimbursementController {

    private final ReimbursementApplicationService reimbursementService;

    /** 报销单分页列表 */
    @SaCheckPermission("crm:reimbursement:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmReimbursement>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                     @RequestParam(defaultValue = "10") int pageSize,
                                                     ReimbursementQuery query) {
        PageResult<FeCrmReimbursement> result = reimbursementService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 报销单列表（下拉选择用） */
    @SaCheckPermission("crm:reimbursement:list")
    @GetMapping("/list")
    public R<List<FeCrmReimbursement>> list(ReimbursementQuery query) {
        return R.ok(reimbursementService.list(query));
    }

    /** 报销单详情 */
    @SaCheckPermission("crm:reimbursement:query")
    @GetMapping("/{id}")
    public R<FeCrmReimbursement> detail(@PathVariable Long id) {
        return R.ok(reimbursementService.detail(id));
    }

    /**
     * 单据详情（BP-04）：单据主体 + 当前状态 + 可执行动作 + 审批轨迹。
     */
    @SaCheckPermission("crm:reimbursement:query")
    @GetMapping("/{id}/detail")
    public R<CrmDocDetailVO> docDetail(@PathVariable Long id) {
        return R.ok(reimbursementService.docDetail(id));
    }

    /** 新建报销单 */
    @SaCheckPermission("crm:reimbursement:add")
    @PostMapping
    public R<String> create(@RequestBody ReimbursementCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))：R.ok(String msg) 重载会把 ID 塞进 msg、data 仍是 null
        return R.ok("操作成功", String.valueOf(reimbursementService.create(cmd)));
    }

    /** 修改报销单 */
    @SaCheckPermission("crm:reimbursement:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody ReimbursementCmd cmd) {
        reimbursementService.update(cmd);
        return R.ok();
    }

    /** 删除报销单 */
    @SaCheckPermission("crm:reimbursement:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        reimbursementService.remove(id);
        return R.ok();
    }

    /** 提交审批：新建审批单并把报销单置为审批中 */
    @SaCheckPermission("crm:reimbursement:submit")
    @PostMapping("/{id}/submit")
    public R<Void> submit(@PathVariable Long id) {
        reimbursementService.submit(id);
        return R.ok();
    }

    /** 审批：单据与审批单状态同步，通过时把关联费用置为已报销 */
    @SaCheckPermission("crm:reimbursement:approve")
    @PostMapping("/{id}/approve")
    public R<Void> approve(@PathVariable Long id, @RequestBody FinanceApproveCmd cmd) {
        reimbursementService.approve(id, cmd);
        return R.ok();
    }
}
