package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ProcessAuthority;

import java.util.List;
import java.util.Map;

/**
 * 流程权限仓储接口（DDD 端口）
 * 封装 fe_wf_process_authority 表查询操作
 *
 */
public interface ProcessAuthorityRepository {

    /**
     * 按 model_key（或 model.id 字符串）查询所有权限规则
     */
    List<ProcessAuthority> findByModelKey(String modelKeyOrModelId);

    // ==================== 应用服务查询/写入（AuthorityApplicationService / ProcessAuthorityService 切入）====================

    /**
     * 按流程ID查询所有权限规则
     */
    List<ProcessAuthority> findByFlowId(String flowId);

    /**
     * 按流程ID + 权限类型查询权限规则
     */
    List<ProcessAuthority> findByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 按流程ID + 权限类型查询用户权限（user_id 非空）
     */
    List<ProcessAuthority> findUserByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 按流程ID + 权限类型查询部门权限（dept_id 非空）
     */
    List<ProcessAuthority> findDeptByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 按流程ID + 权限类型查询岗位权限（post_id 非空）
     */
    List<ProcessAuthority> findPostByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 按流程ID + 权限类型查询角色权限（role_id 非空）
     */
    List<ProcessAuthority> findRoleByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 按步骤ID + 权限类型查询权限规则
     */
    List<ProcessAuthority> findByStepIdAndType(String stepId, Integer authorityType);

    /**
     * 批量取回该流程该权限类型下已存在的用户主键（保存前去重）
     */
    List<String> findUserIdsByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 批量取回该流程该权限类型下已存在的部门主键（保存前去重）
     */
    List<String> findDeptIdsByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 批量取回该流程该权限类型下已存在的岗位主键（保存前去重）
     */
    List<String> findPostIdsByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 批量取回该流程该权限类型下已存在的角色主键（保存前去重）
     */
    List<String> findRoleIdsByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 验证权限：按登录名/部门统计命中数（含超级管理员类型 4）
     */
    List<Map<String, Long>> countAuthorityByLoginNameAndDeptId(String flowId, String loginName, String deptId, Integer authorityType);

    /**
     * 验证超级管理员权限：按登录名/部门统计命中数（权限类型 4）
     */
    List<Map<String, Long>> countAdminAuthorityByLoginNameAndDeptId(String flowId, String loginName, String deptId);

    /**
     * 新增单条权限
     */
    int insert(ProcessAuthority authority);

    /**
     * 批量新增权限
     */
    int batchInsert(List<ProcessAuthority> authorities);

    /**
     * 按权限ID逻辑删除
     */
    int deleteByAuthorityId(String authorityId);

    /**
     * 按流程ID + 权限类型逻辑删除
     */
    int deleteByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 按流程ID + 权限类型逻辑删除用户权限（仅 user_id 非空）
     */
    int deleteUserByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 按流程ID + 权限类型逻辑删除部门权限（仅 dept_id 非空）
     */
    int deleteDeptByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 按流程ID + 权限类型逻辑删除岗位权限（仅 post_id 非空）
     */
    int deletePostByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 按流程ID + 权限类型逻辑删除角色权限（仅 role_id 非空）
     */
    int deleteRoleByFlowIdAndType(String flowId, Integer authorityType);

    /**
     * 按流程ID + 用户ID + 权限类型逻辑删除
     */
    int deleteByFlowIdAndUserIdAndType(String flowId, String userId, Integer authorityType);

    /**
     * 按流程ID + 部门ID + 权限类型逻辑删除
     */
    int deleteByFlowIdAndDeptIdAndType(String flowId, String deptId, Integer authorityType);

    /**
     * 按流程ID + 岗位ID + 权限类型逻辑删除
     */
    int deleteByFlowIdAndPostIdAndType(String flowId, String postId, Integer authorityType);

    /**
     * 按流程ID + 角色ID + 权限类型逻辑删除
     */
    int deleteByFlowIdAndRoleIdAndType(String flowId, String roleId, Integer authorityType);

    /**
     * 逻辑删除指定流程的所有用户权限（user_id 非空）
     */
    int deleteByFlowIdAndUserNotNull(String flowId);

    /**
     * 逻辑删除指定流程的所有部门权限（dept_id 非空）
     */
    int deleteByFlowIdAndDeptNotNull(String flowId);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按 flowId（=modelKey）物理删除全部流程权限行（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code processAuthorityMapper.deletePhysicallyByFlowId} 直连。
     */
    int deletePhysicallyByFlowId(String flowId);
}
