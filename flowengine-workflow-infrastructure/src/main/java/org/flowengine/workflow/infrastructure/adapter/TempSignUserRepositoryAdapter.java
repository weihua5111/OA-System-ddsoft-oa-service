package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.user.TempSignUser;
import org.flowengine.workflow.domain.repository.TempSignUserRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.TempSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TempSignUserPO;
import org.springframework.stereotype.Component;

/**
 * 临时会签人仓储适配器（AD-002 第一批，TaskSignService 注入端口化）。
 *
 * <p>领域模型 {@link TempSignUser} 与持久化模型 {@link TempSignUserPO} 之间
 * 手写逐字段互转。不使用反射/BeanUtils，不吞异常。
 *
 * <p><b>insert 刻意委托 BaseMapper.insert</b>（而非自定义 insertTempSignUser）：
 * 迁移前调用点走 MyBatis-Plus 自动 insert，id 按 ASSIGN_ID 生成、update_time 等
 * 非空字段全部落列；自定义 SQL 的列集不同（硬编码 del_flag=0、不落 update_time），
 * 互换会改变落库行为。读侧三个列表方法已全部收敛为域模型出参
 * （wfapi1 M3 批次门面返回类型同步改 List&lt;TempSignUser&gt;，JSON 等价测试锁定）。
 */
@Component
@RequiredArgsConstructor
public class TempSignUserRepositoryAdapter implements TempSignUserRepository {

    private final TempSignUserMapper tempSignUserMapper;

    @Override
    public boolean isTempSignUser(String userId, String taskId) {
        return tempSignUserMapper.isTempSignUser(userId, taskId);
    }

    @Override
    public int insert(TempSignUser tempSignUser) {
        return tempSignUserMapper.insert(convertToPO(tempSignUser));
    }

    @Override
    public long countPendingByUserId(String userId) {
        return tempSignUserMapper.countPendingByUserId(userId);
    }

    /**
     * {@inheritDoc}
     * <p>20261212-chenweihua：AD-002 第三批。SELECT * 全列查询原样转交，
     * 逐字段 PO→领域互转；Mapper 返回 null 时原样返回 null（薄委托，不做兜底替换）。
     */
    @Override
    public java.util.List<TempSignUser> listByInstIdAndStepId(String instId, String stepId) {
        java.util.List<TempSignUserPO> pos = tempSignUserMapper.selectByInstIdAndStepId(instId, stepId);
        if (pos == null) {
            return null;
        }
        return pos.stream().map(this::convertToDomain).collect(java.util.stream.Collectors.toList());
    }

    private TempSignUserPO convertToPO(TempSignUser row) {
        if (row == null) {
            return null;
        }
        TempSignUserPO po = new TempSignUserPO();
        po.setId(row.getId());
        po.setTempSignUserId(row.getTempSignUserId());
        po.setInstId(row.getInstId());
        po.setProcKey(row.getProcKey());
        po.setStepId(row.getStepId());
        po.setStepName(row.getStepName());
        po.setUserId(row.getUserId());
        po.setUserName(row.getUserName());
        po.setTaskId(row.getTaskId());
        po.setParentTaskId(row.getParentTaskId());
        po.setAddUserId(row.getAddUserId());
        po.setAddUserName(row.getAddUserName());
        po.setAddTime(row.getAddTime());
        po.setDealStatus(row.getDealStatus());
        po.setDealTime(row.getDealTime());
        po.setDealOpinion(row.getDealOpinion());
        po.setApprovalResult(row.getApprovalResult());
        po.setValidStatus(row.getValidStatus());
        po.setAffectFlow(row.getAffectFlow());
        po.setRemark(row.getRemark());
        po.setDelFlag(row.getDelFlag());
        po.setCreateTime(row.getCreateTime());
        po.setUpdateTime(row.getUpdateTime());
        return po;
    }

    /** PO → 领域模型（逐字段，与 convertToPO 对称；null 原样返回 null）。 */
    private TempSignUser convertToDomain(TempSignUserPO po) {
        if (po == null) {
            return null;
        }
        TempSignUser row = new TempSignUser();
        row.setId(po.getId());
        row.setTempSignUserId(po.getTempSignUserId());
        row.setInstId(po.getInstId());
        row.setProcKey(po.getProcKey());
        row.setStepId(po.getStepId());
        row.setStepName(po.getStepName());
        row.setUserId(po.getUserId());
        row.setUserName(po.getUserName());
        row.setTaskId(po.getTaskId());
        row.setParentTaskId(po.getParentTaskId());
        row.setAddUserId(po.getAddUserId());
        row.setAddUserName(po.getAddUserName());
        row.setAddTime(po.getAddTime());
        row.setDealStatus(po.getDealStatus());
        row.setDealTime(po.getDealTime());
        row.setDealOpinion(po.getDealOpinion());
        row.setApprovalResult(po.getApprovalResult());
        row.setValidStatus(po.getValidStatus());
        row.setAffectFlow(po.getAffectFlow());
        row.setRemark(po.getRemark());
        row.setDelFlag(po.getDelFlag());
        row.setCreateTime(po.getCreateTime());
        row.setUpdateTime(po.getUpdateTime());
        return row;
    }

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return tempSignUserMapper.deleteByInstId(instId);
    }

    // ==================== wfapi1 M3 批次新增（门面读侧收敛，薄委托） ====================

    /** {@inheritDoc} SELECT * 原样转交，逐字段 PO→领域；null 原样返回 null。 */
    @Override
    public java.util.List<TempSignUser> listByInstId(String instId) {
        java.util.List<TempSignUserPO> pos = tempSignUserMapper.selectByInstId(instId);
        if (pos == null) {
            return null;
        }
        return pos.stream().map(this::convertToDomain).collect(java.util.stream.Collectors.toList());
    }

    /** {@inheritDoc} SELECT * 原样转交，逐字段 PO→领域；null 原样返回 null。 */
    @Override
    public java.util.List<TempSignUser> listPendingByUserId(String userId) {
        java.util.List<TempSignUserPO> pos = tempSignUserMapper.selectPendingByUserId(userId);
        if (pos == null) {
            return null;
        }
        return pos.stream().map(this::convertToDomain).collect(java.util.stream.Collectors.toList());
    }
}