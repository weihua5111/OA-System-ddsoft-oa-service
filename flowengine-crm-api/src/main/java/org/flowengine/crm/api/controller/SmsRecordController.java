package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.SmsRecordCmd;
import org.flowengine.crm.application.service.SmsRecordApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmSmsRecord;
import org.flowengine.crm.domain.query.SmsRecordQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 短信记录接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmSmsRecordController")
@RequestMapping("/crm/sms-record")
@RequiredArgsConstructor
public class SmsRecordController {

    private final SmsRecordApplicationService smsRecordService;

    /** 短信记录分页列表 */
    @SaCheckPermission("crm:sms-record:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmSmsRecord>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 SmsRecordQuery query) {
        PageResult<FeCrmSmsRecord> result = smsRecordService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 短信记录列表（下拉选择用） */
    @SaCheckPermission("crm:sms-record:list")
    @GetMapping("/list")
    public R<List<FeCrmSmsRecord>> list(SmsRecordQuery query) {
        return R.ok(smsRecordService.list(query));
    }

    /** 短信记录详情 */
    @SaCheckPermission("crm:sms-record:query")
    @GetMapping("/{id}")
    public R<FeCrmSmsRecord> detail(@PathVariable Long id) {
        return R.ok(smsRecordService.detail(id));
    }

    /** 新建短信记录 */
    @SaCheckPermission("crm:sms-record:add")
    @PostMapping
    public R<String> create(@RequestBody SmsRecordCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(smsRecordService.create(cmd)));
    }

    /** 修改短信记录 */
    @SaCheckPermission("crm:sms-record:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody SmsRecordCmd cmd) {
        smsRecordService.update(cmd);
        return R.ok();
    }

    /** 删除短信记录 */
    @SaCheckPermission("crm:sms-record:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        smsRecordService.remove(id);
        return R.ok();
    }
}
