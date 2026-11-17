package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrReminderCmd;
import org.flowengine.hr.application.core.query.HrReminderQuery;
import org.flowengine.hr.application.core.service.HrReminderApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrReminder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 提醒接口（B0 核心域资源 reminder）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:roster:list，写 hr:core:profile:edit；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 * handled 标记走通用 update；自动生成（生日/合同到期扫描）属 B0-T6。
 */
@Slf4j
@RestController("hrReminderController")
@RequestMapping("/hr/reminder")
@RequiredArgsConstructor
public class HrReminderController {

    private final HrReminderApplicationService reminderService;

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/list")
    public TableDataInfo<HrReminder> list(@RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "10") int pageSize,
                                          HrReminderQuery query) {
        PageResult<HrReminder> result = reminderService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/{id}")
    public R<HrReminder> detail(@PathVariable String id) {
        return R.ok(reminderService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:core:profile:edit")
    @PostMapping
    public R<String> create(@RequestBody HrReminderCmd cmd) {
        return R.ok("操作成功", String.valueOf(reminderService.create(cmd)));
    }

    @SaCheckPermission("hr:core:profile:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrReminderCmd cmd) {
        reminderService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:core:profile:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        reminderService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
