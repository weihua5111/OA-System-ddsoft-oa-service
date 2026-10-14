package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.form.StepFormDataSource;

import java.util.List;

/**
 * 步骤表单数据源仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_step_form_datasource 表的读写，应用层通过此接口管理步骤表单字段的取数配置，
 * 不直接依赖 Mapper/PO。
 * <p>
 * SQL / API 两类数据源的实际执行（参数化改写、HTTP 调用）留在 application 层，
 * 本端口只负责"取到数据源定义本身"。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface StepFormDataSourceRepository {

    /**
     * 按数据源ID查询数据源定义。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code StepFormDataSourceMapper.selectByDataSourceId} 自定义 SQL，
     * 条件 {@code data_source_id = ?} 逐字保留（不过滤 del_flag，原调用点亦如此）。
     *
     * @param dataSourceId 数据源ID
     * @return 数据源定义列表；未命中返回空列表
     */
    List<StepFormDataSource> selectByDataSourceId(String dataSourceId);

    /**
     * 按步骤ID查询数据源定义列表。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code StepFormDataSourceMapper.selectByStepId}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该 Mapper 方法既无 {@code @Select} 也无 XML 映射，
     * 运行时由 MyBatis 抛 BindingException。此处原样转发以保持行为等价。
     *
     * @param stepId 步骤ID
     * @return 数据源定义列表；未命中返回空列表
     */
    List<StepFormDataSource> selectByStepId(String stepId);

    /**
     * 按流程ID查询数据源定义列表。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code StepFormDataSourceMapper.selectByProcId}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该 Mapper 方法既无 {@code @Select} 也无 XML 映射。
     *
     * @param procId 流程ID
     * @return 数据源定义列表；未命中返回空列表
     */
    List<StepFormDataSource> selectByProcId(String procId);

    /**
     * 新增数据源定义。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code StepFormDataSourceMapper.insertDataSource}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该 Mapper 方法既无 {@code @Insert} 也无 XML 映射。
     *
     * @param dataSource 数据源领域模型
     * @return 受影响行数
     */
    int insertDataSource(StepFormDataSource dataSource);

    /**
     * 更新数据源定义。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code StepFormDataSourceMapper.updateDataSource}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该 Mapper 方法既无 {@code @Update} 也无 XML 映射。
     *
     * @param dataSource 数据源领域模型
     * @return 受影响行数
     */
    int updateDataSource(StepFormDataSource dataSource);

    /**
     * 按数据源ID删除。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code StepFormDataSourceMapper.deleteByDataSourceId}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该 Mapper 方法既无 {@code @Delete} 也无 XML 映射。
     *
     * @param dataSourceId 数据源ID
     * @return 受影响行数
     */
    int deleteByDataSourceId(String dataSourceId);
}
