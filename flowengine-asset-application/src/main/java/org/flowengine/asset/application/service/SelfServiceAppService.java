package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.SelfServiceTaskSaveDTO;
import org.flowengine.asset.application.vo.AssetInfoVO;
import org.flowengine.asset.application.vo.BillVO;
import org.flowengine.asset.application.vo.SelfServiceTaskVO;
import org.flowengine.asset.domain.model.entity.AssetSelfServiceTask;
import org.flowengine.asset.domain.model.query.AssetInfoQuery;
import org.flowengine.asset.domain.model.query.BillQuery;
import org.flowengine.asset.domain.model.query.SelfServiceTaskQuery;
import org.flowengine.asset.domain.model.repository.AssetSelfServiceTaskRepository;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * F0-3 员工自助编排。为什么个人资产复用台账查询：过滤条件落到 owner/user 字段，
 * 由既有查询服务做分类/位置展开与 VO 组装，避免复制一套不完整的查询逻辑。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class SelfServiceAppService {

    private final AssetQueryAppService assetQuery;
    private final BillAppService billAppService;
    private final AssetSelfServiceTaskRepository taskRepository;
    private final AssetLogWriter logWriter;

    /** 我的资产：责任人或使用人必须是登录用户，绝不接受外部传入 userId。 */
    public PageResult<AssetInfoVO> myAssets(AssetContext ctx, int pageNum, int pageSize, String keyword) {
        AssetInfoQuery query = new AssetInfoQuery(keyword, null, null, null, null, null,
                ctx.userId(), null, null, List.of(), List.of());
        return assetQuery.page(ctx, pageNum, pageSize, query);
    }

    /** 我的申请：复用单据中心分页，按申请人过滤（审批状态可选）。 */
    public PageResult<BillVO> myBills(AssetContext ctx, int pageNum, int pageSize, String status) {
        return billAppService.page(ctx, pageNum, pageSize, new BillQuery(null, status, null));
    }

    public PageResult<SelfServiceTaskVO> myTasks(AssetContext ctx, int pageNum, int pageSize, String status) {
        return F0Page.map(taskRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize),
                new SelfServiceTaskQuery(null, status, ctx.userId())), F0Assembler::selfServiceTask);
    }

    /** 管理员分发盘点任务给指定责任人。 */
    public SelfServiceTaskVO distribute(AssetContext ctx, SelfServiceTaskSaveDTO dto) {
        if (dto.assigneeId() == null) {
            throw new ServiceException("[ASSET_001] 必须指定任务责任人");
        }
        AssetSelfServiceTask task = new AssetSelfServiceTask();
        task.setTenantId(ctx.tenantId());
        task.setTaskNo(M2EventWriter.nextNo("ST"));
        task.setTaskType(dto.taskType() == null ? "INVENTORY_CONFIRM" : dto.taskType());
        task.setTitle(dto.title());
        task.setAssetIds(dto.assetIds());
        task.setAssigneeId(AssetIds.parse(dto.assigneeId()));
        task.setAssigneeName(dto.assigneeName());
        task.setStatus(F0Policies.SELF_PENDING);
        task.setDueDate(dto.dueDate() == null || dto.dueDate().isBlank() ? null : java.time.LocalDate.parse(dto.dueDate()));
        task.setRemark(dto.remark());
        task.setCreateBy(ctx.userId());
        task.setCreateTime(LocalDateTime.now());
        AssetSelfServiceTask saved = taskRepository.save(task);
        logWriter.audit(ctx, "fe_asset_self_service_task", saved.getId(), "DISTRIBUTE", Map.of(),
                Map.of("taskNo", saved.getTaskNo(), "assigneeId", String.valueOf(saved.getAssigneeId())));
        return F0Assembler.selfServiceTask(saved);
    }

    /** 确认任务：确认人必须是任务分发的责任人，越权返回 403。 */
    public SelfServiceTaskVO confirm(AssetContext ctx, String id) {
        AssetSelfServiceTask task = taskRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 任务不存在"));
        F0Policies.assertSelfOwnership(task.getAssigneeId(), ctx.userId());
        if (F0Policies.SELF_CONFIRMED.equals(task.getStatus())) {
            throw new ServiceException("[ASSET_009] 任务已确认，拒绝重复确认");
        }
        Map<String, Object> before = new HashMap<>();
        before.put("status", task.getStatus() == null ? "" : task.getStatus());
        task.setStatus(F0Policies.SELF_CONFIRMED);
        task.setConfirmTime(LocalDateTime.now());
        task.setUpdateBy(ctx.userId());
        task.setUpdateTime(LocalDateTime.now());
        AssetSelfServiceTask saved = taskRepository.save(task);
        logWriter.audit(ctx, "fe_asset_self_service_task", saved.getId(), "CONFIRM", before,
                Map.of("status", saved.getStatus()));
        return F0Assembler.selfServiceTask(saved);
    }
}
