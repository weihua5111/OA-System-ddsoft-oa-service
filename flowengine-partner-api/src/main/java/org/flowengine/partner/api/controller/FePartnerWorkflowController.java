package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerWorkflowHandleCmd;
import org.flowengine.partner.application.service.FePartnerWorkflowService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerApprovalTask;
import org.flowengine.partner.domain.query.FePartnerApprovalTaskQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 审批中心接口（契约 05 卷 §5.9 专项族 workflow：/partner/workflow，task/list + task/{id}/handle，X3）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows，SLA 权重内存排序+分页，逐条带 slaResult）。
 * 权限：task/list → partner:workflow:list；handle → partner:workflow:edit（菜单迁移随收尾批补）。
 * handle 统一四动作 approve/reject/delegate/withdraw，回各动作成功文案 R.okMsg。
 * id 路径按 String 接收经 PartnerIds 转 Long；cmd 体 required=false 透传，null/动作守卫由服务层给出。</p>
 */
@Slf4j
@RestController("partnerWorkflowController")
@RequestMapping("/partner/workflow")
@RequiredArgsConstructor
public class FePartnerWorkflowController {

    private final FePartnerWorkflowService workflowService;

    @SaCheckPermission("partner:workflow:list")
    @GetMapping("/task/list")
    public TableDataInfo<FePartnerApprovalTask> list(@RequestParam(defaultValue = "1") int pageNum,
                                                     @RequestParam(defaultValue = "10") int pageSize,
                                                     FePartnerApprovalTaskQuery query) {
        PageResult<FePartnerApprovalTask> result = workflowService.pageTask(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:workflow:edit")
    @PostMapping("/task/{id}/handle")
    public R<Void> handle(@PathVariable String id, @RequestBody(required = false) PartnerWorkflowHandleCmd cmd) {
        return R.okMsg(workflowService.handle(PartnerIds.parse(id), cmd));
    }
}
