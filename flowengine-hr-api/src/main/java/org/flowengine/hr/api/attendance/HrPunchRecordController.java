package org.flowengine.hr.api.attendance;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.attendance.cmd.HrPunchRecordCmd;
import org.flowengine.hr.application.attendance.query.HrPunchRecordQuery;
import org.flowengine.hr.application.attendance.service.HrPunchRecordApplicationService;
import org.flowengine.hr.domain.attendance.entity.HrPunchRecord;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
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
 * 打卡记录接口（B1 考勤假期域资源 punchRecord）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:att:* 6 码，T1 登记 menu_id 12420-12425）：
 * 读 hr:att:view，写 hr:att:edit（create/update/delete）；不臆造 CRUD 码。
 * 时刻归一/source 白名单/userId 归属不可迁移由应用服务收敛（T3），接口层不重复校验。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrPunchRecordController")
@RequestMapping("/hr/punchRecord")
@RequiredArgsConstructor
public class HrPunchRecordController {

    private final HrPunchRecordApplicationService punchRecordService;

    @SaCheckPermission("hr:att:view")
    @GetMapping("/list")
    public TableDataInfo<HrPunchRecord> list(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             HrPunchRecordQuery query) {
        PageResult<HrPunchRecord> result = punchRecordService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:att:view")
    @GetMapping("/{id}")
    public R<HrPunchRecord> detail(@PathVariable String id) {
        return R.ok(punchRecordService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:att:edit")
    @PostMapping
    public R<String> create(@RequestBody HrPunchRecordCmd cmd) {
        return R.ok("操作成功", String.valueOf(punchRecordService.create(cmd)));
    }

    @SaCheckPermission("hr:att:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrPunchRecordCmd cmd) {
        punchRecordService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:att:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        punchRecordService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
