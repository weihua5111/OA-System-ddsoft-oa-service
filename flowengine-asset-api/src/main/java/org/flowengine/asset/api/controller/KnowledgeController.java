package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.F0OperationDTOs.FromWoDTO;
import org.flowengine.asset.application.dto.KnowledgeSaveDTO;
import org.flowengine.asset.application.service.KnowledgeAppService;
import org.flowengine.asset.application.vo.KnowledgeVO;
import org.flowengine.asset.domain.model.query.KnowledgeQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** F0-7 故障知识库接口。 */
@SaCheckLogin
@RestController("assetKnowledgeController")
@RequestMapping("/asset/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeAppService service;

    @SaCheckPermission("asset:knowledge:list")
    @GetMapping("/page")
    public R<PageResult<KnowledgeVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "20") int pageSize,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String faultCode,
                                           @RequestParam(required = false) String status) {
        return R.ok(service.page(AssetContextFactory.current(), pageNum, pageSize, new KnowledgeQuery(keyword, faultCode, status)));
    }

    @SaCheckPermission("asset:knowledge:list")
    @GetMapping("/{id}")
    public R<KnowledgeVO> detail(@PathVariable String id) {
        return R.ok(service.detail(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:knowledge:add")
    @PostMapping("/from-work-order")
    public R<KnowledgeVO> fromWorkOrder(@RequestBody FromWoDTO dto) {
        return R.ok(service.fromWorkOrder(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:knowledge:edit")
    @PutMapping("/{id}")
    public R<KnowledgeVO> update(@PathVariable String id, @RequestBody KnowledgeSaveDTO dto) {
        return R.ok(service.update(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:knowledge:list")
    @GetMapping("/recommend")
    public R<List<KnowledgeVO>> recommend(@RequestParam String faultCode,
                                          @RequestParam(defaultValue = "10") int limit) {
        return R.ok(service.recommend(AssetContextFactory.current(), faultCode, limit));
    }

    @SaCheckPermission("asset:knowledge:reference")
    @PostMapping("/{id}/reference")
    public R<KnowledgeVO> reference(@PathVariable String id,
                                     @RequestParam(required = false) String woNo) {
        return R.ok(service.reference(AssetContextFactory.current(), id, woNo));
    }
}
