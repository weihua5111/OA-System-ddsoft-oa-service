package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.F0OperationDTOs.DepLineDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.DepreciationPostDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.VoucherPushDTO;
import org.flowengine.asset.domain.service.DepreciationEngine.Input;
import org.flowengine.asset.domain.service.DepreciationEngine.Result;
import org.flowengine.asset.application.vo.F0OperationVOs.DepPostVO;
import org.flowengine.asset.application.vo.F0OperationVOs.DepPreviewVO;
import org.flowengine.asset.application.vo.DepreciationPeriodVO;
import org.flowengine.asset.application.vo.DepreciationVO;
import org.flowengine.asset.domain.model.entity.AssetDepreciation;
import org.flowengine.asset.domain.model.entity.AssetDepreciationPeriod;
import org.flowengine.asset.domain.model.query.DepreciationPeriodQuery;
import org.flowengine.asset.domain.model.query.DepreciationQuery;
import org.flowengine.asset.domain.model.repository.AssetDepreciationPeriodRepository;
import org.flowengine.asset.domain.model.repository.AssetDepreciationRepository;
import org.flowengine.asset.domain.service.DepreciationEngine;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * F0-2 折旧计提编排。为什么预览与过账分两步：预览只算不写库供前端确认，
 * 过账在一个事务内写明细+更新期间+审计，重复过账被唯一索引与领域规则双重拒绝。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class DepreciationAppService {

    private final AssetDepreciationPeriodRepository periodRepository;
    private final AssetDepreciationRepository depRepository;
    private final AssetLogWriter logWriter;

    public PageResult<DepreciationPeriodVO> periodPage(AssetContext ctx, int pageNum, int pageSize, DepreciationPeriodQuery query) {
        return F0Page.map(periodRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query), F0Assembler::depreciationPeriod);
    }

    public DepreciationPeriodVO createPeriod(AssetContext ctx, String period, String periodStart, String periodEnd, String remark) {
        String normalized = F0Policies.normalizePeriod(period);
        if (periodRepository.findByPeriod(ctx.tenantId(), normalized).isPresent()) {
            throw new ServiceException("[ASSET_009] 会计期间已存在：" + normalized);
        }
        AssetDepreciationPeriod entity = new AssetDepreciationPeriod();
        entity.setTenantId(ctx.tenantId());
        entity.setPeriod(normalized);
        entity.setPeriodStart(parseDate(periodStart));
        entity.setPeriodEnd(parseDate(periodEnd));
        entity.setStatus(F0Policies.PERIOD_NOT_STARTED);
        entity.setTotalAmount(BigDecimal.ZERO);
        entity.setAssetCount(0);
        entity.setRemark(remark);
        entity.setCreateBy(ctx.userId());
        entity.setCreateTime(LocalDateTime.now());
        AssetDepreciationPeriod saved = periodRepository.save(entity);
        logWriter.audit(ctx, "fe_asset_depreciation_period", saved.getId(), "ADD", Map.of(), Map.of("period", saved.getPeriod()));
        return F0Assembler.depreciationPeriod(saved);
    }

    public DepreciationPeriodVO closePeriod(AssetContext ctx, String id) {
        AssetDepreciationPeriod period = requirePeriod(ctx, id);
        if (F0Policies.PERIOD_CLOSED.equals(period.getStatus())) {
            throw new ServiceException("[ASSET_006] 期间已结账");
        }
        Map<String, Object> before = Map.of("status", period.getStatus());
        period.setStatus(F0Policies.PERIOD_CLOSED);
        period.setCloseTime(LocalDateTime.now());
        period.setUpdateBy(ctx.userId());
        period.setUpdateTime(LocalDateTime.now());
        AssetDepreciationPeriod saved = periodRepository.save(period);
        logWriter.audit(ctx, "fe_asset_depreciation_period", saved.getId(), "CLOSE", before, Map.of("status", saved.getStatus()));
        return F0Assembler.depreciationPeriod(saved);
    }

    /** 计提预览：只计算不落库，前端展示确认后再调 post。 */
    public List<DepPreviewVO> preview(AssetContext ctx, DepreciationPostDTO dto) {
        String period = F0Policies.normalizePeriod(dto.period());
        if (dto.lines() == null || dto.lines().isEmpty()) {
            throw new ServiceException("[ASSET_001] 计提明细不能为空");
        }
        List<DepPreviewVO> rows = new ArrayList<>();
        for (DepLineDTO line : dto.lines()) {
            Result result = compute(line);
            DepPreviewVO vo = new DepPreviewVO();
            vo.setAssetId(line.assetId());
            vo.setOriginalValue(num(line.originalValue()));
            vo.setMethod(line.method());
            vo.setPeriodAmount(result.periodAmount());
            vo.setAccumulatedBefore(depRepository.findByPeriodAndAssetId(ctx.tenantId(), period, AssetIds.parse(line.assetId()))
                    .map(d -> d.getAccumulatedBefore() == null ? BigDecimal.ZERO : d.getAccumulatedBefore())
                    .orElse(BigDecimal.ZERO));
            vo.setAccumulatedAfter(result.accumulatedAfter());
            vo.setNetValue(result.netValue());
            vo.setTailAdjust(result.tailAdjust());
            vo.setNote(result.note());
            rows.add(vo);
        }
        return rows;
    }

    /** 过账：一个事务写全部明细、更新期间汇总、写审计与事件。 */
    public DepPostVO post(AssetContext ctx, DepreciationPostDTO dto) {
        String period = F0Policies.normalizePeriod(dto.period());
        AssetDepreciationPeriod periodEntity = periodRepository.findByPeriod(ctx.tenantId(), period)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 会计期间不存在，请先创建：" + period));
        F0Policies.assertPeriodPostable(periodEntity.getStatus());
        if (dto.lines() == null || dto.lines().isEmpty()) {
            throw new ServiceException("[ASSET_001] 计提明细不能为空");
        }
        BigDecimal total = BigDecimal.ZERO;
        int count = 0;
        List<String> voucherNos = new ArrayList<>();
        for (DepLineDTO line : dto.lines()) {
            Long assetId = AssetIds.parse(line.assetId());
            // 重复计提拒绝：同一资产同一期间只能有一条 POSTED 明细
            F0Policies.assertNoDuplicatePost(depRepository.findByPeriodAndAssetId(ctx.tenantId(), period, assetId)
                    .map(d -> F0Policies.DEP_POSTED.equals(d.getPostStatus())).orElse(false));
            Result result = compute(line);
            BigDecimal before = result.accumulatedAfter().subtract(result.periodAmount());
            AssetDepreciation dep = new AssetDepreciation();
            dep.setTenantId(ctx.tenantId());
            dep.setPeriod(period);
            dep.setAssetId(assetId);
            dep.setMethod(line.method());
            dep.setOriginalValue(num(line.originalValue()));
            dep.setUsefulLife(line.usefulLife() == null ? null : Integer.valueOf(line.usefulLife()));
            dep.setUsedMonths(line.usedMonths() == null ? 0 : Integer.valueOf(line.usedMonths()));
            dep.setPeriodAmount(result.periodAmount());
            dep.setAccumulatedBefore(before);
            dep.setAccumulatedAfter(result.accumulatedAfter());
            dep.setNetValue(result.netValue());
            dep.setTailAdjust(result.tailAdjust());
            dep.setPostStatus(F0Policies.DEP_POSTED);
            dep.setCalcNote(result.note());
            AssetDepreciation saved = depRepository.save(dep);
            logWriter.audit(ctx, "fe_asset_depreciation", saved.getId(), "POST", Map.of(),
                    Map.of("period", period, "assetId", String.valueOf(assetId), "periodAmount", result.periodAmount()));
            total = total.add(result.periodAmount());
            count++;
        }
        String voucherNo = M2EventWriter.nextNo("VCH");
        periodEntity.setStatus(F0Policies.PERIOD_RUNNING);
        periodEntity.setAssetCount(periodEntity.getAssetCount() == null ? count : periodEntity.getAssetCount() + count);
        periodEntity.setTotalAmount((periodEntity.getTotalAmount() == null ? BigDecimal.ZERO : periodEntity.getTotalAmount()).add(total));
        periodEntity.setVoucherNo(voucherNo);
        periodEntity.setUpdateBy(ctx.userId());
        periodEntity.setUpdateTime(LocalDateTime.now());
        periodRepository.save(periodEntity);
        voucherNos.add(voucherNo);
        logWriter.audit(ctx, "fe_asset_depreciation_period", periodEntity.getId(), "POST", Map.of(),
                Map.of("period", period, "count", count, "totalAmount", total));
        DepPostVO vo = new DepPostVO();
        vo.setPeriod(period);
        vo.setCount(count);
        vo.setTotalAmount(total);
        vo.setVoucherNos(voucherNos);
        return vo;
    }

    /** 凭证推送 DTO 组装（对接财务系统的出站契约，本系统只生成 DTO 不直接写财务库）。 */
    public Map<String, Object> buildVoucher(AssetContext ctx, VoucherPushDTO dto) {
        String period = F0Policies.normalizePeriod(dto.period());
        List<AssetDepreciation> rows = depRepository.findByPeriod(ctx.tenantId(), period);
        BigDecimal total = rows.stream().map(AssetDepreciation::getPeriodAmount)
                .filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> voucher = new HashMap<>();
        voucher.put("period", period);
        voucher.put("voucherNo", dto.voucherNo() == null ? M2EventWriter.nextNo("VCH") : dto.voucherNo());
        voucher.put("lineCount", rows.size());
        voucher.put("totalAmount", total);
        voucher.put("currency", "CNY");
        return voucher;
    }

    public PageResult<DepreciationVO> page(AssetContext ctx, int pageNum, int pageSize, DepreciationQuery query) {
        return F0Page.map(depRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query), F0Assembler::depreciation);
    }

    // ---------- 内部 ----------
    private Result compute(DepLineDTO line) {
        return DepreciationEngine.calculate(new Input(
                line.method(),
                num(line.originalValue()),
                num(line.salvageRate()),
                line.usefulLife() == null ? null : Integer.valueOf(line.usefulLife()),
                null,
                line.usedMonths() == null ? 0 : Integer.valueOf(line.usedMonths()),
                num(line.periodUnits()),
                num(line.totalUnits())));
    }

    private BigDecimal num(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            throw new ServiceException("[ASSET_001] 金额格式错误：" + value);
        }
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] 日期格式应为 YYYY-MM-DD：" + value);
        }
    }

    private AssetDepreciationPeriod requirePeriod(AssetContext ctx, String id) {
        return periodRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 会计期间不存在"));
    }
}
