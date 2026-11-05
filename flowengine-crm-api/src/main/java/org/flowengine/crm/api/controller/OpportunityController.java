package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.CrmTopCmd;
import org.flowengine.crm.application.cmd.OpportunityCmd;
import org.flowengine.crm.application.cmd.OpportunityConvertCmd;
import org.flowengine.crm.application.cmd.OpportunityTransferCmd;
import org.flowengine.crm.application.service.OpportunityApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmOpportunity;
import org.flowengine.crm.domain.query.OpportunityQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商机接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmOpportunityController")
@RequestMapping("/crm/opportunity")
@RequiredArgsConstructor
public class OpportunityController {

    private final OpportunityApplicationService opportunityService;

    /** 商机分页列表 */
    @SaCheckPermission("crm:opportunity:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmOpportunity>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  OpportunityQuery query) {
        PageResult<FeCrmOpportunity> result = opportunityService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 商机列表（下拉选择用） */
    @SaCheckPermission("crm:opportunity:list")
    @GetMapping("/list")
    public R<List<FeCrmOpportunity>> list(OpportunityQuery query) {
        return R.ok(opportunityService.list(query));
    }

    /** 商机详情 */
    @SaCheckPermission("crm:opportunity:query")
    @GetMapping("/{id}")
    public R<FeCrmOpportunity> detail(@PathVariable Long id) {
        return R.ok(opportunityService.detail(id));
    }

    /** 新建商机 */
    @SaCheckPermission("crm:opportunity:add")
    @PostMapping
    public R<String> create(@RequestBody OpportunityCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(opportunityService.create(cmd)));
    }

    /** 修改商机 */
    @SaCheckPermission("crm:opportunity:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody OpportunityCmd cmd) {
        opportunityService.update(cmd);
        return R.ok();
    }

    /** 删除商机 */
    @SaCheckPermission("crm:opportunity:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        opportunityService.remove(id);
        return R.ok();
    }

    /** 转移商机 */
    @SaCheckPermission("crm:opportunity:transfer")
    @PostMapping("/{id}/transfer")
    public R<Void> transfer(@PathVariable Long id, @RequestBody OpportunityTransferCmd cmd) {
        opportunityService.transfer(id, cmd);
        return R.ok();
    }

    /** 商机转订单，返回新订单 id */
    @SaCheckPermission("crm:opportunity:convert")
    @PostMapping("/{id}/to-order")
    public R<String> toOrder(@PathVariable Long id,
                             @RequestBody(required = false) OpportunityConvertCmd cmd) {
        return R.ok("操作成功", String.valueOf(opportunityService.toOrder(id, cmd)));
    }

    /**
     * 置顶 / 取消置顶（BP-14）。
     *
     * <p>20261105-chenweihua：权限位与「编辑资料」同一位（置顶只是列表位置的快捷标记），
     * 数据范围由应用层按各域规则校验。
     */
    @SaCheckPermission("crm:opportunity:edit")
    @PostMapping("/top")
    public R<Integer> setTop(@RequestBody CrmTopCmd cmd) {
        return R.ok(opportunityService.setTop(cmd.getIds(), cmd.getTop()));
    }

}
