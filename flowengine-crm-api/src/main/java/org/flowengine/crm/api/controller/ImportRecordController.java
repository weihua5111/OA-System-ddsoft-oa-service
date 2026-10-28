package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.ImportRecordCmd;
import org.flowengine.crm.application.service.ImportRecordApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmImportRecord;
import org.flowengine.crm.domain.query.ImportRecordQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 导入记录接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmImportRecordController")
@RequestMapping("/crm/import-record")
@RequiredArgsConstructor
public class ImportRecordController {

    private final ImportRecordApplicationService importRecordService;

    /** 导入记录分页列表 */
    @SaCheckPermission("crm:import-record:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmImportRecord>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "10") int pageSize,
                                                   ImportRecordQuery query) {
        PageResult<FeCrmImportRecord> result = importRecordService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 导入记录列表（下拉选择用） */
    @SaCheckPermission("crm:import-record:list")
    @GetMapping("/list")
    public R<List<FeCrmImportRecord>> list(ImportRecordQuery query) {
        return R.ok(importRecordService.list(query));
    }

    /** 导入记录详情 */
    @SaCheckPermission("crm:import-record:query")
    @GetMapping("/{id}")
    public R<FeCrmImportRecord> detail(@PathVariable Long id) {
        return R.ok(importRecordService.detail(id));
    }

    /** 新建导入记录 */
    @SaCheckPermission("crm:import-record:add")
    @PostMapping
    public R<String> create(@RequestBody ImportRecordCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(importRecordService.create(cmd)));
    }

    /** 修改导入记录 */
    @SaCheckPermission("crm:import-record:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody ImportRecordCmd cmd) {
        importRecordService.update(cmd);
        return R.ok();
    }

    /** 删除导入记录 */
    @SaCheckPermission("crm:import-record:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        importRecordService.remove(id);
        return R.ok();
    }
}
