package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.EmailTaskCmd;
import org.flowengine.crm.application.cmd.MassSendAuditCmd;
import org.flowengine.crm.application.service.EmailTaskApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmEmailTask;
import org.flowengine.crm.domain.query.EmailTaskQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 邮件群发接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmEmailTaskController")
@RequestMapping("/crm/email-task")
@RequiredArgsConstructor
public class EmailTaskController {

    private final EmailTaskApplicationService emailTaskService;

    /** 邮件群发分页列表 */
    @SaCheckPermission("crm:email-task:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmEmailTask>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  EmailTaskQuery query) {
        PageResult<FeCrmEmailTask> result = emailTaskService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 邮件群发列表（下拉选择用） */
    @SaCheckPermission("crm:email-task:list")
    @GetMapping("/list")
    public R<List<FeCrmEmailTask>> list(EmailTaskQuery query) {
        return R.ok(emailTaskService.list(query));
    }

    /** 邮件群发详情 */
    @SaCheckPermission("crm:email-task:query")
    @GetMapping("/{id}")
    public R<FeCrmEmailTask> detail(@PathVariable Long id) {
        return R.ok(emailTaskService.detail(id));
    }

    /** 新建邮件群发 */
    @SaCheckPermission("crm:email-task:add")
    @PostMapping
    public R<String> create(@RequestBody EmailTaskCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(emailTaskService.create(cmd)));
    }

    /** 修改邮件群发 */
    @SaCheckPermission("crm:email-task:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody EmailTaskCmd cmd) {
        emailTaskService.update(cmd);
        return R.ok();
    }

    /** 删除邮件群发 */
    @SaCheckPermission("crm:email-task:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        emailTaskService.remove(id);
        return R.ok();
    }

        /** 提交邮件群发审核 */
    @SaCheckPermission("crm:email-task:edit")
    @PostMapping("/{id}/submit")
    public R<Void> submit(@PathVariable Long id) {
        emailTaskService.submit(id);
        return R.ok();
    }

    /** 撤销邮件群发 */
    @SaCheckPermission("crm:email-task:edit")
    @PostMapping("/{id}/revoke")
    public R<Void> revoke(@PathVariable Long id) {
        emailTaskService.revoke(id);
        return R.ok();
    }
/** 审核邮件群发（通过 / 驳回） */
    @SaCheckPermission("crm:email-task:audit")
    @PostMapping("/{id}/audit")
    public R<Void> audit(@PathVariable Long id, @RequestBody MassSendAuditCmd cmd) {
        emailTaskService.audit(id, cmd);
        return R.ok();
    }

    /**
     * 发送邮件群发（待发送 → 已发送）。
     *
     * <p>20261102-chenweihua：落库模拟，未接真实通道（BP-06 才对接通道）。
     */
    @SaCheckPermission("crm:email-task:send")
    @PostMapping("/{id}/send")
    public R<Void> send(@PathVariable Long id) {
        emailTaskService.send(id);
        return R.ok();
    }
}
