package org.flowengine.hr.api.core;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.hr.application.core.cmd.HrBlacklistCmd;
import org.flowengine.hr.application.core.query.HrBlacklistQuery;
import org.flowengine.hr.application.core.service.HrBlacklistApplicationService;
import org.flowengine.hr.application.core.vo.HrBlacklistVo;
import org.flowengine.hr.domain.common.HrIds;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrBlacklist;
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
 * 人事黑名单接口（B0 核心域资源 blacklist，独立表 hr_blacklist，与伙伴域黑名单无关）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（T2 裁决只登记实存码）：
 * 读写均 hr:core:blacklist:view（黑名单仅登记 view 码，无独立 edit 码，不臆造）。
 * list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收（HrIds.parse）。显式 bean 名。
 */
@Slf4j
@RestController("hrBlacklistController")
@RequestMapping("/hr/blacklist")
@RequiredArgsConstructor
public class HrBlacklistController {

    private final HrBlacklistApplicationService blacklistService;

    @SaCheckPermission("hr:core:blacklist:view")
    @GetMapping("/list")
    public TableDataInfo<HrBlacklistVo> list(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "10") int pageSize,
                                           HrBlacklistQuery query) {
        PageResult<HrBlacklist> result = blacklistService.page(pageNum, pageSize, query);
        // 20261117-chenweihua B4-T4：VO 承接 createBy/createTime 审计公共列（blacklist.vue 录入人/时间列消费），照 B2/B3 先例。
        return new TableDataInfo<>(result.getRows().stream().map(HrBlacklistVo::from).toList(), result.getTotal());
    }

    @SaCheckPermission("hr:core:blacklist:view")
    @GetMapping("/{id}")
    public R<HrBlacklistVo> detail(@PathVariable String id) {
        return R.ok(HrBlacklistVo.from(blacklistService.detail(HrIds.parse(id))));
    }

    @SaCheckPermission("hr:core:blacklist:view")
    @PostMapping
    public R<String> create(@RequestBody HrBlacklistCmd cmd) {
        return R.ok("操作成功", String.valueOf(blacklistService.create(cmd)));
    }

    @SaCheckPermission("hr:core:blacklist:view")
    @PutMapping
    public R<Void> update(@RequestBody HrBlacklistCmd cmd) {
        blacklistService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("hr:core:blacklist:view")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        blacklistService.remove(HrIds.parseList(ids));
        return R.ok();
    }
}
