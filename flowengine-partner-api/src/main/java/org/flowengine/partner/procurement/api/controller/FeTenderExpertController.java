package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.procurement.application.cmd.TenderExpertDrawCmd;
import org.flowengine.partner.procurement.application.service.FeTenderExpertService;
import org.flowengine.partner.procurement.application.view.DrawResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderExpert;
import org.flowengine.partner.procurement.domain.query.FeTenderExpertQuery;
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
 * 评标专家接口（契约 06 卷 §6.5.1 读 + §6.5.2 抽取 + §6.5.3 主档 CRUD）。
 *
 * <p>20261117-chenweihua：抽取出参 R&lt;Evaluation&gt;，成功文案含回避人数（服务层 DrawResult.message 经 R.okMsg 回传）。
 * 权限段 partner:procurement:expert:list/edit（菜单迁移 60 补）。</p>
 */
@Slf4j
@RestController("tenderExpertController")
@RequestMapping("/partner/procurement/expert")
@RequiredArgsConstructor
public class FeTenderExpertController {

    private final FeTenderExpertService expertService;

    @SaCheckPermission("partner:procurement:expert:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderExpert> list(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              FeTenderExpertQuery query) {
        PageResult<FeTenderExpert> result = expertService.pageExpert(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:procurement:expert:edit")
    @PostMapping
    public R<String> create(@RequestBody(required = false) FeTenderExpert entity) {
        return R.ok("操作成功", String.valueOf(expertService.createExpert(entity)));
    }

    @SaCheckPermission("partner:procurement:expert:edit")
    @PutMapping
    public R<Void> update(@RequestBody(required = false) FeTenderExpert entity) {
        expertService.updateExpert(entity);
        return R.ok();
    }

    @SaCheckPermission("partner:procurement:expert:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        expertService.deleteExpert(PartnerIds.parseList(ids));
        return R.ok();
    }

    @SaCheckPermission("partner:procurement:expert:edit")
    @PostMapping("/draw")
    public R<FeTenderEvaluation> draw(@RequestBody(required = false) TenderExpertDrawCmd cmd) {
        DrawResult result = expertService.draw(cmd);
        return R.okMsg(result.getMessage(), result.getEvaluation());
    }
}