package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.task.ProcTask;
import org.flowengine.workflow.domain.repository.ProcTaskRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcTaskMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcTaskPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程任务清理仓储适配器（AD-002 第八批，ModelApplicationService 注入端口化）。
 *
 * <p>薄委托：自定义 SQL 原样转交 {@link ProcTaskMapper}，不判空、不吞异常、不改返回值语义。
 * 与 TaskRepositoryImpl（落 TaskMapper/TaskPO 列集）刻意分立，见端口 javadoc。
 *
 * <p>AD-002 第十批（ProcessTaskApplicationService 注入端口化）扩展：
 * 分页/待办/按任务ID查询/按主键更新，Wrapper 逐字搬移迁移前应用层直拼，
 * 领域模型 {@link ProcTask} 与 {@link ProcTaskPO} 手写逐字段互转（27 字段对称）。
 */
@Component
@RequiredArgsConstructor
public class ProcTaskRepositoryAdapter implements ProcTaskRepository {

    private final ProcTaskMapper procTaskMapper;

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByProcKey(String procKey) {
        return procTaskMapper.deleteByProcKey(procKey);
    }

    // ==================== AD-002 第十批新增（ProcessTaskApplicationService 注入端口化） ====================

    /**
     * {@inheritDoc}
     * <p>Wrapper 与分页逐字搬移迁移前 queryPage 的拼装：五个可选条件（字符串非空白才追加、
     * status 非 null 才追加）+ del_flag=0 恒定 + create_time 倒序；
     * Page 参数保持 {@code offset/pageSize+1} 整除口径。
     */
    @Override
    public List<ProcTask> findPage(String assignee, Integer status, String procDefKey, String procInstId,
                                   String businessKey, int pageNum, int pageSize) {
        LambdaQueryWrapper<ProcTaskPO> wrapper = new LambdaQueryWrapper<>();
        if (assignee != null && !assignee.isBlank()) {
            wrapper.eq(ProcTaskPO::getAssignee, assignee);
        }
        if (status != null) {
            wrapper.eq(ProcTaskPO::getStatus, status);
        }
        if (procDefKey != null && !procDefKey.isBlank()) {
            wrapper.eq(ProcTaskPO::getProcDefKey, procDefKey);
        }
        if (procInstId != null && !procInstId.isBlank()) {
            wrapper.eq(ProcTaskPO::getProcInstId, procInstId);
        }
        if (businessKey != null && !businessKey.isBlank()) {
            wrapper.eq(ProcTaskPO::getBusinessKey, businessKey);
        }
        wrapper.eq(ProcTaskPO::getDelFlag, 0)
                .orderByDesc(ProcTaskPO::getCreateTime);

        int offset = (pageNum - 1) * pageSize;
        List<ProcTaskPO> poList = procTaskMapper.selectPage(
                new Page<>(offset / pageSize + 1, pageSize), wrapper).getRecords();
        return toDomainList(poList);
    }

    /** {@inheritDoc} 自定义 SQL 原样转交，逐行转领域模型。 */
    @Override
    public List<ProcTask> findTodoByAssignee(String assignee) {
        return toDomainList(procTaskMapper.selectTodoByAssignee(assignee));
    }

    /** {@inheritDoc} 自定义 SQL 原样转交，未命中返回 null（与迁移前 PO==null 判断逐字等价）。 */
    @Override
    public ProcTask findByTaskId(String taskId) {
        return toDomain(procTaskMapper.selectByTaskId(taskId));
    }

    /** {@inheritDoc} 全字段转 PO 后原样转交 MP updateById（仅更新非 null 列），影响行数不做加工。 */
    @Override
    public int updateById(ProcTask task) {
        return procTaskMapper.updateById(toPO(task));
    }

    /**
     * PO 列表转领域模型列表（Mapper 返回 null 时返回空列表，与既有适配器先例同口径）。
     */
    private static List<ProcTask> toDomainList(List<ProcTaskPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream().map(ProcTaskRepositoryAdapter::toDomain).collect(Collectors.toList());
    }

    /**
     * 领域模型转持久化对象（手写逐字段，禁反射/BeanUtils；27 字段与 toDomain 互为镜像，
     * 含 updateTime，不得漏映射——签收/完成整行读改写路径漏一列即改行为）。
     */
    private static ProcTaskPO toPO(ProcTask task) {
        if (task == null) {
            return null;
        }
        ProcTaskPO po = new ProcTaskPO();
        po.setId(task.getId());
        po.setTaskId(task.getTaskId());
        po.setTaskName(task.getTaskName());
        po.setTaskDefKey(task.getTaskDefKey());
        po.setProcessInstanceId(task.getProcessInstanceId());
        po.setDefinitionKey(task.getDefinitionKey());
        po.setProcInstId(task.getProcInstId());
        po.setProcDefId(task.getProcDefId());
        po.setProcDefKey(task.getProcDefKey());
        po.setStatus(task.getStatus());
        po.setTaskType(task.getTaskType());
        po.setNodeType(task.getNodeType());
        po.setAssignee(task.getAssignee());
        po.setCandidateUsers(task.getCandidateUsers());
        po.setCandidateGroups(task.getCandidateGroups());
        po.setCreateTime(task.getCreateTime());
        po.setEndTime(task.getEndTime());
        po.setDueDate(task.getDueDate());
        po.setPriority(task.getPriority());
        po.setBusinessKey(task.getBusinessKey());
        po.setBusinessType(task.getBusinessType());
        po.setTenantId(task.getTenantId());
        po.setCreateBy(task.getCreateBy());
        po.setUpdateBy(task.getUpdateBy());
        po.setUpdateTime(task.getUpdateTime());
        po.setDelFlag(task.getDelFlag());
        po.setRemark(task.getRemark());
        return po;
    }

    /**
     * 持久化对象转领域模型（手写逐字段，禁反射/BeanUtils）。
     */
    private static ProcTask toDomain(ProcTaskPO po) {
        if (po == null) {
            return null;
        }
        ProcTask task = new ProcTask();
        task.setId(po.getId());
        task.setTaskId(po.getTaskId());
        task.setTaskName(po.getTaskName());
        task.setTaskDefKey(po.getTaskDefKey());
        task.setProcessInstanceId(po.getProcessInstanceId());
        task.setDefinitionKey(po.getDefinitionKey());
        task.setProcInstId(po.getProcInstId());
        task.setProcDefId(po.getProcDefId());
        task.setProcDefKey(po.getProcDefKey());
        task.setStatus(po.getStatus());
        task.setTaskType(po.getTaskType());
        task.setNodeType(po.getNodeType());
        task.setAssignee(po.getAssignee());
        task.setCandidateUsers(po.getCandidateUsers());
        task.setCandidateGroups(po.getCandidateGroups());
        task.setCreateTime(po.getCreateTime());
        task.setEndTime(po.getEndTime());
        task.setDueDate(po.getDueDate());
        task.setPriority(po.getPriority());
        task.setBusinessKey(po.getBusinessKey());
        task.setBusinessType(po.getBusinessType());
        task.setTenantId(po.getTenantId());
        task.setCreateBy(po.getCreateBy());
        task.setUpdateBy(po.getUpdateBy());
        task.setUpdateTime(po.getUpdateTime());
        task.setDelFlag(po.getDelFlag());
        task.setRemark(po.getRemark());
        return task;
    }
}