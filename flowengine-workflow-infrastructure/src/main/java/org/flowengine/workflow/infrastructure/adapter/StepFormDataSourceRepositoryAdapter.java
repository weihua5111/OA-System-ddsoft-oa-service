package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.form.StepFormDataSource;
import org.flowengine.workflow.domain.repository.StepFormDataSourceRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepFormDataSourceMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepFormDataSourcePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 步骤表单数据源仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 {@link StepFormDataSourceMapper} 操作 fe_wf_step_form_datasource 表，
 * 只做 PO 与领域模型逐字段互转（手写，禁反射/BeanUtils），自定义 SQL 原样转发。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class StepFormDataSourceRepositoryAdapter implements StepFormDataSourceRepository {

    private final StepFormDataSourceMapper dataSourceMapper;

    @Override
    public List<StepFormDataSource> selectByDataSourceId(String dataSourceId) {
        return toDomainList(dataSourceMapper.selectByDataSourceId(dataSourceId));
    }

    @Override
    public List<StepFormDataSource> selectByStepId(String stepId) {
        return toDomainList(dataSourceMapper.selectByStepId(stepId));
    }

    @Override
    public List<StepFormDataSource> selectByProcId(String procId) {
        return toDomainList(dataSourceMapper.selectByProcId(procId));
    }

    @Override
    public int insertDataSource(StepFormDataSource dataSource) {
        return dataSourceMapper.insertDataSource(toPO(dataSource));
    }

    @Override
    public int updateDataSource(StepFormDataSource dataSource) {
        return dataSourceMapper.updateDataSource(toPO(dataSource));
    }

    @Override
    public int deleteByDataSourceId(String dataSourceId) {
        return dataSourceMapper.deleteByDataSourceId(dataSourceId);
    }

    private List<StepFormDataSource> toDomainList(List<StepFormDataSourcePO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(StepFormDataSourceRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static StepFormDataSource toDomain(StepFormDataSourcePO po) {
        if (po == null) {
            return null;
        }
        StepFormDataSource dataSource = new StepFormDataSource();
        dataSource.setId(po.getId());
        dataSource.setDataSourceId(po.getDataSourceId());
        dataSource.setStepId(po.getStepId());
        dataSource.setProcId(po.getProcId());
        dataSource.setName(po.getName());
        dataSource.setSourceType(po.getSourceType());
        dataSource.setSourceValue(po.getSourceValue());
        dataSource.setSourceConfig(po.getSourceConfig());
        dataSource.setMultiple(po.getMultiple());
        dataSource.setRequired(po.getRequired());
        dataSource.setCreateTime(po.getCreateTime());
        dataSource.setDelFlag(po.getDelFlag());
        return dataSource;
    }

    private static StepFormDataSourcePO toPO(StepFormDataSource dataSource) {
        if (dataSource == null) {
            return null;
        }
        StepFormDataSourcePO po = new StepFormDataSourcePO();
        po.setId(dataSource.getId());
        po.setDataSourceId(dataSource.getDataSourceId());
        po.setStepId(dataSource.getStepId());
        po.setProcId(dataSource.getProcId());
        po.setName(dataSource.getName());
        po.setSourceType(dataSource.getSourceType());
        po.setSourceValue(dataSource.getSourceValue());
        po.setSourceConfig(dataSource.getSourceConfig());
        po.setMultiple(dataSource.getMultiple());
        po.setRequired(dataSource.getRequired());
        po.setCreateTime(dataSource.getCreateTime());
        po.setDelFlag(dataSource.getDelFlag());
        return po;
    }
}
