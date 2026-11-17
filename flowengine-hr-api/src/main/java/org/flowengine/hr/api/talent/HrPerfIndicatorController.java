package org.flowengine.hr.api.talent;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.talent.cmd.HrPerfIndicatorCmd;
import org.flowengine.hr.application.talent.query.HrPerfIndicatorQuery;
import org.flowengine.hr.application.talent.service.HrPerfIndicatorApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfIndicator;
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
 * 绩效指标接口（B3 招聘绩效培训域资源 perfIndicator）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:perf:* 3 码，T1 登记 menu_id 12443-12445）：
 * 读 hr:perf:view / 写 hr:perf:edit（indicator.vue 页面级 PERF_VIEW 守卫+写入口 PERF_EDIT，
 * 演示态收窄 hrAdmin 属前端展示门，后台态按码走后端限权）。
 * calibrate 动作（hr:perf:calibrate）归 T5 专用端点，本层不建。
 * 出参实体透传（JsonBlock 桥接实体已标注；契约无 createBy/createTime，Minor-4 不涉及本资源）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrPerfIndicatorController")
@RequestMapping("/hr/perfIndicator")
@RequiredArgsConstructor
public class HrPerfIndicatorController {

    private final HrPerfIndicatorApplicationService perfIndicatorService;

    @SaCheckPermission("hr:perf:view")
    @GetMapping("/list")
    public TableDataInfo<HrPerfIndicator> list(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               HrPerfIndicatorQuery query) {
        PageResult<HrPerfIndicator> result = perfIndicatorService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:perf:view")
    @GetMapping("/{id}")
    public R<HrPerfIndicator> detail(@PathVariable String id) {
        return R.ok(perfIndicatorService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:perf:edit")
    @PostMapping
    public R<String> create(@RequestBody HrPerfIndicatorCmd cmd) {
        return R.ok("操作成功", String.valueOf(perfIndicatorService.create(cmd)));
    }

    @SaCheckPermission("hr:perf:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrPerfIndicatorCmd cmd) {
        perfIndicatorService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:perf:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        perfIndicatorService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
