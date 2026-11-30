package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import java.util.List;

/**
 * 审批意见Mapper
 *
 * 注意：fe_wf_opinion 表中不存在 user_id 列（真实列名是 login_name），
 * 所有涉及此列的 BaseMapper 方法均替换为 @Select/@Update 注解 SQL，
 * OpinionPO.userId 字段标记 @TableField(exist=false) 防止自动 SQL 引用。
 */
@Mapper
public interface OpinionMapper extends BaseMapper<OpinionPO> {

    /**
     * 修复 20260716：fe_wf_opinion 表真实列名与 PO/MyBatis 期望不同。
     * 真实列：id, opinion_id, inst_id, step_id, content, login_name, user_name,
     *         department, start_time, post_time, progress, efficiency, force_status,
     *         opinion_type, approval_result, del_flag, score, score_user_id, score_time,
     *         task_id, step_name, approver, approver_name, type, opinion, result,
     *         attachments, approve_time, node_type, task_type, business_key, business_type, tenant_id, create_time
     * 不存在的列：user_id, attachment_url, is_anonymous, operate_time, proc_key
     */
    @Select("SELECT id, opinion_id, inst_id, step_id, content, opinion_type, login_name, user_name, " +
            "department, start_time, post_time, create_time, progress, efficiency, force_status, " +
            "approval_result, del_flag, score, score_user_id, score_time, task_id, step_name, " +
            "approver, approver_name, type, opinion, result, attachments, approve_time, " +
            "node_type, task_type, business_key, business_type, tenant_id " +
            "FROM fe_wf_opinion WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<OpinionPO> selectByInstId(@Param("instId") String instId);

    @Select("SELECT id, opinion_id, inst_id, step_id, content, opinion_type, login_name, user_name, " +
            "department, start_time, post_time, create_time, progress, efficiency, force_status, " +
            "approval_result, del_flag, score, score_user_id, score_time, task_id, step_name, " +
            "approver, approver_name, type, opinion, result, attachments, approve_time, " +
            "node_type, task_type, business_key, business_type, tenant_id " +
            "FROM fe_wf_opinion WHERE step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<OpinionPO> selectByStepId(@Param("stepId") String stepId);

    @Select("SELECT id, opinion_id, inst_id, step_id, content, opinion_type, login_name, user_name, " +
            "department, start_time, post_time, create_time, progress, efficiency, force_status, " +
            "approval_result, del_flag, score, score_user_id, score_time, task_id, step_name, " +
            "approver, approver_name, type, opinion, result, attachments, approve_time, " +
            "node_type, task_type, business_key, business_type, tenant_id " +
            "FROM fe_wf_opinion WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT 1")
    OpinionPO selectLatestByInstId(@Param("instId") String instId);

    @Select("SELECT COUNT(*) FROM fe_wf_opinion WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL)")
    long countByInstId(@Param("instId") String instId);

    /**
     * 根据实例ID和步骤ID查询审批意见
     */
    @Select("SELECT id, opinion_id, inst_id, step_id, content, opinion_type, login_name, user_name, " +
            "department, start_time, post_time, create_time, progress, efficiency, force_status, " +
            "approval_result, del_flag, score, score_user_id, score_time, task_id, step_name, " +
            "approver, approver_name, type, opinion, result, attachments, approve_time, " +
            "node_type, task_type, business_key, business_type, tenant_id " +
            "FROM fe_wf_opinion WHERE inst_id = #{instId} AND step_id = #{stepId} " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<OpinionPO> selectByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    /**
     * 取某人在当前实例+步骤的第一条意见ID（按创建时间、主键排序）。
     *
     * <p>「首次提交意见」附加操作的并发安全判定：只有插入后拿到的最早一条意见ID
     * 与本次写入一致时才触发，避免两个并发请求都判定为首次。
     */
    @Select("SELECT id FROM fe_wf_opinion WHERE inst_id = #{instId} AND step_id = #{stepId} " +
            "AND login_name = #{loginName} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY create_time ASC, id ASC LIMIT 1")
    Long selectFirstIdByInstIdAndStepIdAndLoginName(@Param("instId") String instId,
                                                    @Param("stepId") String stepId,
                                                    @Param("loginName") String loginName);

    /**
     * 更新意见评分
     */
    @Update("UPDATE fe_wf_opinion SET score = #{score}, score_user_id = #{scoreUserId}, score_time = CURRENT_TIMESTAMP " +
            "WHERE opinion_id = #{opinionId}")
    int updateScore(@Param("opinionId") String opinionId, @Param("score") Integer score,
                    @Param("scoreUserId") String scoreUserId);

    /**
     * 根据opinionId查询（替换 BaseMapper.selectById，避免引用不存在的 user_id 列）
     */
    @Select("SELECT id, opinion_id, inst_id, step_id, content, opinion_type, login_name, user_name, " +
            "department, start_time, post_time, create_time, progress, efficiency, force_status, " +
            "approval_result, del_flag, score, score_user_id, score_time, task_id, step_name, " +
            "approver, approver_name, type, opinion, result, attachments, approve_time, " +
            "node_type, task_type, business_key, business_type, tenant_id " +
            "FROM fe_wf_opinion WHERE opinion_id = #{opinionId} AND (del_flag = 0 OR del_flag IS NULL)")
    OpinionPO selectByOpinionId(@Param("opinionId") String opinionId);

    /**
     * 插入审批意见（替换 BaseMapper.insert，避免引用不存在的 user_id 列）
     */
    @Insert("INSERT INTO fe_wf_opinion (opinion_id, inst_id, step_id, content, opinion_type, " +
            "login_name, user_name, department, start_time, post_time, create_time, progress, " +
            "efficiency, force_status, approval_result, del_flag, score, score_user_id, score_time, " +
            "task_id, step_name, approver, approver_name, type, opinion, result, attachments, " +
            "approve_time, node_type, task_type, business_key, business_type, tenant_id) " +
            "VALUES (#{opinionId}, #{instId}, #{stepId}, #{content}, #{opinionType}, " +
            "#{loginName}, #{userName}, #{department}, #{startTime}, #{postTime}, #{createTime}, #{progress}, " +
            "#{efficiency}, #{forceStatus}, #{approvalResult}, #{delFlag}, #{score}, #{scoreUserId}, #{scoreTime}, " +
            "#{taskId}, #{stepName}, #{approver}, #{approverName}, #{type}, #{opinion}, #{result}, #{attachments}, " +
            "#{approveTime}, #{nodeType}, #{taskType}, #{businessKey}, #{businessType}, #{tenantId})")
    @Options(useGeneratedKeys = false, keyProperty = "id")
    int insertOpinion(OpinionPO opinion);

    /**
     * 更新审批意见（替换 BaseMapper.updateById，避免引用不存在的 user_id 列）
     */
    @Update("UPDATE fe_wf_opinion SET content = #{content}, post_time = #{postTime}, " +
            "opinion_type = #{opinionType}, approval_result = #{approvalResult}, " +
            "force_status = #{forceStatus}, score = #{score}, score_user_id = #{scoreUserId}, " +
            "score_time = #{scoreTime}, del_flag = #{delFlag} " +
            "WHERE opinion_id = #{opinionId}")
    int updateOpinionByOpinionId(OpinionPO opinion);
}
