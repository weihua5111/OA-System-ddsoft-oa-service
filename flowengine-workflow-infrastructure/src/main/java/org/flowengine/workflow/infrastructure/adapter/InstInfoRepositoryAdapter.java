package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程实例信息仓储适配器（DDD Infrastructure 层）
 * 通过 InstInfoMapper 操作 fe_wf_inst_info 表
 *
 * @author 陈伟华
 * @date 2026-09-04
 * @update 2026-09-05 扩展业务字段查询方法实现
 */
@Component
@RequiredArgsConstructor
public class InstInfoRepositoryAdapter implements InstInfoRepository {

    private final InstInfoMapper instInfoMapper;

    @Override
    public Optional<InstInfo> findByInstId(String instId) {
        if (instId == null || instId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(toDomain(instInfoMapper.selectByInstId(instId)));
    }

    @Override
    public Optional<InstInfo> findByTaskid(String taskid) {
        if (taskid == null || taskid.isBlank()) {
            return Optional.empty();
        }
        InstInfoPO po = instInfoMapper.selectOne(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getTaskid, taskid)
                        .last("LIMIT 1")
        );
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<InstInfo> findByProcKey(String procKey) {
        if (procKey == null || procKey.isBlank()) {
            return List.of();
        }
        List<InstInfoPO> poList = instInfoMapper.selectList(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getProcKey, procKey)
        );
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<InstInfo> findByBusinessKey(String businessKey) {
        if (businessKey == null || businessKey.isBlank()) {
            return Optional.empty();
        }
        InstInfoPO po = instInfoMapper.selectOne(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getBusinessKey, businessKey)
                        .last("LIMIT 1")
        );
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<InstInfo> findByFormId(String formId) {
        if (formId == null || formId.isBlank()) {
            return List.of();
        }
        List<InstInfoPO> poList = instInfoMapper.selectList(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getFormId, formId)
        );
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public long countNotDeleted() {
        return instInfoMapper.selectCount(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getDeleteStatus, 0)
        );
    }

    @Override
    public List<Map<String, Object>> countActiveByStarterGroupedByCategory(String userId) {
        // 由于该方法关联 fe_wf_process_definition 表，属于复杂查询
        // 当前阶段暂不实现，返回空列表
        // 如需实现，需要在 InstInfoMapper 中添加相应的 SQL 查询
        return List.of();
    }

    /**
     * PO 转领域模型
     * 
     * 开发时间：2026-09-05
     * 作者：chenweihua
     * 更新：添加业务字段映射（urgency/businessType/businessKey/formId/frmVer/taskid）
     * 说明：将 InstInfoPO 转换为 InstInfo 领域模型，包含所有业务字段
     */
    private InstInfo toDomain(InstInfoPO po) {
        if (po == null) {
            return null;
        }
        return InstInfo.builder()
                .id(po.getId())
                .instId(po.getInstId())
                .name(po.getName())
                .sn(po.getSn())
                .starter(po.getStarter())
                .status(po.getStatus())
                .deleteStatus(po.getDeleteStatus())
                .delFlag(po.getDelFlag())
                .procId(po.getProcId())
                .procKey(po.getProcKey())
                .modelid(po.getModelid())
                .currentStepId(po.getCurrentStepId())
                .currentStepName(po.getCurrentStepName())
                .createTime(po.getCreateTime())
                .urgency(po.getUrgency())
                .businessType(po.getBusinessType())
                .businessKey(po.getBusinessKey())
                .formId(po.getFormId())
                .frmVer(po.getFrmVer())
                .taskid(po.getTaskid())
                .procDefinitionDbId(po.getProcDefinitionDbId())
                .snapshotStepSettings(po.getSnapshotStepSettings())
                .snapshotFormConfig(po.getSnapshotFormConfig())
                .snapshotButtonConfig(po.getSnapshotButtonConfig())
                .snapshotParticipantRules(po.getSnapshotParticipantRules())
                .snapshotTimingRules(po.getSnapshotTimingRules())
                .snapshotGuideConfig(po.getSnapshotGuideConfig())
                .bpmnXmlSnapshot(po.getBpmnXmlSnapshot())
                .snapshotHash(po.getSnapshotHash())
                .build();
    }
}
