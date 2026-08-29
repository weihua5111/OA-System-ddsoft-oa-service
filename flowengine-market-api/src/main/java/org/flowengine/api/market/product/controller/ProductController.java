package org.flowengine.api.market.product.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.api.market.product.dto.DictDTO;
import org.flowengine.api.market.product.service.IProductAppService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 产品管理接口
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/market/product")
@Tag(name = "产品管理", description = "产品管理接口")
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class ProductController {

    private final IProductAppService productAppService;

    /**
     * 获取产品状态下拉列表
     */
    @GetMapping("/dict/status")
    @Operation(summary = "获取产品状态下拉列表")
    public R<List<DictDTO>> statusDict() {
        return R.ok(productAppService.getStatusDict());
    }

    /**
     * 获取产品类型下拉列表
     */
    @GetMapping("/dict/type")
    @Operation(summary = "获取产品类型下拉列表")
    public R<List<DictDTO>> typeDict() {
        return R.ok(productAppService.getTypeDict());
    }
}
