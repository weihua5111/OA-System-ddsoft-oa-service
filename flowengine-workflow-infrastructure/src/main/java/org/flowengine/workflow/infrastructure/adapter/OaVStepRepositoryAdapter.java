package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.step.OaVStep;
import org.flowengine.workflow.domain.repository.OaVStepRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.OaVStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OaVStepPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * OA 虚拟步骤仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 {@link OaVStepMapper} 操作 fe_wf_oa_vstep 表，
 * 只做 PO 与领域模型逐字段互转（手写，禁反射/BeanUtils），自定义 SQL 原样转发。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 */
@Component
@RequiredArgsConstructor
public class OaVStepRepositoryAdapter implements OaVStepRepository {

    private final OaVStepMapper oaVStepMapper;

    @Override
    public List<OaVStep> selectByModelId(String modelid) {
        return toDomainList(oaVStepMapper.selectByModelId(modelid));
    }

    @Override
    public OaVStep selectById(Long id) {
        return toDomain(oaVStepMapper.selectById(id));
    }

    @Override
    public int insertOaVStep(String modelid, String stepid, Integer vstepid, String vstepname, String type,
                             String conditionExpr, String assignType, String assignValue, String stepConfig) {
        return oaVStepMapper.insertOaVStep(modelid, stepid, vstepid, vstepname, type,
                conditionExpr, assignType, assignValue, stepConfig);
    }

    @Override
    public int updateOaVStep(Long id, String vstepname, String type, String conditionExpr,
                             String assignType, String assignValue, String stepConfig) {
        return oaVStepMapper.updateOaVStep(id, vstepname, type, conditionExpr, assignType, assignValue, stepConfig);
    }

    @Override
    public int updateById(OaVStep step) {
        OaVStepPO po = new OaVStepPO();
        po.setId(step.getId());
        po.setModelid(step.getModelid());
        po.setStepid(step.getStepid());
        po.setVstepid(step.getVstepid());
        po.setVstepname(step.getVstepname());
        po.setType(step.getType());
        po.setConditionExpr(step.getConditionExpr());
        po.setAssignType(step.getAssignType());
        po.setAssignValue(step.getAssignValue());
        po.setStepConfig(step.getStepConfig());
        po.setDelFlag(step.getDelFlag());
        po.setCreateTime(step.getCreateTime());
        po.setUpdateTime(step.getUpdateTime());
        return oaVStepMapper.updateById(po);
    }

    @Override
    public int deleteByVStepId(Integer vstepid) {
        return oaVStepMapper.deleteByVStepId(vstepid);
    }

    private List<OaVStep> toDomainList(List<OaVStepPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(OaVStepRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static OaVStep toDomain(OaVStepPO po) {
        if (po == null) {
            return null;
        }
        OaVStep step = new OaVStep();
        step.setId(po.getId());
        step.setModelid(po.getModelid());
        step.setStepid(po.getStepid());
        step.setVstepid(po.getVstepid());
        step.setVstepname(po.getVstepname());
        step.setType(po.getType());
        step.setConditionExpr(po.getConditionExpr());
        step.setAssignType(po.getAssignType());
        step.setAssignValue(po.getAssignValue());
        step.setStepConfig(po.getStepConfig());
        step.setDelFlag(po.getDelFlag());
        step.setCreateTime(po.getCreateTime());
        step.setUpdateTime(po.getUpdateTime());
        return step;
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByModelId(String modelId) {
        return oaVStepMapper.deleteByModelId(modelId);
    }

    // ==================== AD-002 第九批新增（StepConfig 注入端口化，薄委托） ====================

    /** {@inheritDoc} XML 自定义 SQL 原样转交（按主键删），影响行数不做加工。 */
    @Override
    public int deleteById(Long id) {
        return oaVStepMapper.deleteById(id);
    }
}
