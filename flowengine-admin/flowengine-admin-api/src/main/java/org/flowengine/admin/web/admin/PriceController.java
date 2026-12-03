package org.flowengine.admin.web.admin;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.PriceAuditDTO;
import org.flowengine.admin.application.dto.PriceQueryDTO;
import org.flowengine.admin.application.dto.PriceSaveDTO;
import org.flowengine.admin.application.service.PriceApplicationService;
import org.flowengine.admin.application.vo.PriceStatisticsVO;
import org.flowengine.admin.domain.model.market.entity.PriceAuditEntity;
import org.flowengine.admin.domain.model.market.entity.PriceEntity;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 价格管理 REST API
 * 对应前端价格管理模块 - index.vue
 */
@Slf4j
@RestController("fePriceController")
@RequiredArgsConstructor
@RequestMapping("/fe/market/product/price")
@Tag(name = "价格管理", description = "价格管理相关接口")
@Validated
@SaCheckLogin
public class PriceController {

    private final PriceApplicationService priceService;

    /**
     * 分页查询价格列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取价格列表", description = "分页查询价格列表，支持按名称、产品名称、创建者筛选")
    public R<IPage<PriceEntity>> getPriceList(
            @Parameter(description = "价格名称") @RequestParam(required = false) String name,
            @Parameter(description = "产品名称") @RequestParam(required = false) String productName,
            @Parameter(description = "创建者") @RequestParam(required = false) String createBy,
            @Parameter(description = "状态: 0-上线, 1-下线") @RequestParam(required = false) Integer state,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize) {

        PriceQueryDTO query = new PriceQueryDTO();
        query.setName(name);
        query.setProductName(productName);
        query.setCreateBy(createBy);
        query.setState(state);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);

        IPage<PriceEntity> page = priceService.findPage(query);
        return R.ok(page);
    }

    /**
     * 获取价格详情
     */
    @GetMapping("/{priceId}")
    @Operation(summary = "获取价格详情", description = "根据价格ID获取价格详细信息")
    public R<PriceEntity> getPriceDetail(
            @Parameter(description = "价格ID") @PathVariable String priceId) {
        PriceEntity price = priceService.getById(priceId);
        if (price == null) {
            return R.fail("价格不存在");
        }
        return R.ok(price);
    }

    /**
     * 获取价格统计
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取价格统计", description = "获取价格的统计信息，包括总数、上线数、下线数")
    public R<PriceStatisticsVO> getStatistics() {
        PriceStatisticsVO stats = priceService.getStatistics();
        return R.ok(stats);
    }

    /**
     * 保存价格（新增或更新）
     */
    @PostMapping
    @Operation(summary = "保存价格", description = "新增或更新价格信息")
    public R<String> savePrice(@Valid @RequestBody PriceSaveDTO dto) {
        String priceId;
        if (dto.getPriceId() != null && !dto.getPriceId().isEmpty()) {
            priceService.update(dto.getPriceId(), dto);
            priceId = dto.getPriceId();
            log.info("更新价格成功: priceId={}", priceId);
        } else {
            PriceEntity price = priceService.create(dto);
            priceId = price.getPriceId();
            log.info("创建价格成功: priceId={}", priceId);
        }
        return R.ok("保存成功", priceId);
    }

    /**
     * 删除价格
     */
    @DeleteMapping("/{priceId}")
    @Operation(summary = "删除价格", description = "根据价格ID删除价格")
    public R<Void> deletePrice(
            @Parameter(description = "价格ID") @PathVariable String priceId) {
        priceService.delete(priceId);
        return R.ok();
    }

    /**
     * 批量删除价格
     */
    @DeleteMapping("/batch")
    @Operation(summary = "批量删除价格", description = "批量删除价格，ID用逗号分隔")
    public R<Integer> deletePriceBatch(
            @Parameter(description = "价格ID，多个用逗号分隔") @RequestParam String ids) {
        int count = priceService.deleteBatch(ids);
        return R.ok(count);
    }

    /**
     * 更新价格状态（上架/下架）
     */
    @PutMapping("/{priceId}/status")
    @Operation(summary = "更新价格状态", description = "更新价格的上架/下架状态")
    public R<Void> updatePriceStatus(
            @Parameter(description = "价格ID") @PathVariable String priceId,
            @Parameter(description = "状态: 0-上线, 1-下线") @RequestParam Integer status) {
        priceService.updateState(priceId, status);
        return R.ok();
    }

    /**
     * 批量更新价格状态
     */
    @PutMapping("/batch/status")
    @Operation(summary = "批量更新价格状态", description = "批量更新价格的上下架状态")
    public R<Integer> updatePriceStatusBatch(
            @Parameter(description = "价格ID，多个用逗号分隔") @RequestParam String ids,
            @Parameter(description = "状态: 0-上线, 1-下线") @RequestParam Integer status) {
        int count = priceService.updateStateBatch(ids, status);
        return R.ok(count);
    }

    /**
     * 复制价格
     */
    @PostMapping("/{priceId}/copy")
    @Operation(summary = "复制价格", description = "复制价格信息，生成一个新的价格记录")
    public R<PriceEntity> copyPrice(
            @Parameter(description = "价格ID") @PathVariable String priceId) {
        PriceEntity copy = priceService.copy(priceId);
        return R.ok(copy);
    }

    /**
     * 获取价格审核记录列表
     */
    @GetMapping("/{priceId}/audit")
    @Operation(summary = "获取价格审核记录", description = "获取指定价格的所有审核记录")
    public R<List<PriceAuditEntity>> getAuditRecords(
            @Parameter(description = "价格ID") @PathVariable String priceId) {
        List<PriceAuditEntity> records = priceService.getAuditRecords(priceId);
        return R.ok(records);
    }

    /**
     * 提交价格审核
     */
    @PostMapping("/{priceId}/audit")
    @Operation(summary = "提交价格审核", description = "提交价格进行审核")
    public R<Void> submitForAudit(
            @Parameter(description = "价格ID") @PathVariable String priceId,
            @RequestBody(required = false) PriceAuditDTO dto) {
        priceService.submitForAudit(priceId, dto);
        return R.ok();
    }

    /**
     * 审核价格（通过/拒绝）
     */
    @PutMapping("/{priceId}/audit")
    @Operation(summary = "审核价格", description = "审核价格，通过或拒绝")
    public R<Void> auditPrice(
            @Parameter(description = "价格ID") @PathVariable String priceId,
            @Valid @RequestBody PriceAuditDTO dto) {
        priceService.auditPrice(priceId, dto);
        return R.ok();
    }
}
