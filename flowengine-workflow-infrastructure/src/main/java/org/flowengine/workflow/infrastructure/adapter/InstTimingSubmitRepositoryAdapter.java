package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstTimingSubmit;
import org.flowengine.workflow.domain.repository.InstTimingSubmitRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstTimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstTimingSubmitPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程实例定时提交仓储适配器（DDD Infrastructure 层）
 * <p>
 * 将 InstTimingSubmitPO 转换为领域模型 InstTimingSubmit，
 * 通过 InstTimingSubmitMapper 操作 fe_wf_timing_submit 表。
 *
 */
@Component
@RequiredArgsConstructor
public class InstTimingSubmitRepositoryAdapter implements InstTimingSubmitRepository {

    private final InstTimingSubmitMapper instTimingSubmitMapper;

    @Override
    public List<InstTimingSubmit> findByInstId(String instId) {
        return toDomainList(instTimingSubmitMapper.selectByInstId(instId));
    }

    @Override
    public int deleteByInstId(String instId) {
        return instTimingSubmitMapper.deleteByInstId(instId);
    }

    @Override
    public int cancelByInstId(String instId) {
        return instTimingSubmitMapper.cancelByInstId(instId);
    }

    @Override
    public List<InstTimingSubmit> findPendingSubmit() {
        return toDomainList(instTimingSubmitMapper.selectPendingSubmit());
    }

    // ==================== AD-002 第七批新增（TimingSubmitApiService 注入端口化） ====================

    /** {@inheritDoc} 自定义 SQL 原样转发，未命中返回 null（与迁移前 PO==null 判断逐字等价）。 */
    @Override
    public InstTimingSubmit findByTaskId(String taskId) {
        return toDomain(instTimingSubmitMapper.selectByTaskId(taskId));
    }

    /**
     * {@inheritDoc} 全字段转 PO 后原样转交 MP insert；
     * ASSIGN_ID 生成的主键回写入参领域对象（迁移前调用方 insert 后读 getId() 组装响应）。
     */
    @Override
    public int insert(InstTimingSubmit row) {
        InstTimingSubmitPO po = toPO(row);
        int affected = instTimingSubmitMapper.insert(po);
        row.setId(po.getId());
        return affected;
    }

    /** {@inheritDoc} 两参原样转交自定义 SQL，影响行数不做加工。 */
    @Override
    public int updateStatus(Long id, Integer status) {
        return instTimingSubmitMapper.updateStatus(id, status);
    }

    /**
     * 领域模型转持久化对象（逐字段，禁反射/BeanUtils；字段集与 toDomain 互为镜像，
     * 含 updateTime/updateBy，不得漏映射）。
     */
    private static InstTimingSubmitPO toPO(InstTimingSubmit row) {
        InstTimingSubmitPO po = new InstTimingSubmitPO();
        po.setId(row.getId());
        po.setInstId(row.getInstId());
        po.setProcId(row.getProcId());
        po.setStepId(row.getStepId());
        po.setStepInstanceId(row.getStepInstanceId());
        po.setSubmitTime(row.getSubmitTime());
        po.setTaskId(row.getTaskId());
        po.setSubmitUser(row.getSubmitUser());
        po.setStatus(row.getStatus());
        po.setFormData(row.getFormData());
        po.setRemark(row.getRemark());
        po.setTenantId(row.getTenantId());
        po.setCreateBy(row.getCreateBy());
        po.setCreateTime(row.getCreateTime());
        po.setUpdateBy(row.getUpdateBy());
        po.setUpdateTime(row.getUpdateTime());
        po.setDelFlag(row.getDelFlag());
        return po;
    }

    /**
     * PO 列表转领域模型列表。
     */
    private List<InstTimingSubmit> toDomainList(List<InstTimingSubmitPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstTimingSubmitRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化对象转领域模型（逐字段，禁反射/BeanUtils）。
     */
    private static InstTimingSubmit toDomain(InstTimingSubmitPO po) {
        if (po == null) {
            return null;
        }
        return InstTimingSubmit.builder()
                .id(po.getId())
                .instId(po.getInstId())
                .procId(po.getProcId())
                .stepId(po.getStepId())
                .stepInstanceId(po.getStepInstanceId())
                .submitTime(po.getSubmitTime())
                .taskId(po.getTaskId())
                .submitUser(po.getSubmitUser())
                .status(po.getStatus())
                .formData(po.getFormData())
                .remark(po.getRemark())
                .tenantId(po.getTenantId())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }
}
