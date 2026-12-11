package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcessAuthority;
import org.flowengine.workflow.domain.repository.ProcessAuthorityRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessAuthorityMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessAuthorityPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 流程权限仓储适配器
 * 通过 ProcessAuthorityMapper 操作 fe_wf_process_authority 表
 *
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

    // ==================== 应用服务查询/写入（AuthorityApplicationService / ProcessAuthorityService 切入）====================

    @Override
    public List<ProcessAuthority> findByFlowId(String flowId) {
        return toDomainList(processAuthorityMapper.selectByFlowId(flowId));
    }

    @Override
    public List<ProcessAuthority> findByFlowIdAndType(String flowId, Integer authorityType) {
        return toDomainList(processAuthorityMapper.selectByFlowIdAndType(flowId, authorityType));
    }

    @Override
    public List<ProcessAuthority> findUserByFlowIdAndType(String flowId, Integer authorityType) {
        return toDomainList(processAuthorityMapper.selectUserByFlowIdAndType(flowId, authorityType));
    }

    @Override
    public List<ProcessAuthority> findDeptByFlowIdAndType(String flowId, Integer authorityType) {
        return toDomainList(processAuthorityMapper.selectDeptByFlowIdAndType(flowId, authorityType));
    }

    @Override
    public List<ProcessAuthority> findPostByFlowIdAndType(String flowId, Integer authorityType) {
        return toDomainList(processAuthorityMapper.selectPostByFlowIdAndType(flowId, authorityType));
    }

    @Override
    public List<ProcessAuthority> findRoleByFlowIdAndType(String flowId, Integer authorityType) {
        return toDomainList(processAuthorityMapper.selectRoleByFlowIdAndType(flowId, authorityType));
    }

    @Override
    public List<ProcessAuthority> findByStepIdAndType(String stepId, Integer authorityType) {
        return toDomainList(processAuthorityMapper.selectByStepIdAndType(stepId, authorityType));
    }

    @Override
    public List<String> findUserIdsByFlowIdAndType(String flowId, Integer authorityType) {
        return processAuthorityMapper.selectUserIdsByFlowIdAndType(flowId, authorityType);
    }

    @Override
    public List<String> findDeptIdsByFlowIdAndType(String flowId, Integer authorityType) {
        return processAuthorityMapper.selectDeptIdsByFlowIdAndType(flowId, authorityType);
    }

    @Override
    public List<String> findPostIdsByFlowIdAndType(String flowId, Integer authorityType) {
        return processAuthorityMapper.selectPostIdsByFlowIdAndType(flowId, authorityType);
    }

    @Override
    public List<String> findRoleIdsByFlowIdAndType(String flowId, Integer authorityType) {
        return processAuthorityMapper.selectRoleIdsByFlowIdAndType(flowId, authorityType);
    }

    @Override
    public List<Map<String, Long>> countAuthorityByLoginNameAndDeptId(String flowId, String loginName, String deptId, Integer authorityType) {
        return processAuthorityMapper.getProcessAuthority(flowId, loginName, deptId, authorityType);
    }

    @Override
    public List<Map<String, Long>> countAdminAuthorityByLoginNameAndDeptId(String flowId, String loginName, String deptId) {
        return processAuthorityMapper.getProcessAdminAuthority(flowId, loginName, deptId);
    }

    @Override
    public int insert(ProcessAuthority authority) {
        return processAuthorityMapper.insert(toPO(authority));
    }

    @Override
    public int batchInsert(List<ProcessAuthority> authorities) {
        if (authorities == null || authorities.isEmpty()) {
            return 0;
        }
        List<ProcessAuthorityPO> poList = authorities.stream()
                .map(this::toPO)
                .collect(Collectors.toList());
        return processAuthorityMapper.batchInsert(poList);
    }

    @Override
    public int deleteByAuthorityId(String authorityId) {
        return processAuthorityMapper.deleteByAuthorityId(authorityId);
    }

    @Override
    public int deleteByFlowIdAndType(String flowId, Integer authorityType) {
        return processAuthorityMapper.deleteByFlowIdAndType(flowId, authorityType);
    }

    @Override
    public int deleteUserByFlowIdAndType(String flowId, Integer authorityType) {
        return processAuthorityMapper.deleteUserByFlowIdAndType(flowId, authorityType);
    }

    @Override
    public int deleteDeptByFlowIdAndType(String flowId, Integer authorityType) {
        return processAuthorityMapper.deleteDeptByFlowIdAndType(flowId, authorityType);
    }

    @Override
    public int deletePostByFlowIdAndType(String flowId, Integer authorityType) {
        return processAuthorityMapper.deletePostByFlowIdAndType(flowId, authorityType);
    }

    @Override
    public int deleteRoleByFlowIdAndType(String flowId, Integer authorityType) {
        return processAuthorityMapper.deleteRoleByFlowIdAndType(flowId, authorityType);
    }

    @Override
    public int deleteByFlowIdAndUserIdAndType(String flowId, String userId, Integer authorityType) {
        return processAuthorityMapper.deleteByFlowIdAndUserIdAndType(flowId, userId, authorityType);
    }

    @Override
    public int deleteByFlowIdAndDeptIdAndType(String flowId, String deptId, Integer authorityType) {
        return processAuthorityMapper.deleteByFlowIdAndDeptIdAndType(flowId, deptId, authorityType);
    }

    @Override
    public int deleteByFlowIdAndPostIdAndType(String flowId, String postId, Integer authorityType) {
        return processAuthorityMapper.deleteByFlowIdAndPostIdAndType(flowId, postId, authorityType);
    }

    @Override
    public int deleteByFlowIdAndRoleIdAndType(String flowId, String roleId, Integer authorityType) {
        return processAuthorityMapper.deleteByFlowIdAndRoleIdAndType(flowId, roleId, authorityType);
    }

    @Override
    public int deleteByFlowIdAndUserNotNull(String flowId) {
        return processAuthorityMapper.deleteByFlowIdAndUserNotNull(flowId);
    }

    @Override
    public int deleteByFlowIdAndDeptNotNull(String flowId) {
        return processAuthorityMapper.deleteByFlowIdAndDeptNotNull(flowId);
    }

    /**
     * 领域模型列表转 PO 列表后批量转换的复用出口
     */
    private List<ProcessAuthority> toDomainList(List<ProcessAuthorityPO> list) {
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    /**
     * 领域模型转 PO
     */
    private ProcessAuthorityPO toPO(ProcessAuthority authority) {
        if (authority == null) {
            return null;
        }
        ProcessAuthorityPO po = new ProcessAuthorityPO();
        po.setId(authority.getId());
        po.setAuthorityId(authority.getAuthorityId());
        po.setFlowId(authority.getFlowId());
        po.setStepId(authority.getStepId());
        po.setAuthorityType(authority.getAuthorityType());
        po.setUserId(authority.getUserId());
        po.setUserName(authority.getUserName());
        po.setUserLoginName(authority.getUserLoginName());
        po.setDeptId(authority.getDeptId());
        po.setDeptName(authority.getDeptName());
        po.setPostId(authority.getPostId());
        po.setPostName(authority.getPostName());
        po.setRoleId(authority.getRoleId());
        po.setRoleName(authority.getRoleName());
        po.setExpression(authority.getExpression());
        po.setCreateTime(authority.getCreateTime());
        po.setDelFlag(authority.getDelFlag());
        return po;
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 物理删除自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deletePhysicallyByFlowId(String flowId) {
        return processAuthorityMapper.deletePhysicallyByFlowId(flowId);
    }
}
