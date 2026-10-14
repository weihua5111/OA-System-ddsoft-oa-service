package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;

import java.util.List;

/**
 * 流程定义按分类查询端口（domain 端口，落 fe_wf_process_definition 表）。
 *
 * <p><b>为什么不复用 {@link ProcessDefinitionQueryRepository}</b>：那个端口已被另一条制品线占用
 * （承载 existsActiveByCategory / countXxxGroupByCategory 三个计数/判存方法），
 * 且本次不允许改动它；本端口承载的是「取回流程定义行本身」这组不同的读动作，
 * 调用方（ProcessCategoryApplicationService）需要 categoryId / delFlag / suspensionState
 * 三个字段在内存里做树形聚合，而不是只要一个计数。
 *
 * <p><b>与 {@link ProcessDefinitionVersionRepository} 的关系</b>：两者同表同模型
 * （{@code fe_wf_process_definition} + {@link ProcessDefinitionVersion}），
 * 但语义切分不同——版本快照仓储面向「按 model_key + version 取版本快照」，
 * 本端口面向「按分类取流程定义行」。领域模型共用同一个，端口各自只暴露本场景用到的动作。
 *
 * <p>过滤条件必须与迁移前调用点逐字一致，不得"顺手"追加条件（例如不得在 del_flag 上加
 * {@code OR IS NULL}），以保证行为等价。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface ProcessDefinitionCategoryRepository {

    /**
     * 按分类ID查询流程定义列表。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code ProcessDefinitionMapper.selectByCategoryId} 自定义 SQL，
     * 条件与排序逐字保留，不追加任何额外过滤。
     *
     * @param categoryId 分类ID
     * @return 流程定义列表，未命中时返回空列表
     */
    List<ProcessDefinitionVersion> findByCategoryId(String categoryId);

    /**
     * 查询全部流程定义（无条件、无排序）。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 {@code processDefinitionMapper.selectList(null)} 直连——
     * 即「不加任何 WHERE 条件、不排序」的全表查询；{@code del_flag} 过滤仍由调用方在内存里做
     * （迁移前原代码亦是在 Java 侧 {@code filter(delFlag == null || delFlag == 0)}），
     * 端口不把它下推到 SQL。
     *
     * @return 流程定义列表
     */
    List<ProcessDefinitionVersion> findAllWithoutCondition();
}
