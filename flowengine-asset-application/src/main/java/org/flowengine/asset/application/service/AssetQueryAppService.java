package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.vo.AssetDetailVO;
import org.flowengine.asset.application.vo.AssetEventVO;
import org.flowengine.asset.application.vo.AssetInfoVO;
import org.flowengine.asset.application.vo.AssetLifecycleVO;
import org.flowengine.asset.application.vo.AssetOverviewVO;
import org.flowengine.asset.application.vo.AuditLogVO;
import org.flowengine.asset.application.vo.BillVO;
import org.flowengine.asset.application.vo.DepreciationVO;
import org.flowengine.asset.application.vo.ExportTaskVO;
import org.flowengine.asset.domain.model.entity.AssetBill;
import org.flowengine.asset.domain.model.entity.AssetBillItem;
import org.flowengine.asset.domain.model.entity.AssetCategory;
import org.flowengine.asset.domain.model.entity.AssetDepreciation;
import org.flowengine.asset.domain.model.entity.AssetEvent;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.AssetLocation;
import org.flowengine.asset.domain.model.entity.Supplier;
import org.flowengine.asset.domain.model.query.AssetInfoQuery;
import org.flowengine.asset.domain.model.query.EventQuery;
import org.flowengine.asset.domain.model.repository.AssetBillItemRepository;
import org.flowengine.asset.domain.model.repository.AssetBillRepository;
import org.flowengine.asset.domain.model.repository.AssetCategoryRepository;
import org.flowengine.asset.domain.model.repository.AssetDepreciationRepository;
import org.flowengine.asset.domain.model.repository.AssetEventRepository;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.model.repository.AssetLocationRepository;
import org.flowengine.asset.domain.model.repository.AuditLogRepository;
import org.flowengine.asset.domain.model.repository.SupplierRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 台账只读编排。20261219-chenweihua：名称冗余按整页 ID 批量取回，
 * 逐行查分类/位置会把一次分页放大成 2N 次往返。
 * 20261220-chenweihua：详情聚合补齐关联单据/折旧/审计，入口统一 require 做租户与软删校验。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class AssetQueryAppService {

    private static final int MAX_PAGE_SIZE = 200;
    private static final int AUDIT_LIMIT = 100;
    private static final int LIFECYCLE_EVENT_LIMIT = 500;
    private static final String INFO_TABLE = "fe_asset_info";

    private final AssetInfoRepository infoRepository;
    private final AssetAccessGuard accessGuard;
    private final AssetCategoryRepository categoryRepository;
    private final AssetLocationRepository locationRepository;
    private final AssetEventRepository eventRepository;
    private final AssetBillItemRepository billItemRepository;
    private final AssetBillRepository billRepository;
    private final AssetDepreciationRepository depreciationRepository;
    private final AuditLogRepository auditLogRepository;
    private final SupplierRepository supplierRepository;
    private final CategoryAppService categoryAppService;
    private final LocationAppService locationAppService;
    private final AssetLogWriter logWriter;

    public PageResult<AssetInfoVO> page(AssetContext ctx, int pageNum, int pageSize, AssetInfoQuery query) {
        int size = checkPageSize(pageSize);
        AssetInfoQuery effective = expand(ctx, query);
        PageResult<AssetInfo> page = infoRepository.selectPage(ctx.tenantId(), pageNum, size, effective);
        return mapPage(ctx, page, pageNum, size);
    }

    public AssetDetailVO detail(AssetContext ctx, String id) {
        return toDetail(ctx, require(ctx, AssetIds.parse(id)));
    }

    public AssetOverviewVO overview(AssetContext ctx, String id) {
        AssetInfo info = require(ctx, AssetIds.parse(id));
        AssetOverviewVO vo = new AssetOverviewVO();
        vo.setCard(toDetail(ctx, info));
        PageResult<AssetEvent> events =
                eventRepository.findPage(ctx.tenantId(), info.getId(), 1, 20, new EventQuery(null, null, null));
        vo.setEvents(events.getRows().stream().map(AssetAssembler::event).toList());
        vo.setBills(billsOf(ctx, info));
        vo.setDepreciations(depreciationsOf(ctx, info));
        // 工单表与盘点三表尚未建（批次 2），workOrders/inventories 保持默认空数组，不造假数据。
        return vo;
    }

    public PageResult<AssetEventVO> events(AssetContext ctx, String id, int pageNum, int pageSize,
                                           EventQuery query) {
        int size = checkPageSize(pageSize);
        AssetInfo info = require(ctx, AssetIds.parse(id));
        PageResult<AssetEvent> page =
                eventRepository.findPage(ctx.tenantId(), info.getId(), pageNum, size, query);
        return PageResult.of(page.getRows().stream().map(AssetAssembler::event).toList(),
                page.getTotal(), pageNum, size);
    }

    public List<BillVO> bills(AssetContext ctx, String id) {
        return billsOf(ctx, require(ctx, AssetIds.parse(id)));
    }

    public List<DepreciationVO> depreciations(AssetContext ctx, String id) {
        return depreciationsOf(ctx, require(ctx, AssetIds.parse(id)));
    }

    public List<AuditLogVO> auditTrail(AssetContext ctx, String id) {
        AssetInfo info = require(ctx, AssetIds.parse(id));
        return auditLogRepository.findByRecord(ctx.tenantId(), INFO_TABLE, info.getId(), AUDIT_LIMIT)
                .stream().map(AssetAssembler::auditLog).toList();
    }

    public AssetLifecycleVO lifecycle(AssetContext ctx, String id) {
        AssetInfo info = require(ctx, AssetIds.parse(id));
        AssetLifecycleVO vo = new AssetLifecycleVO();
        vo.setCard(toDetail(ctx, info));
        PageResult<AssetEvent> events = eventRepository.findPage(ctx.tenantId(), info.getId(), 1,
                LIFECYCLE_EVENT_LIMIT, new EventQuery(null, null, null));
        vo.setEvents(events.getRows().stream().map(AssetAssembler::event).toList());
        vo.setBills(billsOf(ctx, info));
        vo.setDepreciations(depreciationsOf(ctx, info));
        return vo;
    }

    public ExportTaskVO export(AssetContext ctx, String keyword, String categoryId) {
        AssetInfoQuery query = new AssetInfoQuery(keyword, AssetIds.parseOptional(categoryId),
                null, null, null, null, null, null, null,
                categoryId == null ? List.of() : categoryAppService.subtreeIds(ctx, AssetIds.parse(categoryId)),
                List.of());
        long total = infoRepository.selectPage(ctx.tenantId(), 1, 1, query).getTotal();
        ExportTaskVO vo = new ExportTaskVO();
        vo.setTaskId(UUID.randomUUID().toString());
        vo.setStatus("PENDING");
        vo.setEstimatedRows(total);
        // 20261219-chenweihua：M1 导出只做受理登记，不生成文件、无轮询端点、无下载。
        // note 明确写入限制，前端直接展示，避免假 taskId 被误认为真异步任务。
        vo.setNote("M1 仅登记导出请求，不生成文件、无轮询端点、无下载；预计 " + total + " 行，文件导出将在后续批次开放");
        logWriter.audit(ctx, "fe_asset_info", null, "EXPORT", Map.of(), Map.of("estimatedRows", total));
        return vo;
    }

    private List<BillVO> billsOf(AssetContext ctx, AssetInfo info) {
        List<Long> billIds = billItemRepository.findByAssetId(ctx.tenantId(), info.getId()).stream()
                .map(AssetBillItem::getBillId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (billIds.isEmpty()) {
            return List.of();
        }
        return billRepository.findByIds(ctx.tenantId(), billIds).stream()
                .sorted(Comparator.comparing(AssetBill::getApplyTime,
                        Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder())))
                .map(bill -> {
                    // 不带明细：单据详情页才需要 items，列表聚合避免按单 N+1 查明细
                    BillVO vo = M2Assembler.bill(bill, List.of());
                    if (!ctx.sensitive()) {
                        vo.setAmount(null);
                    }
                    return vo;
                })
                .toList();
    }

    private List<DepreciationVO> depreciationsOf(AssetContext ctx, AssetInfo info) {
        return depreciationRepository.findByAssetId(ctx.tenantId(), info.getId()).stream()
                .sorted(Comparator.comparing(AssetDepreciation::getPeriod,
                        Comparator.nullsLast(Comparator.<String>reverseOrder())))
                .map(dep -> {
                    DepreciationVO vo = F0Assembler.depreciation(dep);
                    if (!ctx.sensitive()) {
                        vo.setOriginalValue(null);
                        vo.setPeriodAmount(null);
                        vo.setAccumulatedBefore(null);
                        vo.setAccumulatedAfter(null);
                        vo.setNetValue(null);
                        vo.setTailAdjust(null);
                    }
                    return vo;
                })
                .toList();
    }

    private AssetInfoQuery expand(AssetContext ctx, AssetInfoQuery query) {
        List<Long> categoryIds = query.categoryId() == null
                ? List.of() : categoryAppService.subtreeIds(ctx, query.categoryId());
        List<Long> locationIds = query.locationId() == null
                ? List.of() : locationAppService.subtreeIds(ctx, query.locationId());
        return new AssetInfoQuery(query.keyword(), query.categoryId(), query.deptId(), query.locationId(),
                query.status(), query.useStatus(), query.ownerUserId(), query.criticality(),
                query.sort(), categoryIds, locationIds);
    }

    private PageResult<AssetInfoVO> mapPage(AssetContext ctx, PageResult<AssetInfo> page,
                                            int pageNum, int pageSize) {
        Set<Long> categoryIds = page.getRows().stream().map(AssetInfo::getCategoryId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Set<Long> locationIds = page.getRows().stream().map(AssetInfo::getLocationId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<Long, AssetCategory> categories = categoryRepository.findByIds(ctx.tenantId(), List.copyOf(categoryIds))
                .stream().collect(Collectors.toMap(AssetCategory::getId, Function.identity(), (a, b) -> a));
        Map<Long, AssetLocation> locations = locationRepository.findByIds(ctx.tenantId(), List.copyOf(locationIds))
                .stream().collect(Collectors.toMap(AssetLocation::getId, Function.identity(), (a, b) -> a));
        return PageResult.of(
                AssetAssembler.toInfos(page.getRows(), categories, locations, ctx.sensitive()),
                page.getTotal(), pageNum, pageSize);
    }

    private AssetDetailVO toDetail(AssetContext ctx, AssetInfo info) {
        Map<Long, AssetCategory> categories = new HashMap<>();
        if (info.getCategoryId() != null) {
            categoryRepository.findByIds(ctx.tenantId(), List.of(info.getCategoryId()))
                    .forEach(c -> categories.put(c.getId(), c));
        }
        Map<Long, AssetLocation> locations = new HashMap<>();
        if (info.getLocationId() != null) {
            locationRepository.findByIds(ctx.tenantId(), List.of(info.getLocationId()))
                    .forEach(l -> locations.put(l.getId(), l));
        }
        return AssetAssembler.toDetail(info, categories, locations, ctx.sensitive(),
                supplierName(ctx, info.getSupplierId()));
    }

    private String supplierName(AssetContext ctx, Long supplierId) {
        if (supplierId == null) {
            return null;
        }
        return supplierRepository.findById(supplierId)
                .filter(s -> ctx.tenantId().equals(s.getTenantId()) && "0".equals(s.getDelFlag()))
                .map(Supplier::getSupplierName)
                .orElse(null);
    }

    private AssetInfo require(AssetContext ctx, Long id) {
        return accessGuard.require(ctx, id);
    }

    private int checkPageSize(int pageSize) {
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new ServiceException("[ASSET_001] pageSize 必须在 1~200 之间");
        }
        return pageSize;
    }
}
