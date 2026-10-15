package org.flowengine.workflow.domain.gateway;

import java.util.List;
import java.util.Map;

/**
 * 步骤表单自定义 SQL 数据源查询网关（domain 端口）。
 *
 * <p><b>为什么存在</b>：步骤表单支持把「数据源」配置为一段 SQL（{@code sourceType=1}
 * 或 {@code sourceType=4} 的 SQL-字典混合），运行时由 {@code StepFormDataSourceService}
 * 执行并把结果集直接回给前端渲染下拉框。这段 SQL 由流程设计者配置、存在
 * {@code fe_wf_step_form_datasource} 表里，不是编译期可知的，因此无法用 Repository 端口表达。
 *
 * <p><b>安全契约</b>：调用方必须已完成「把表单里的运行时取值从字面量拼接改写为
 * {@code ?} 占位符 + 参数绑定」（原实现的 {@code buildParameterizedSql}），
 * 本端口只负责执行，不再对 SQL 做任何改写。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface StepFormSqlQueryGateway {

    /**
     * 执行配置化的查询 SQL，返回结果集。
     *
     * <p><b>返回值形态说明</b>：结果集列名由流程设计者配置决定，编译期不可知，
     * 且会被原样序列化成 JSON 交给前端，故直接返回 {@code List<Map<String, Object>>}。
     * 这里不是「懒得建 PO」，而是 PO 在这种场景下不成立。
     *
     * @param sql  已参数化的 SQL（含 {@code ?} 占位符）
     * @param args 与占位符一一对应的参数
     * @return 结果集；查询失败返回空列表（原实现即「失败降级为空结果」，不向上抛）
     */
    List<Map<String, Object>> queryForList(String sql, Object[] args);

    /**
     * 查询系统字典数据（{@code sys_dict_data}），作为字典仓储不可用时的本地兜底。
     *
     * <p>返回 key 为 {@code value / label / css_class / list_class / dict_sort}，
     * 与 {@code StepFormDataSourceService} 前端契约一致（原 SQL 的列别名即如此）。
     *
     * @param dictType 字典类型
     * @return 字典项列表；查询失败返回空列表
     */
    List<Map<String, Object>> queryDictData(String dictType);
}
