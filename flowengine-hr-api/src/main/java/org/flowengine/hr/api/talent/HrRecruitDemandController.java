package org.flowengine.hr.api.talent;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.talent.cmd.HrRecruitDemandCmd;
import org.flowengine.hr.application.talent.query.HrRecruitDemandQuery;
import org.flowengine.hr.application.talent.service.HrRecruitDemandApplicationService;
import org.flowengine.hr.application.talent.vo.HrRecruitDemandVo;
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
 * 招聘需求接口（B3 招聘绩效培训域资源 recruitDemand）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（hr:rec:* 3 码，T1 登记 menu_id 12440-12442）：
 * 读 hr:rec:view / 写 hr:rec:edit（demand.vue 页面级 REC_VIEW 守卫+写入口 REC_EDIT）。
 * 送审/审批动作（hr:rec:approve）与超编判定归 T5 专用端点，本层不建。
 * 出参 HrRecruitDemandVo：T4 Minor-4 承接，createBy/createTime 公共列显式回填（照 B2 HrPayrollRunVo）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrRecruitDemandController")
@RequestMapping("/hr/recruitDemand")
@RequiredArgsConstructor
public class HrRecruitDemandController {

    private final HrRecruitDemandApplicationService recruitDemandService;

    @SaCheckPermission("hr:rec:view")
    @GetMapping("/list")
    public TableDataInfo<HrRecruitDemandVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 HrRecruitDemandQuery query) {
        PageResult<HrRecruitDemandVo> result = recruitDemandService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:rec:view")
    @GetMapping("/{id}")
    public R<HrRecruitDemandVo> detail(@PathVariable String id) {
        return R.ok(recruitDemandService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:rec:edit")
    @PostMapping
    public R<String> create(@RequestBody HrRecruitDemandCmd cmd) {
        return R.ok("操作成功", String.valueOf(recruitDemandService.create(cmd)));
    }

    @SaCheckPermission("hr:rec:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrRecruitDemandCmd cmd) {
        recruitDemandService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:rec:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        recruitDemandService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
