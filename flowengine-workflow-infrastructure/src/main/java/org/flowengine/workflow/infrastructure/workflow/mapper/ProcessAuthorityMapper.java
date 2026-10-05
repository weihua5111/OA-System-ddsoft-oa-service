package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessAuthorityPO;
import java.util.List;
import java.util.Map;

/**
 * 流程权限Mapper
 */
@Mapper
public interface ProcessAuthorityMapper extends BaseMapper<ProcessAuthorityPO> {

    ProcessAuthorityPO selectByAuthorityId(@Param("authorityId") String authorityId);

    List<ProcessAuthorityPO> selectByFlowId(@Param("flowId") String flowId);

    List<ProcessAuthorityPO> selectByFlowIdAndType(@Param("flowId") String flowId, @Param("authorityType") Integer authorityType);

    /**
     * 查询用户权限（user_id IS NOT NULL）
     */
    List<ProcessAuthorityPO> selectUserByFlowIdAndType(@Param("flowId") String flowId, @Param("authorityType") Integer authorityType);

    /**
     * 查询部门权限（dept_id IS NOT NULL）
     */
    List<ProcessAuthorityPO> selectDeptByFlowIdAndType(@Param("flowId") String flowId, @Param("authorityType") Integer authorityType);

    /**
     * 查询岗位权限（post_id IS NOT NULL）
     */
    List<ProcessAuthorityPO> selectPostByFlowIdAndType(@Param("flowId") String flowId, @Param("authorityType") Integer authorityType);

    /**
     * 查询角色权限（role_id IS NOT NULL）
     */
    List<ProcessAuthorityPO> selectRoleByFlowIdAndType(@Param("flowId") String flowId, @Param("authorityType") Integer authorityType);

    List<ProcessAuthorityPO> selectByStepId(@Param("stepId") String stepId);

    List<ProcessAuthorityPO> selectByStepIdAndType(@Param("stepId") String stepId, @Param("authorityType") Integer authorityType);

    List<ProcessAuthorityPO> selectByUserId(@Param("userId") String userId);

    int deleteByAuthorityId(@Param("authorityId") String authorityId);

    int deleteByFlowIdAndUserNotNull(@Param("flowId") String flowId);

    int deleteByFlowIdAndDeptNotNull(@Param("flowId") String flowId);

    int batchInsert(@Param("list") List<ProcessAuthorityPO> list);

    /**
     * 统计指定流程、用户、权限类型的权限数量（去重检查）
     */
    Integer countByFlowIdAndUserId(@Param("flowId") String flowId,
                                   @Param("userId") String userId,
                                   @Param("authorityType") Integer authorityType);

    /**
     * 统计指定流程、部门、权限类型的权限数量（去重检查）
     */
    Integer countByFlowIdAndDeptId(@Param("flowId") String flowId,
                                  @Param("deptId") String deptId,
                                  @Param("authorityType") Integer authorityType);

    /**
     * 统计指定流程、岗位、权限类型的权限数量（去重检查）
     */
    Integer countByFlowIdAndPostId(@Param("flowId") String flowId,
                                   @Param("postId") String postId,
                                   @Param("authorityType") Integer authorityType);

    /**
     * 统计指定流程、角色、权限类型的权限数量（去重检查）
     */
    Integer countByFlowIdAndRoleId(@Param("flowId") String flowId,
                                   @Param("roleId") String roleId,
                                   @Param("authorityType") Integer authorityType);

    /**
     * 批量去重：一次取回该流程该权限类型下已存在的业务主键。
     * 权限保存原本对每条 dataList 逐次 COUNT，这里换成一次查询后在内存判重；
     * 过滤条件与对应的 countByFlowIdAndXxx 完全一致（同一流程、同一权限类型、未删除、目标字段非空）。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    List<String> selectUserIdsByFlowIdAndType(@Param("flowId") String flowId, @Param("authorityType") Integer authorityType);

    List<String> selectDeptIdsByFlowIdAndType(@Param("flowId") String flowId, @Param("authorityType") Integer authorityType);

    List<String> selectPostIdsByFlowIdAndType(@Param("flowId") String flowId, @Param("authorityType") Integer authorityType);

    List<String> selectRoleIdsByFlowIdAndType(@Param("flowId") String flowId, @Param("authorityType") Integer authorityType);

    /**
     * 删除指定流程、用户、权限类型的权限
     */
    int deleteByFlowIdAndUserIdAndType(@Param("flowId") String flowId,
                                       @Param("userId") String userId,
                                       @Param("authorityType") Integer authorityType);

    /**
     * 删除指定流程、部门、权限类型的权限
     */
    int deleteByFlowIdAndDeptIdAndType(@Param("flowId") String flowId,
                                       @Param("deptId") String deptId,
                                       @Param("authorityType") Integer authorityType);

    /**
     * 删除指定流程、岗位、权限类型的权限
     */
    int deleteByFlowIdAndPostIdAndType(@Param("flowId") String flowId,
                                       @Param("postId") String postId,
                                       @Param("authorityType") Integer authorityType);

    /**
     * 删除指定流程、角色、权限类型的权限
     */
    int deleteByFlowIdAndRoleIdAndType(@Param("flowId") String flowId,
                                       @Param("roleId") String roleId,
                                       @Param("authorityType") Integer authorityType);

    /**
     * 删除指定流程、权限类型的所有权限
     */
    int deleteByFlowIdAndType(@Param("flowId") String flowId,
                              @Param("authorityType") Integer authorityType);

    /**
     * 删除指定流程、权限类型的用户权限（仅 user_id 非空）
     */
    int deleteUserByFlowIdAndType(@Param("flowId") String flowId,
                                  @Param("authorityType") Integer authorityType);

    /**
     * 删除指定流程、权限类型的部门权限（仅 dept_id 非空）
     */
    int deleteDeptByFlowIdAndType(@Param("flowId") String flowId,
                                  @Param("authorityType") Integer authorityType);

    /**
     * 删除指定流程、权限类型的岗位权限（仅 post_id 非空）
     */
    int deletePostByFlowIdAndType(@Param("flowId") String flowId,
                                  @Param("authorityType") Integer authorityType);

    /**
     * 删除指定流程、权限类型的角色权限（仅 role_id 非空）
     */
    int deleteRoleByFlowIdAndType(@Param("flowId") String flowId,
                                  @Param("authorityType") Integer authorityType);

    /**
     * 验证权限（对齐jiusysgetProcessAuthority）
     */
    List<Map<String, Long>> getProcessAuthority(@Param("flowId") String flowId,
                                                @Param("loginName") String loginName,
                                                @Param("deptId") String deptId,
                                                @Param("authorityType") Integer authorityType);

    /**
     * 验证超级管理员权限（对齐jiusysgetProcessAdminAuthority）
     */
    List<Map<String, Long>> getProcessAdminAuthority(@Param("flowId") String flowId,
                                                     @Param("loginName") String loginName,
                                                     @Param("deptId") String deptId);

    /**
     * 物理删除：根据 flowId（= fe_wf_model.id）删除所有权限记录（用于彻底删除级联清理）
     * 具体实现在 ProcessAuthorityMapper.xml
     */
    int deletePhysicallyByFlowId(@Param("flowId") String flowId);

    // ==================== 20260724 新增（ADR-0010 流程定义版本化快照）====================

    /**
     * 按 model_key（= fe_wf_model.model_key，对应 flowId 的另一种用法）查询所有权限规则。
     * <p>注意：本项目中 flowId 实际语义是 fe_wf_model.id，但发布快照需要按 model_key 反查。
     *      兼容两种语义（按 model.id 或 model_key）—— 调用方需自行确保语义一致。
     *
     * @param modelKeyOrModelId 流程模型 key 或 model.id（字符串形式）
     * @return 该流程下所有权限规则
     */
    @Select("SELECT * FROM fe_wf_process_authority " +
            "WHERE flow_id = #{modelKeyOrModelId} " +
            "  AND del_flag = 0 " +
            "ORDER BY authority_type, authority_id")
    java.util.List<org.flowengine.workflow.infrastructure.workflow.persistence.ProcessAuthorityPO>
            selectByModelKey(@Param("modelKeyOrModelId") String modelKeyOrModelId);
}
