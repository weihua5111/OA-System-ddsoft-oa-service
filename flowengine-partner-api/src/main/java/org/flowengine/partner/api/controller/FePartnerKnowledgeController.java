package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.service.FePartnerKnowledgeService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerKnowledge;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 知识库条目接口（契约 05 卷 §5.4：/partner/service/knowledge，只读投影仅 list 端点）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 权限复用桥接 ticket 资源段 partner:ticket:list（工单与知识库同属服务域，§5.13）。
 * usageCount/hot 派生字段由服务层聚合填充；契约无 create/update/delete 端点，不扩契约。</p>
 */
@Slf4j
@RestController("partnerKnowledgeController")
@RequestMapping("/partner/service/knowledge")
@RequiredArgsConstructor
public class FePartnerKnowledgeController {

    private final FePartnerKnowledgeService knowledgeService;

    @SaCheckPermission("partner:ticket:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerKnowledge> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize) {
        PageResult<FePartnerKnowledge> result = knowledgeService.page(pageNum, pageSize);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }
}