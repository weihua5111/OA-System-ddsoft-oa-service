package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerTrainingCmd;
import org.flowengine.partner.application.service.FePartnerTrainingService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerTraining;
import org.flowengine.partner.domain.query.FePartnerTrainingQuery;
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
 * 培训记录快照通用资源接口（契约 05 卷 §5.1 桥接 training / 附录 A.30：/partner/training）。
 *
 * <p>20261116-chenweihua：owner 档——列表经 PartnerDataScopeResolver 收敛（mine/dept/all），
 * 单条操作经 PartnerDocScopeGuard 守卫。list 直接返回 TableDataInfo（顶层 rows）。
 * 与专项培训计划 /partner/training/plan 是两套形状，不复用。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerTrainingController")
@RequestMapping("/partner/training")
@RequiredArgsConstructor
public class FePartnerTrainingController {

    private final FePartnerTrainingService trainingService;

    @SaCheckPermission("partner:training:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerTraining> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 FePartnerTrainingQuery query) {
        PageResult<FePartnerTraining> result = trainingService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:training:query")
    @GetMapping("/{id}")
    public R<FePartnerTraining> detail(@PathVariable String id) {
        return R.ok(trainingService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:training:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerTrainingCmd cmd) {
        return R.ok("操作成功", String.valueOf(trainingService.create(cmd)));
    }

    @SaCheckPermission("partner:training:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerTrainingCmd cmd) {
        trainingService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:training:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        trainingService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}