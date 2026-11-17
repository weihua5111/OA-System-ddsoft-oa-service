package org.flowengine.hr.api.talent;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.talent.cmd.HrInterviewCmd;
import org.flowengine.hr.application.talent.query.HrInterviewQuery;
import org.flowengine.hr.application.talent.service.HrInterviewApplicationService;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrInterview;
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
 * 面试记录接口（B3 招聘绩效培训域资源 interview）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:rec:* 3 码，T1 登记 menu_id 12440-12442）：
 * 读 hr:rec:view / 写 hr:rec:edit（interview.vue 页面级 REC_VIEW 守卫+写入口 REC_EDIT）。
 * 通用 PUT 承载状态机（排期编辑/评价登记 scheduled→done/终面裁决 done→passed/failed，服务层状态门）。
 * 出参实体透传（scores JsonBlock 桥接实体已标注；契约无 createBy/createTime，Minor-4 不涉及本资源）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrInterviewController")
@RequestMapping("/hr/interview")
@RequiredArgsConstructor
public class HrInterviewController {

    private final HrInterviewApplicationService interviewService;

    @SaCheckPermission("hr:rec:view")
    @GetMapping("/list")
    public TableDataInfo<HrInterview> list(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "10") int pageSize,
                                           HrInterviewQuery query) {
        PageResult<HrInterview> result = interviewService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:rec:view")
    @GetMapping("/{id}")
    public R<HrInterview> detail(@PathVariable String id) {
        return R.ok(interviewService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:rec:edit")
    @PostMapping
    public R<String> create(@RequestBody HrInterviewCmd cmd) {
        return R.ok("操作成功", String.valueOf(interviewService.create(cmd)));
    }

    @SaCheckPermission("hr:rec:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrInterviewCmd cmd) {
        interviewService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:rec:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        interviewService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
