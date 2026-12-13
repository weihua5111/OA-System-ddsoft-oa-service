package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 步骤会签人员仓储适配器（AD-002 第一批，TaskSignService 注入端口化）。
 *
 * <p>领域模型 {@link StepSignUser} 与持久化模型 {@link StepSignUserPO} 之间
 * 手写逐字段互转，通过 {@link StepSignUserMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常，SQL 口径由 Mapper 既有实现逐字承载。
 *
 * <p>薄委托约束：不判空兜底（null 列表原样返回 null）、不追加过滤条件、
 * 不改排序；selectByTaskId 的 SELECT 列表不含 proc_version/model_id，
 * 转换后这两个字段自然为 null，与迁移前调用点拿到的 PO 状态一致。
 */
@Component
@RequiredArgsConstructor
public class StepSignUserRepositoryAdapter implements StepSignUserRepository {

    private final StepSignUserMapper stepSignUserMapper;

    @Override
    public StepSignUser findByTaskId(String taskId) {
        return convertToDomain(stepSignUserMapper.selectByTaskId(taskId));
    }

    @Override
    public List<StepSignUser> listByInstIdAndStepId(String instId, String stepId) {
        List<StepSignUserPO> pos = stepSignUserMapper.selectByInstIdAndStepId(instId, stepId);
        if (pos == null) {
            return null;
        }
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public int insertIgnore(StepSignUser row) {
        return stepSignUserMapper.insertIgnore(convertToPO(row));
    }

    // ====================  AD-002 第二批新增（薄委托） ====================

    /** {@inheritDoc} 三参原样转交，返回值不做加工。 */
    @Override
    public int updateByTaskIdAndUserId(String taskId, String userId, Integer dealStatus) {
        return stepSignUserMapper.updateByTaskIdAndUserId(taskId, userId, dealStatus);
    }

    /** {@inheritDoc} 两参原样转交，返回值不做加工。 */
    @Override
    public int closePendingByTaskId(String taskId, String keepUserId) {
        return stepSignUserMapper.closePendingByTaskId(taskId, keepUserId);
    }

    /** {@inheritDoc} 最小列查询原样转交，未选列字段自然为 null，不做兜底。 */
    @Override
    public List<StepSignUser> listSignRowsByInstIdAndStepId(String instId, String stepId) {
        return convertToDomainList(stepSignUserMapper.selectSignRowsByInstIdAndStepId(instId, stepId));
    }

    /** {@inheritDoc} 待办口径查询原样转交（含 proc_version/model_id 版本锁字段）。 */
    @Override
    public List<StepSignUser> listPendingByInstIdAndStepId(String instId, String stepId) {
        return convertToDomainList(stepSignUserMapper.selectPendingByInstIdAndStepId(instId, stepId));
    }

    /** {@inheritDoc} 批量下推人查询原样转交（结果行只有 instId/userId 有值）。 */
    @Override
    public List<StepSignUser> listLastPusherByInstIds(List<String> instIds) {
        return convertToDomainList(stepSignUserMapper.selectLastPusherByInstIds(instIds));
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public List<String> listReadInstIdsAtCurrentStep(List<String> instIds) {
        return stepSignUserMapper.selectReadInstIdsAtCurrentStep(instIds);
    }

    /** {@inheritDoc} 三参原样转交，返回值不做加工。 */
    @Override
    public int softDeletePendingByUserId(String instId, String stepId, String userId) {
        return stepSignUserMapper.softDeletePendingByUserId(instId, stepId, userId);
    }

    /** {@inheritDoc} 两参原样转交，返回值不做加工。 */
    @Override
    public int softDeletePendingByInstIdAndStepId(String instId, String stepId) {
        return stepSignUserMapper.softDeletePendingByInstIdAndStepId(instId, stepId);
    }

    /** {@inheritDoc} 四参原样转交，返回值不做加工。 */
    @Override
    public int updatePendingUserId(String instId, String stepId, String sourceUserId, String targetUserId) {
        return stepSignUserMapper.updatePendingUserId(instId, stepId, sourceUserId, targetUserId);
    }

    // ====================  AD-002 第三批新增（TaskSupportService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 全量行查询原样转交，未选列字段（proc_version/model_id）自然为 null。 */
    @Override
    public List<StepSignUser> listAllByTaskId(String taskId) {
        return convertToDomainList(stepSignUserMapper.selectAllByTaskId(taskId));
    }

    /** {@inheritDoc} 按步骤查询原样转交，未选列字段自然为 null，不做兜底。 */
    @Override
    public List<StepSignUser> listByStepId(String stepId) {
        return convertToDomainList(stepSignUserMapper.selectByStepId(stepId));
    }

    // ====================  AD-002 第四批新增（OperationApplicationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 按实例查询原样转交，未选列字段（urge_num/proc_version/model_id）自然为 null。 */
    @Override
    public List<StepSignUser> listByInstId(String instId) {
        return convertToDomainList(stepSignUserMapper.selectByInstId(instId));
    }

    // ==================== AD-002 第五批新增（TaskQueryService / ProcessInstancePurgeService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 待办口径查询原样转交（ROW_NUMBER 去重取 id 最小行）。 */
    @Override
    public List<StepSignUser> listByUserId(String userId) {
        return convertToDomainList(stepSignUserMapper.selectByUserId(userId));
    }

    /** {@inheritDoc} 三参原样转交，排序与 LIMIT/OFFSET 由 Mapper SQL 承载。 */
    @Override
    public List<StepSignUser> listDoneByUserId(String userId, Integer offset, Integer limit) {
        return convertToDomainList(stepSignUserMapper.selectDoneByUserId(userId, offset, limit));
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public long countDoneByUserId(String userId) {
        return stepSignUserMapper.countDoneByUserId(userId);
    }

    /** {@inheritDoc} 三参原样转交，排序与 LIMIT/OFFSET 由 Mapper SQL 承载。 */
    @Override
    public List<StepSignUser> listTodoByUserIdPage(String userId, int offset, int limit) {
        return convertToDomainList(stepSignUserMapper.selectTodoByUserIdPage(userId, offset, limit));
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public long countTodoByUserId(String userId) {
        return stepSignUserMapper.countTodoByUserId(userId);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return stepSignUserMapper.deleteByInstId(instId);
    }

    /** PO 列表 → 领域列表（null 原样返回 null，薄委托不做兜底替换）。 */
    // ==================== AD-002 第六批新增（SubmitPostProcess/StartStep/ProcessInfo 注入端口化，薄委托） ====================

    /**
     * {@inheritDoc}
     * <p>20261212-chenweihua：全字段转 PO 后原样转交 MP insert（与 insertIgnore 的
     * ON CONFLICT DO NOTHING 刻意不同），冲突异常不吞，由启动链路逐条 try/catch 兜底。
     */
    @Override
    public int insert(StepSignUser row) {
        StepSignUserPO po = convertToPO(row);
        int affected = stepSignUserMapper.insert(po);
        // 第八批：ASSIGN_ID 生成的主键回写入参领域对象（ProcessAdvancedService.addTempSignUser
        // insert 后读 getId() 组装 signUserId 响应）；既有调用方（StartStep）不读 id，语义不受影响。
        row.setId(po.getId());
        return affected;
    }

    /** {@inheritDoc} 三参原样转交自定义 SQL，影响行数不做加工。 */
    @Override
    public int markRead(String instId, String stepId, String userId) {
        return stepSignUserMapper.markRead(instId, stepId, userId);
    }

    // ==================== AD-002 第七批新增（UrgeApplicationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 两参原样转交自定义 SQL（仅未办且未软删行 +1），影响行数不做加工。 */
    @Override
    public int incrementUrgeNum(String instId, String userId) {
        return stepSignUserMapper.incrementUrgeNum(instId, userId);
    }

    private List<StepSignUser> convertToDomainList(List<StepSignUserPO> pos) {
        if (pos == null) {
            return null;
        }
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    private StepSignUser convertToDomain(StepSignUserPO po) {
        if (po == null) {
            return null;
        }
        StepSignUser row = new StepSignUser();
        row.setId(po.getId());
        row.setStepSignUserId(po.getStepSignUserId());
        row.setInstid(po.getInstid());
        row.setProcKey(po.getProcKey());
        row.setStepid(po.getStepid());
        row.setUserId(po.getUserId());
        row.setUserType(po.getUserType());
        row.setSortNo(po.getSortNo());
        row.setDealStatus(po.getDealStatus());
        row.setCreateTime(po.getCreateTime());
        row.setReadTime(po.getReadTime());
        row.setDealTime(po.getDealTime());
        row.setShowStatus(po.getShowStatus());
        row.setJumpStatus(po.getJumpStatus());
        row.setTempStatus(po.getTempStatus());
        row.setTransferStatus(po.getTransferStatus());
        row.setTaskId(po.getTaskId());
        row.setUrgeNum(po.getUrgeNum());
        row.setDelFlag(po.getDelFlag());
        row.setProcVersion(po.getProcVersion());
        row.setModelId(po.getModelId());
        return row;
    }

    private StepSignUserPO convertToPO(StepSignUser row) {
        if (row == null) {
            return null;
        }
        StepSignUserPO po = new StepSignUserPO();
        po.setId(row.getId());
        po.setStepSignUserId(row.getStepSignUserId());
        po.setInstid(row.getInstid());
        po.setProcKey(row.getProcKey());
        po.setStepid(row.getStepid());
        po.setUserId(row.getUserId());
        po.setUserType(row.getUserType());
        po.setSortNo(row.getSortNo());
        po.setDealStatus(row.getDealStatus());
        po.setCreateTime(row.getCreateTime());
        po.setReadTime(row.getReadTime());
        po.setDealTime(row.getDealTime());
        po.setShowStatus(row.getShowStatus());
        po.setJumpStatus(row.getJumpStatus());
        po.setTempStatus(row.getTempStatus());
        po.setTransferStatus(row.getTransferStatus());
        po.setTaskId(row.getTaskId());
        po.setUrgeNum(row.getUrgeNum());
        po.setDelFlag(row.getDelFlag());
        po.setProcVersion(row.getProcVersion());
        po.setModelId(row.getModelId());
        return po;
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * {@inheritDoc}
     * <p>全字段转 PO 后原样转交 MP updateById（仅非 null 列落库）。
     * 行来自 selectByStepId 时 urge_num/proc_version/model_id 未选列恒 null，
     * 域往返不改变非 null 列集，与迁移前直连 updateById 逐字等价。
     */
    @Override
    public int updateById(StepSignUser row) {
        return stepSignUserMapper.updateById(convertToPO(row));
    }

    // ==================== AD-002 第十五批新增（ProcessOperationService 退回目标办理人注入端口化） ====================

    /**
     * {@inheritDoc}
     * <p>与 {@link #insert} 的唯一差异：stepSignUserId 为 null 时<b>不调用</b>
     * {@code StepSignUserPO#setStepSignUserId}，避免 PO 的「null→UUID」兜底 setter
     * 把该列写进 INSERT——迁移前 backProcess 调用点正是「new PO + 六个 setter、
     * 从不触碰该 setter」的列集口径。其余字段仍全量转交（调用点行上其余字段本就为
     * null，PO 普通 setter 传 null 与不调用终态一致）。
     */
    @Override
    public int insertWithoutStepSignUserId(StepSignUser row) {
        StepSignUserPO po = new StepSignUserPO();
        if (row.getStepSignUserId() != null) {
            po.setStepSignUserId(row.getStepSignUserId());
        }
        po.setId(row.getId());
        po.setInstid(row.getInstid());
        po.setProcKey(row.getProcKey());
        po.setStepid(row.getStepid());
        po.setUserId(row.getUserId());
        po.setUserType(row.getUserType());
        po.setSortNo(row.getSortNo());
        po.setDealStatus(row.getDealStatus());
        po.setCreateTime(row.getCreateTime());
        po.setReadTime(row.getReadTime());
        po.setDealTime(row.getDealTime());
        po.setShowStatus(row.getShowStatus());
        po.setJumpStatus(row.getJumpStatus());
        po.setTempStatus(row.getTempStatus());
        po.setTransferStatus(row.getTransferStatus());
        po.setTaskId(row.getTaskId());
        po.setUrgeNum(row.getUrgeNum());
        po.setDelFlag(row.getDelFlag());
        po.setProcVersion(row.getProcVersion());
        po.setModelId(row.getModelId());
        return stepSignUserMapper.insert(po);
    }
}
