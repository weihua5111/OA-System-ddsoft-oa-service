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
 * 互换会改变落库行为。读侧三个 PO 列表方法本批未收敛（门面返回类型未动），
 * 故本适配器暂只有写入方向转换。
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
}