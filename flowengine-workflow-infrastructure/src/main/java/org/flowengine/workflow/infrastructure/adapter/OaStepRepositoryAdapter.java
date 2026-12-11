package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.step.OaStep;
import org.flowengine.workflow.domain.repository.OaStepRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.OaStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OaStepPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * OA 步骤仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 {@link OaStepMapper} 操作 fe_wf_oa_step 表，
 * 只做 PO 与领域模型逐字段互转（手写，禁反射/BeanUtils），自定义 SQL 原样转发。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 */
@Component
@RequiredArgsConstructor
public class OaStepRepositoryAdapter implements OaStepRepository {

    private final OaStepMapper oaStepMapper;

    @Override
    public List<OaStep> selectByModelId(String modelid) {
        return toDomainList(oaStepMapper.selectByModelId(modelid));
    }

    @Override
    public OaStep selectById(Long id) {
        return toDomain(oaStepMapper.selectById(id));
    }

    @Override
    public int insertOaStep(String modelid, String stepid, String name, Integer ordnum, Integer vstepid) {
        return oaStepMapper.insertOaStep(modelid, stepid, name, ordnum, vstepid);
    }

    @Override
    public int updateOaStep(Long id, String modelid, String stepid, String name, Integer ordnum, Integer vstepid) {
        return oaStepMapper.updateOaStep(id, modelid, stepid, name, ordnum, vstepid);
    }

    @Override
    public int deleteById(Long id) {
        return oaStepMapper.deleteById(id);
    }

    private List<OaStep> toDomainList(List<OaStepPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(OaStepRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static OaStep toDomain(OaStepPO po) {
        if (po == null) {
            return null;
        }
        OaStep step = new OaStep();
        step.setId(po.getId());
        step.setModelid(po.getModelid());
        step.setStepid(po.getStepid());
        step.setName(po.getName());
        step.setOrdnum(po.getOrdnum());
        step.setVstepid(po.getVstepid());
        step.setDelFlag(po.getDelFlag());
        step.setCreateTime(po.getCreateTime());
        step.setUpdateTime(po.getUpdateTime());
        return step;
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 物理删除自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deletePhysicallyByModelId(String modelId) {
        return oaStepMapper.deletePhysicallyByModelId(modelId);
    }
}
