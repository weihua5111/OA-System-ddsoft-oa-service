package org.flowengine.workflow.domain.gateway;

import java.util.List;
import java.util.Map;

/**
 * 报表控件取数网关（domain 端口）。
 *
 * <p><b>为什么存在</b>：{@code ReportValueService} 要按「流程→表单」动态表名取数，
 * 涉及三类无法用固定实体映射的查询：
 * <ol>
 *   <li>流程阶段转换映射表 {@code form_data_flow_id_conversion}（两次）；</li>
 *   <li>业务实例表 {@code oa_inst_info} 取 {@code proc_id}；</li>
 *   <li><b>元数据查询 + 动态表名拼装</b>：查 {@code information_schema.tables} 拿到
 *       {@code form_data_{flowId}_%} 系列物理表名，再据其拼 SQL 取聚合值。</li>
 * </ol>
 * 第 3 类是本端口存在的核心理由：它把「表名来自数据库元数据、进而拼进 SQL」这条
 * 动态路径整体封在 infrastructure，使应用层不再持有任何 SQL 拼装能力。
 *
 * <p><b>安全契约（重要）</b>：调用方（应用层）必须在把 {@code formField}、
 * {@code dataRangeValue}、{@code stepFormId} 交给本端口之前完成白名单校验
 * （原实现的 {@code isSafeFieldName / isSafeInListValue / isSafeSqlIdentifier}）。
 * 本端口只保证「不额外引入新的拼接点」，不承担参数合法性判断——
 * 因为「哪些取值算合法」是业务规则，不该下移到基础设施。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface ReportValueQueryGateway {

    /**
     * 查询流程阶段转换映射：给定 flowId，返回其所有 {@code original_flow_id → flow_id} 记录。
     *
     * @param flowId 流程 ID
     * @return 行列表（key 为 {@code original_flow_id / flow_id}）；查询失败返回空列表
     */
    List<Map<String, Object>> selectFlowIdConversion(String flowId);

    /**
     * 按流程实例 ID 查询其业务表关联的流程 ID（{@code oa_inst_info.proc_id}）。
     *
     * @param flowInstId 流程实例 ID
     * @return proc_id 字符串；未命中或查询失败返回 null
     */
    String selectProcIdByInstId(String flowInstId);

    /**
     * 按表名前缀模式列出物理表名（查 {@code information_schema.tables}）。
     *
     * <p>返回的表名会被调用方拼进 SQL，因此实现<b>只做元数据读取</b>，
     * 调用方仍须对返回的每个表名再跑一次标识符白名单校验（原实现即如此）。
     *
     * @param pattern LIKE 模式，如 {@code form_data_12_%}
     * @return 表名列表；查询失败返回空列表
     */
    List<String> selectTableNamesByPattern(String pattern);

    /**
     * 查询流程阶段转换后的新流程 ID。
     *
     * @param flowId     流程 ID
     * @param flowStepId 流程步骤 ID
     * @return 新流程 ID；未命中返回 null（由调用方决定回退策略）
     */
    Integer selectNewFlowId(String flowId, String flowStepId);

    /**
     * 执行调用方已拼好的聚合查询，取首行 {@code resultvalue} 列的字符串值。
     *
     * <p><b>为什么接收整条 SQL</b>：SQL 结构（SELECT 哪个聚合函数、FROM 哪张动态表、
     * 带哪些 IN / 时间范围条件）由应用层的报表规则决定，已在应用层完成校验；
     * 本方法只负责「执行 + 取第一行 resultvalue」。这是本轮的有意取舍：
     * 不把报表规则引擎下移到基础设施。
     *
     * @param sql 已构造完成的查询 SQL
     * @param args 绑定参数（可为空数组）
     * @return resultvalue 的字符串值；无结果或值为空返回 null
     */
    String querySingleResultValue(String sql, Object... args);
}
