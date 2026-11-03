package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.MassSendAuditCmd;
import org.flowengine.crm.application.cmd.SmsTaskCmd;
import org.flowengine.crm.application.service.SmsTaskApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSmsTask;
import org.flowengine.crm.domain.query.SmsTaskQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 短信群发接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmSmsTaskController")
@RequestMapping("/crm/sms-task")
@RequiredArgsConstructor
public class SmsTaskController {

    private final SmsTaskApplicationService smsTaskService;

    /** 短信群发分页列表 */
    @SaCheckPermission("crm:sms-task:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmSmsTask>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                SmsTaskQuery query) {
        PageResult<FeCrmSmsTask> result = smsTaskService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 短信群发列表（下拉选择用） */
    @SaCheckPermission("crm:sms-task:list")
    @GetMapping("/list")
    public R<List<FeCrmSmsTask>> list(SmsTaskQuery query) {
        return R.ok(smsTaskService.list(query));
    }

    /** 短信群发详情 */
    @SaCheckPermission("crm:sms-task:query")
    @GetMapping("/{id}")
    public R<FeCrmSmsTask> detail(@PathVariable Long id) {
        return R.ok(smsTaskService.detail(id));
    }

    /** 新建短信群发 */
    @SaCheckPermission("crm:sms-task:add")
    @PostMapping
    public R<String> create(@RequestBody SmsTaskCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(smsTaskService.create(cmd)));
    }

    /** 修改短信群发 */
    @SaCheckPermission("crm:sms-task:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody SmsTaskCmd cmd) {
        smsTaskService.update(cmd);
        return R.ok();
    }

    /** 删除短信群发 */
    @SaCheckPermission("crm:sms-task:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        smsTaskService.remove(id);
        return R.ok();
    }

        /** 提交短信群发审核 */
    @SaCheckPermission("crm:sms-task:edit")
    @PostMapping("/{id}/submit")
    public R<Void> submit(@PathVariable Long id) {
        smsTaskService.submit(id);
        return R.ok();
    }

    /** 撤销短信群发 */
    @SaCheckPermission("crm:sms-task:edit")
    @PostMapping("/{id}/revoke")
    public R<Void> revoke(@PathVariable Long id) {
        smsTaskService.revoke(id);
        return R.ok();
    }
    /** 审核短信群发（通过 / 驳回） */
    @SaCheckPermission("crm:sms-task:audit")
    @PostMapping("/{id}/audit")
    public R<Void> audit(@PathVariable Long id, @RequestBody MassSendAuditCmd cmd) {
        smsTaskService.audit(id, cmd);
        return R.ok();
    }

    /**
     * 发送短信群发（待发送 → 已发送）。
     *
     * <p>20261102-chenweihua：落库模拟，未接真实通道（BP-06 才对接通道）。
     */
    @SaCheckPermission("crm:sms-task:send")
    @PostMapping("/{id}/send")
    public R<Void> send(@PathVariable Long id) {
        smsTaskService.send(id);
        return R.ok();
    }
}
