package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.Model;
import org.flowengine.workflow.domain.repository.ModelRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ModelPO;
import org.springframework.stereotype.Component;

/**
 * {@link ModelRepository} 的 infrastructure 实现（AD-002 第九批，薄委托）。
 *
 * <p>走历史 {@link ModelMapper}（fe_wf_model 18 列集），与
 * WorkflowModelRepositoryAdapter（WorkflowModelMapper 52 列集）刻意分立：
 * 同表两套 Mapper 列集不同源，第八批「同名第二数据源不合并」先例口径。
 * selectByModelId 的 String 入参原样转交 Object 重载，XML choose 路由行为不变；
 * PO 与领域模型逐字段手写互转（18 字段，禁反射/BeanUtils）。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 */
@Component
@RequiredArgsConstructor
public class ModelRepositoryAdapter implements ModelRepository {

    private final ModelMapper modelMapper;

    @Override
    public Model selectByModelId(String modelId) {
        return toDomain(modelMapper.selectByModelId(modelId));
    }

    @Override
    public int updateById(Model model) {
        return modelMapper.updateById(toPo(model));
    }

    @Override
    public String selectModelKeyById(long id) {
        return modelMapper.selectModelKeyById(id);
    }

    @Override
    public Long selectPreferredIdByModelKey(String modelKey) {
        return modelMapper.selectPreferredIdByModelKey(modelKey);
    }

    @Override
    public Integer selectExternalUseByModelRef(String modelRef) {
        return modelMapper.selectExternalUseByModelRef(modelRef);
    }

    /** PO → 领域模型全 18 字段拷贝（与 ModelPO 持久化字段集一一对应）。 */
    private static Model toDomain(ModelPO po) {
        if (po == null) {
            return null;
        }
        Model model = new Model();
        model.setId(po.getId());
        model.setModelKey(po.getModelKey());
        model.setName(po.getName());
        model.setVersion(po.getVersion());
        model.setCategoryId(po.getCategoryId());
        model.setDescription(po.getDescription());
        model.setAutoBeginNumber(po.getAutoBeginNumber());
        model.setAutoNumberLength(po.getAutoNumberLength());
        model.setWorkNameExpression(po.getWorkNameExpression());
        model.setMaxNumber(po.getMaxNumber());
        model.setCreator(po.getCreator());
        model.setCreatime(po.getCreatime());
        model.setModelEditorJson(po.getModelEditorJson());
        model.setBpmnXml(po.getBpmnXml());
        model.setSvgXml(po.getSvgXml());
        model.setFormJson(po.getFormJson());
        model.setStatus(po.getStatus());
        model.setDelFlag(po.getDelFlag());
        return model;
    }

    /** 领域模型 → PO 全 18 字段拷贝（与 toDomain 对称）。 */
    private static ModelPO toPo(Model model) {
        if (model == null) {
            return null;
        }
        ModelPO po = new ModelPO();
        po.setId(model.getId());
        po.setModelKey(model.getModelKey());
        po.setName(model.getName());
        po.setVersion(model.getVersion());
        po.setCategoryId(model.getCategoryId());
        po.setDescription(model.getDescription());
        po.setAutoBeginNumber(model.getAutoBeginNumber());
        po.setAutoNumberLength(model.getAutoNumberLength());
        po.setWorkNameExpression(model.getWorkNameExpression());
        po.setMaxNumber(model.getMaxNumber());
        po.setCreator(model.getCreator());
        po.setCreatime(model.getCreatime());
        po.setModelEditorJson(model.getModelEditorJson());
        po.setBpmnXml(model.getBpmnXml());
        po.setSvgXml(model.getSvgXml());
        po.setFormJson(model.getFormJson());
        po.setStatus(model.getStatus());
        po.setDelFlag(model.getDelFlag());
        return po;
    }
}