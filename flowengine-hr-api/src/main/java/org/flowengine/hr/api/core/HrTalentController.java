package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrTalentCmd;
import org.flowengine.hr.application.core.cmd.HrTalentFollowCmd;
import org.flowengine.hr.application.core.query.HrTalentQuery;
import org.flowengine.hr.application.core.service.HrTalentApplicationService;
import org.flowengine.hr.application.core.vo.HrTalentVo;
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
 * 人才接口（B0 核心域资源 talent）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读写均 hr:core:talent:view（人才库仅登记 view 码，无独立 edit 码，不臆造）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 * 20261117-chenweihua B4-T4：list/detail 出参 HrTalentVo（follows 跟进时间线聚合，服务层装配）。
 * 20261117-chenweihua B4-T4 Important-1：POST /{id}/follow 跟进追加专用端点（照 trainingEnrollment cancel
 * 先例）——talent.vue addFollow 后台态原经通用 PUT 提交 follows，HrTalentCmd 无该字段静默丢数据；
 * 读写同码 hr:core:talent:view（照 B0 talent 写映射），time/by 服务端赋值在服务层。
 */
@Slf4j
@RestController("hrTalentController")
@RequestMapping("/hr/talent")
@RequiredArgsConstructor
public class HrTalentController {

    private final HrTalentApplicationService talentService;

    @SaCheckPermission("hr:core:talent:view")
    @GetMapping("/list")
    public TableDataInfo<HrTalentVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "10") int pageSize,
                                          HrTalentQuery query) {
        PageResult<HrTalentVo> result = talentService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("hr:core:talent:view")
    @GetMapping("/{id}")
    public R<HrTalentVo> detail(@PathVariable String id) {
        return R.ok(talentService.detail(HrIds.parse(id)));
    }

    @SaCheckPermission("hr:core:talent:view")
    @PostMapping
    public R<String> create(@RequestBody HrTalentCmd cmd) {
        return R.ok("操作成功", String.valueOf(talentService.create(cmd)));
    }

    @SaCheckPermission("hr:core:talent:view")
    @PutMapping
    public R<Void> update(@RequestBody HrTalentCmd cmd) {
        talentService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:core:talent:view")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        talentService.remove(HrIds.parseList(ids));
        return R.ok();
    }

    /** 跟进追加（text 必填；talent 不存在拒；followTime=now/followBy=登录昵称服务端赋值，审计防伪造） */
    @SaCheckPermission("hr:core:talent:view")
    @PostMapping("/{id}/follow")
    public R<Void> follow(@PathVariable String id, @RequestBody HrTalentFollowCmd cmd) {
        talentService.addFollow(HrIds.parse(id), cmd);
        return R.ok();
    }
}
