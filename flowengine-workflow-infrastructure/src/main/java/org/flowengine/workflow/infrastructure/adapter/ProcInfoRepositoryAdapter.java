package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.springframework.stereotype.Component;

/**
 * 流程定义信息仓储适配器（DDD Infrastructure 层）
 * <p>
 * 将领域模型 ProcInfo 与持久化对象 ProcInfoPO 互转，
 * 通过 ProcInfoMapper 操作 fe_wf_proc_info 表。
 *
 * @author weihua
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class ProcInfoRepositoryAdapter implements ProcInfoRepository {

    private final ProcInfoMapper procInfoMapper;

    @Override
    public int insert(ProcInfo procInfo) {
        return procInfoMapper.insert(toPO(procInfo));
    }

    @Override
    public int clearLatest(String modelKey) {
        return procInfoMapper.clearLatest(modelKey);
    }

    @Override
    public int logicDeleteByModelKey(String modelKey) {
        return procInfoMapper.logicDeleteByModelKey(modelKey);
    }

    @Override
    public int restoreByModelKey(String modelKey) {
        return procInfoMapper.restoreByModelKey(modelKey);
    }

    @Override
    public int deleteByModelKey(String modelKey) {
        return procInfoMapper.deleteByModelKey(modelKey);
    }

    /**
     * 领域模型转持久化对象
     */
    private static ProcInfoPO toPO(ProcInfo domain) {
        if (domain == null) {
            return null;
        }
        ProcInfoPO po = new ProcInfoPO();
        po.setId(domain.getId());
        po.setProcId(domain.getProcId());
        po.setProcKey(domain.getProcKey());
        po.setVersion(domain.getVersion());
        po.setProcVersion(domain.getProcVersion());
        po.setName(domain.getName());
        po.setCateid(domain.getCateid());
        po.setModelid(domain.getModelid());
        po.setDeployid(domain.getDeployid());
        po.setStepid(domain.getStepid());
        po.setFormid(domain.getFormid());
        po.setFrmver(domain.getFrmver());
        po.setCreator(domain.getCreator());
        po.setCreatime(domain.getCreatime());
        po.setDescription(domain.getDescription());
        po.setLatest(domain.getLatest());
        po.setStatus(domain.getStatus());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }
}
