package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstRelatedData;
import org.flowengine.workflow.domain.repository.InstRelatedDataRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstRelatedDataMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstRelatedDataPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程实例相关数据仓储适配器实现
 * <p>
 * 通过 {@link InstRelatedDataMapper} 操作 fe_wf_inst_related_data 表，只做 PO 与领域模型逐字段互转，
 * SQL 条件一字不加不减。
 *
 */
@Component
@RequiredArgsConstructor
public class InstRelatedDataRepositoryAdapter implements InstRelatedDataRepository {

    private final InstRelatedDataMapper instRelatedDataMapper;

    @Override
    public int save(InstRelatedData data) {
        return instRelatedDataMapper.saveInstRelatedData(toPO(data));
    }

    @Override
    public List<InstRelatedData> findByInstIdAndStepId(String instId, String stepId) {
        return toDomainList(instRelatedDataMapper.getInstRelatedDataList(instId, stepId));
    }

    @Override
    public InstRelatedData findById(String id) {
        return toDomain(instRelatedDataMapper.getInstRelatedDataOne(id));
    }

    @Override
    public int deleteByInstIdAndStepId(String instId, String stepId) {
        return instRelatedDataMapper.deleteInstRelatedData(instId, stepId);
    }

    @Override
    public int deleteById(String id) {
        return instRelatedDataMapper.deleteInstRelatedDataById(id);
    }

    /**
     * PO 列表转领域模型列表。
     */
    private List<InstRelatedData> toDomainList(List<InstRelatedDataPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化模型转领域模型（逐字段手写，禁反射/BeanUtils）。
     */
    private InstRelatedData toDomain(InstRelatedDataPO po) {
        if (po == null) {
            return null;
        }
        return InstRelatedData.builder()
                .id(po.getId())
                .instId(po.getInstId())
                .stepId(po.getStepId())
                .dateId(po.getDateId())
                .loginName(po.getLoginName())
                .userName(po.getUserName())
                .moduleName(po.getModuleName())
                .dataContent(po.getDataContent())
                .createTime(po.getCreateTime())
                .sortNo(po.getSortNo())
                .isDelete(po.getIsDelete())
                .build();
    }

    /**
     * 领域模型转持久化模型（逐字段手写，禁反射/BeanUtils）。
     */
    private InstRelatedDataPO toPO(InstRelatedData data) {
        if (data == null) {
            return null;
        }
        InstRelatedDataPO po = new InstRelatedDataPO();
        po.setId(data.getId());
        po.setInstId(data.getInstId());
        po.setStepId(data.getStepId());
        po.setDateId(data.getDateId());
        po.setLoginName(data.getLoginName());
        po.setUserName(data.getUserName());
        po.setModuleName(data.getModuleName());
        po.setDataContent(data.getDataContent());
        po.setCreateTime(data.getCreateTime());
        po.setSortNo(data.getSortNo());
        po.setIsDelete(data.getIsDelete());
        return po;
    }

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return instRelatedDataMapper.deleteByInstId(instId);
    }
}
