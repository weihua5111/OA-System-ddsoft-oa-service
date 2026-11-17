package org.flowengine.hr.api.talent;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.talent.cmd.HrJobPostingCmd;
import org.flowengine.hr.application.talent.query.HrJobPostingQuery;
import org.flowengine.hr.application.talent.service.HrJobPostingApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;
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
 * 职位发布接口（B3 招聘绩效培训域资源 jobPosting）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:rec:* 3 码，T1 登记 menu_id 12440-12442）：
 * 读 hr:rec:view / 写 hr:rec:edit（posting.vue 页面级 REC_VIEW 守卫+写入口 REC_EDIT）。
 * pause/close 动作归 T5 专用端点，本层不建；写入侧留痕薪资掩码归 T5（B3-T3 裁决）。
 * 出参实体透传（JsonBlock 桥接实体已标注；契约无 createBy/createTime，Minor-4 不涉及本资源）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrJobPostingController")
@RequestMapping("/hr/jobPosting")
@RequiredArgsConstructor
public class HrJobPostingController {

    private final HrJobPostingApplicationService jobPostingService;

    @SaCheckPermission("hr:rec:view")
    @GetMapping("/list")
    public TableDataInfo<HrJobPosting> list(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            HrJobPostingQuery query) {
        PageResult<HrJobPosting> result = jobPostingService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:rec:view")
    @GetMapping("/{id}")
    public R<HrJobPosting> detail(@PathVariable String id) {
        return R.ok(jobPostingService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:rec:edit")
    @PostMapping
    public R<String> create(@RequestBody HrJobPostingCmd cmd) {
        return R.ok("操作成功", String.valueOf(jobPostingService.create(cmd)));
    }

    @SaCheckPermission("hr:rec:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrJobPostingCmd cmd) {
        jobPostingService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:rec:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        jobPostingService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
