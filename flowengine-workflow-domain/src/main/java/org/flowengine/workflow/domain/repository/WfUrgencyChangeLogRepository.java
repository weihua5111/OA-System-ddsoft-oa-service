package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.WfUrgencyChangeLog;

import java.util.List;

/**
 * 紧急程度变更日志仓储接口（domain 端口）。
 *
 * <p>20261212-chenweihua：AD-002 第三批（UrgencyApplicationService 注入端口化）新增。
 * 按绞杀者范式只放当前真正被调用的方法：写入 + 按实例查全部 + 按实例查最近 N 条。
 *
 * <p><b>存量隐患已修复</b>：{@code WfUrgencyChangeLogMapper#selectByInstId / selectByUserId /
 * selectRecentByInstId} 原既无 {@code @Select} 注解也无 XML statement，运行期首次调用即抛
 * {@code Invalid bound statement (not found)}。现已按既有注解风格补 {@code @Select}
 * （表/列取自 WfUrgencyChangeLogPO，change_time 倒序，最近 N 条 LIMIT），本端口读方法薄委托同一
 * Mapper 方法，SQL 口径由 Mapper 承载。
 */
public interface WfUrgencyChangeLogRepository {

    /**
     * 插入一条紧急程度变更日志。
     *
     * <p>口径逐字沿用 {@code WfUrgencyChangeLogMapper#insert}（BaseMapper.insert，
     * id 按 ASSIGN_ID 生成、全部非空字段落列）。
     *
     * @param changeLog 变更日志
     * @return 影响行数
     */
    int insert(WfUrgencyChangeLog changeLog);

    /**
     * 按实例ID查询全部变更日志。
     *
     * <p>薄委托 {@code WfUrgencyChangeLogMapper#selectByInstId}（SQL 口径由 Mapper 承载，
     * 绑定现状见类注释）。
     *
     * @param instId 流程实例ID
     * @return 变更日志列表
     */
    List<WfUrgencyChangeLog> findByInstId(String instId);

    /**
     * 按实例ID查询最近 limit 条变更日志。
     *
     * <p>薄委托 {@code WfUrgencyChangeLogMapper#selectRecentByInstId}（SQL 口径由 Mapper 承载，
     * 绑定现状见类注释）。
     *
     * @param instId 流程实例ID
     * @param limit  条数上限
     * @return 变更日志列表
     */
    List<WfUrgencyChangeLog> findRecentByInstId(String instId, int limit);
}