package org.flowengine.hr.api.talent;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.talent.cmd.HrCandidateCmd;
import org.flowengine.hr.application.talent.query.HrCandidateQuery;
import org.flowengine.hr.application.talent.service.HrCandidateApplicationService;
import org.flowengine.hr.application.talent.vo.HrCandidateVo;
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
 * 候选人接口（B3 招聘绩效培训域资源 candidate）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:rec:* 3 码，T1 登记 menu_id 12440-12442）：
 * 读 hr:rec:view / 写 hr:rec:edit（candidate.vue 页面级 REC_VIEW 守卫+写入口 REC_EDIT；涉隐私仅 REC 码可见）。
 * talentId 沉淀人才库（deposit）动作归 T5 专用端点，本层不建。
 * 出参 HrCandidateVo：T4 Minor-4 承接，createTime 公共列显式回填+talentId null→空串（照 B2 HrPayrollRunVo）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrCandidateController")
@RequestMapping("/hr/candidate")
@RequiredArgsConstructor
public class HrCandidateController {

    private final HrCandidateApplicationService candidateService;

    @SaCheckPermission("hr:rec:view")
    @GetMapping("/list")
    public TableDataInfo<HrCandidateVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             HrCandidateQuery query) {
        PageResult<HrCandidateVo> result = candidateService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:rec:view")
    @GetMapping("/{id}")
    public R<HrCandidateVo> detail(@PathVariable String id) {
        return R.ok(candidateService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:rec:edit")
    @PostMapping
    public R<String> create(@RequestBody HrCandidateCmd cmd) {
        return R.ok("操作成功", String.valueOf(candidateService.create(cmd)));
    }

    @SaCheckPermission("hr:rec:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrCandidateCmd cmd) {
        candidateService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:rec:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        candidateService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
