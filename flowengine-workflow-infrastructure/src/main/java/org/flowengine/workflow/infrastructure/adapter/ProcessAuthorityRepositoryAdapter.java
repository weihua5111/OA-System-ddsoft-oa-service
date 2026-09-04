package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcessAuthority;
import org.flowengine.workflow.domain.repository.ProcessAuthorityRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessAuthorityMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessAuthorityPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程权限仓储适配器
 * 通过 ProcessAuthorityMapper 操作 fe_wf_process_authority 表
 *
 * @author weihua
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class ProcessAuthorityRepositoryAdapter implements ProcessAuthorityRepository {

    private final ProcessAuthorityMapper processAuthorityMapper;

    @Override
    public List<ProcessAuthority> findByModelKey(String modelKeyOrModelId) {
        if (modelKeyOrModelId == null || modelKeyOrModelId.isBlank()) {
            return List.of();
        }
        List<ProcessAuthorityPO> list = processAuthorityMapper.selectByModelKey(modelKeyOrModelId);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    /**
     * PO 转领域模型
     */
    private ProcessAuthority toDomain(ProcessAuthorityPO po) {
        if (po == null) {
            return null;
        }
        return ProcessAuthority.builder()
                .id(po.getId())
                .authorityId(po.getAuthorityId())
                .flowId(po.getFlowId())
                .stepId(po.getStepId())
                .authorityType(po.getAuthorityType())
                .userId(po.getUserId())
                .userName(po.getUserName())
                .userLoginName(po.getUserLoginName())
                .deptId(po.getDeptId())
                .deptName(po.getDeptName())
                .postId(po.getPostId())
                .postName(po.getPostName())
                .roleId(po.getRoleId())
                .roleName(po.getRoleName())
                .expression(po.getExpression())
                .createTime(po.getCreateTime())
                .delFlag(po.getDelFlag())
                .build();
    }
}
