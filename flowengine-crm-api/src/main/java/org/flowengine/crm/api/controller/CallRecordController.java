package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.CallRecordCmd;
import org.flowengine.crm.application.service.CallRecordApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCallRecord;
import org.flowengine.crm.domain.query.CallRecordQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 通话记录接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmCallRecordController")
@RequestMapping("/crm/call-record")
@RequiredArgsConstructor
public class CallRecordController {

    private final CallRecordApplicationService callRecordService;

    /** 通话记录分页列表 */
    @SaCheckPermission("crm:call-record:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmCallRecord>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  CallRecordQuery query) {
        PageResult<FeCrmCallRecord> result = callRecordService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 通话记录列表（下拉选择用） */
    @SaCheckPermission("crm:call-record:list")
    @GetMapping("/list")
    public R<List<FeCrmCallRecord>> list(CallRecordQuery query) {
        return R.ok(callRecordService.list(query));
    }

    /** 通话记录详情 */
    @SaCheckPermission("crm:call-record:query")
    @GetMapping("/{id}")
    public R<FeCrmCallRecord> detail(@PathVariable Long id) {
        return R.ok(callRecordService.detail(id));
    }

    /** 新建通话记录 */
    @SaCheckPermission("crm:call-record:add")
    @PostMapping
    public R<String> create(@RequestBody CallRecordCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(callRecordService.create(cmd)));
    }

    /** 修改通话记录 */
    @SaCheckPermission("crm:call-record:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody CallRecordCmd cmd) {
        callRecordService.update(cmd);
        return R.ok();
    }

    /** 删除通话记录 */
    @SaCheckPermission("crm:call-record:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        callRecordService.remove(id);
        return R.ok();
    }
}
