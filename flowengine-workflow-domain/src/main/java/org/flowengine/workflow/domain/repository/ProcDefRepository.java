package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ProcDef;

import java.util.List;

/**
 * 流程定义仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_proc_def 表的读写操作，应用层通过此接口访问流程定义，不直接依赖 Mapper/PO。
 * 查询条件（LambdaQueryWrapper 里的 eq/like/orderBy）全部下沉到 infrastructure 侧的适配器。
 * <p>
 * 注意：本端口落 <b>fe_wf_proc_def</b> 表，与 {@link ProcessDefinitionRepository}（fe_wf_workflow_model）、
 * {@code ProcessDefinitionQueryRepository}（fe_wf_process_definition）不是同一数据源，不可合并。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface ProcDefRepository {

    /**
     * 分页查询流程定义列表。
     * <p>
     * 等价替换原 ProcessDefineApplicationService.queryPage 的 Wrapper + selectPage：
     * 固定 {@code del_flag = 0}，按 {@code create_time DESC} 排序；
     * procDefKey / categoryId / status 精确匹配，procDefName 模糊匹配。
     *
     * @param procDefKey   流程定义Key（精确，可空）
     * @param procDefName  流程定义名称（模糊，可空）
     * @param categoryId   分类ID（精确，可空）
     * @param status       状态（精确，可空）
     * @param pageNum      页码
     * @param pageSize     每页数量
     * @return 命中的流程定义列表，未命中时返回空列表
     */
    List<ProcDef> queryPage(String procDefKey, String procDefName, String categoryId,
                            Integer status, int pageNum, int pageSize);

    /**
     * 按主键查询流程定义。
     * <p>
     * 等价替换原 {@code ProcDefMapper.selectById}。
     *
     * @param id 主键
     * @return 流程定义，不存在时返回 null
     */
    ProcDef findById(Long id);

    /**
     * 根据流程定义Key查询（最新版本）。
     * <p>
     * 等价替换原 {@code ProcDefMapper.selectByProcDefKey} 自定义 SQL 原样转发。
     *
     * @param procDefKey 流程定义Key
     * @return 流程定义，不存在时返回 null
     */
    ProcDef findByProcDefKey(String procDefKey);

    /**
     * 查询所有已发布的流程定义。
     * <p>
     * 等价替换原 {@code ProcDefMapper.selectAllPublished} 自定义 SQL 原样转发。
     *
     * @return 已发布的流程定义列表，未命中时返回空列表
     */
    List<ProcDef> findAllPublished();

    /**
     * 获取流程定义最大版本号。
     * <p>
     * 等价替换原 {@code ProcDefMapper.selectMaxVersion} 自定义 SQL 原样转发。
     *
     * @param procDefKey 流程定义Key
     * @return 最大版本号（无记录时为 0）
     */
    Integer findMaxVersion(String procDefKey);

    /**
     * 保存流程定义（MyBatis-Plus BaseMapper.insert 语义，id 由 ASSIGN_ID 回填）。
     *
     * @param procDef 待保存的流程定义（id 允许为 null，由存储端生成）
     * @return 保存后的流程定义（含回填的主键 id）
     */
    ProcDef save(ProcDef procDef);

    /**
     * 按主键整条更新流程定义（MyBatis-Plus BaseMapper.updateById 语义，仅更新非 null 字段）。
     *
     * @param procDef 待更新的流程定义（id 必须非空）
     */
    void update(ProcDef procDef);
}
