package org.flowengine.system.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * AI 原生审计账本写入 / 按 traceId 查询（§9.3）。
 * 现有表 fe_ai_audit_log 无 trace_id 等扩展列，完整 §9.3 字段落在 audit_operation_log.detail_json，
 * 两表通过同一审计记录的 feAiAuditLogId / auditId 关联。
 */
@Mapper
public interface D3AuditTrailMapper {

    @Insert("INSERT INTO audit_operation_log (id, tenant_id, module, action, biz_id, biz_code, summary, "
            + "detail_json, operator, operator_name, created_at) VALUES (#{id}, #{tenantId}, #{module}, "
            + "#{action}, #{bizId}, #{bizCode}, #{summary}, #{detailJson}, #{operator}, #{operatorName}, #{createdAt})")
    int insertOperationLog(@Param("id") String id,
                           @Param("tenantId") String tenantId,
                           @Param("module") String module,
                           @Param("action") String action,
                           @Param("bizId") String bizId,
                           @Param("bizCode") String bizCode,
                           @Param("summary") String summary,
                           @Param("detailJson") String detailJson,
                           @Param("operator") String operator,
                           @Param("operatorName") String operatorName,
                           @Param("createdAt") LocalDateTime createdAt);

    @Insert("INSERT INTO fe_ai_audit_log (id, user_id, agent_id, run_id, tool_code, params_digest, "
            + "result_digest, success, duration_ms, ip, error_message, tenant_id, create_time) "
            + "VALUES (#{id}, #{userId}, #{agentId}, #{runId}, #{toolCode}, #{paramsDigest}, "
            + "#{resultDigest}, #{success}, #{durationMs}, #{ip}, #{errorMessage}, #{tenantId}, #{createTime})")
    int insertFeAuditLog(@Param("id") Long id,
                         @Param("userId") Long userId,
                         @Param("agentId") Long agentId,
                         @Param("runId") Long runId,
                         @Param("toolCode") String toolCode,
                         @Param("paramsDigest") String paramsDigest,
                         @Param("resultDigest") String resultDigest,
                         @Param("success") String success,
                         @Param("durationMs") int durationMs,
                         @Param("ip") String ip,
                         @Param("errorMessage") String errorMessage,
                         @Param("tenantId") String tenantId,
                         @Param("createTime") LocalDateTime createTime);

    @Select("SELECT id, tenant_id, module, action, biz_id, biz_code, summary, detail_json, operator, "
            + "operator_name, created_at FROM audit_operation_log WHERE tenant_id = #{tenantId} "
            + "AND biz_code = #{traceId} ORDER BY created_at ASC, id ASC")
    List<Map<String, Object>> selectOperationLogsByTrace(@Param("tenantId") String tenantId,
                                                         @Param("traceId") String traceId);

    // ---- D-03 traceId 串联（run → step → approval → action → outbox → audit/fe_ai_audit_log） ----
    @Select("SELECT id, conversation_id, agent_id, user_id, status, input_text, output_text, state_json, "
            + "tenant_id, create_time FROM fe_ai_run "
            + "WHERE tenant_id = #{tenantId} AND (state_json LIKE concat('%', #{traceId}, '%') "
            + "OR output_text LIKE concat('%', #{traceId}, '%')) ORDER BY id DESC LIMIT 50")
    List<Map<String, Object>> selectRunsByTrace(@Param("tenantId") String tenantId,
                                                @Param("traceId") String traceId);

    @Select("SELECT id, run_id, seq, step_type, name, status, input_text, output_text, tenant_id, create_time "
            + "FROM fe_ai_run_step WHERE tenant_id = #{tenantId} AND (input_text LIKE concat('%', #{traceId}, '%') "
            + "OR output_text LIKE concat('%', #{traceId}, '%')) ORDER BY id DESC LIMIT 50")
    List<Map<String, Object>> selectStepsByTrace(@Param("tenantId") String tenantId,
                                                 @Param("traceId") String traceId);

    @Select("SELECT id, run_id, tool_code, params_json, status, approver_id, tenant_id, create_time "
            + "FROM fe_ai_approval WHERE tenant_id = #{tenantId} AND params_json LIKE concat('%', #{traceId}, '%') "
            + "ORDER BY id DESC LIMIT 50")
    List<Map<String, Object>> selectApprovalsByTrace(@Param("tenantId") String tenantId,
                                                     @Param("traceId") String traceId);

    @Select("SELECT invocation_id, tenant_id, request_key, action_code, version, risk, caller, status, "
            + "params_digest, result_digest, duration_ms, error_message, trace_id, created_at "
            + "FROM sys_action_invocation WHERE tenant_id = #{tenantId} AND trace_id = #{traceId} "
            + "ORDER BY invocation_id DESC LIMIT 50")
    List<Map<String, Object>> selectInvocationsByTrace(@Param("tenantId") String tenantId,
                                                       @Param("traceId") String traceId);

    @Select("SELECT outbox_id, tenant_id, event_id, event_type, event_version, aggregate_type, aggregate_id, "
            + "correlation_id, status, created_at FROM sys_event_outbox WHERE tenant_id = #{tenantId} "
            + "AND correlation_id = #{traceId} ORDER BY outbox_id DESC LIMIT 50")
    List<Map<String, Object>> selectOutboxByTrace(@Param("tenantId") String tenantId,
                                                  @Param("traceId") String traceId);

    @Select("<script>SELECT id, user_id, agent_id, run_id, tool_code, params_digest, result_digest, success, "
            + "duration_ms, error_message, tenant_id, create_time FROM fe_ai_audit_log "
            + "WHERE tenant_id = #{tenantId} AND id IN "
            + "<foreach item='id' collection='ids' open='(' separator=',' close=')'>#{id}</foreach> "
            + "ORDER BY id DESC</script>")
    List<Map<String, Object>> selectFeAuditLogsByIds(@Param("tenantId") String tenantId,
                                                     @Param("ids") List<Long> ids);
}
