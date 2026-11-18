package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrRewardPunishmentCmd;
import org.flowengine.hr.application.core.query.HrRewardPunishmentQuery;
import org.flowengine.hr.application.core.service.HrRewardPunishmentApplicationService;
import org.flowengine.hr.application.core.vo.HrRewardPunishmentVo;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrRewardPunishment;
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
 * 奖惩接口（B0 核心域资源 rewardPunishment）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读 hr:core:roster:list，写 hr:core:rp:edit；不臆造 CRUD 码。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrRewardPunishmentController")
@RequestMapping("/hr/rewardPunishment")
@RequiredArgsConstructor
public class HrRewardPunishmentController {

    private final HrRewardPunishmentApplicationService rewardPunishmentService;

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/list")
    public TableDataInfo<HrRewardPunishmentVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  HrRewardPunishmentQuery query) {
        PageResult<HrRewardPunishment> result = rewardPunishmentService.page(pageNum, pageSize, query);
        // 20261117-chenweihua B4-T4：VO 承接 createBy/createTime 审计公共列（实体 @JsonIgnore），照 B2/B3 先例。
        return new TableDataInfo<>(result.getRows().stream().map(HrRewardPunishmentVo::from).toList(), result.getTotal());
    }

    @SaCheckPermission("hr:core:roster:list")
    @GetMapping("/{id}")
    public R<HrRewardPunishmentVo> detail(@PathVariable String id) {
        return R.ok(HrRewardPunishmentVo.from(rewardPunishmentService.detail(HrIds.parse(id))));
    }

    @SaCheckPermission("hr:core:rp:edit")
    @PostMapping
    public R<String> create(@RequestBody HrRewardPunishmentCmd cmd) {
        return R.ok("操作成功", String.valueOf(rewardPunishmentService.create(cmd)));
    }

    @SaCheckPermission("hr:core:rp:edit")
    @PutMapping
    public R<Void> update(@RequestBody HrRewardPunishmentCmd cmd) {
        rewardPunishmentService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:core:rp:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        rewardPunishmentService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
