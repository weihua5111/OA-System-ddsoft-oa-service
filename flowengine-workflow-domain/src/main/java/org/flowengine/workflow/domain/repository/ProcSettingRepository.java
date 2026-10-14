package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ProcSetting;

import java.util.List;

/**
 * 流程设置仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_setting 表的读写操作，应用层通过此接口访问设置数据，不直接依赖 Mapper/PO。
 * 查询条件（LambdaQueryWrapper 里的 eq/like/orderBy）全部下沉到 infrastructure 侧的适配器。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface ProcSettingRepository {

    /**
     * 按主键查询单条设置。
     * <p>
     * 等价替换原 {@code ProcSettingMapper.selectById}。
     *
     * @param id 设置ID
     * @return 设置记录，不存在时返回 null
     */
    ProcSetting findById(Long id);

    /**
     * 按流程定义Key + 设置Key 查询单条设置。
     * <p>
     * 等价替换原 {@code ProcSettingMapper.selectByProcDefKeyAndKey}（含
     * {@code del_flag = 0 OR del_flag IS NULL} 过滤）。
     *
     * @param procDefKey 流程定义Key
     * @param settingKey 设置Key
     * @return 设置记录，不存在时返回 null
     */
    ProcSetting findByProcDefKeyAndKey(String procDefKey, String settingKey);

    /**
     * 保存设置（MyBatis-Plus BaseMapper.insert 语义，id 由 ASSIGN_ID 回填）。
     *
     * @param setting 待保存的设置（id 允许为 null，由存储端生成）
     * @return 保存后的设置（含回填的主键 id）
     */
    ProcSetting save(ProcSetting setting);

    /**
     * 按主键整条更新设置（MyBatis-Plus BaseMapper.updateById 语义，仅更新非 null 字段）。
     *
     * @param setting 待更新的设置（id 必须非空）
     */
    void update(ProcSetting setting);

    /**
     * 按主键更新设置状态。
     * <p>
     * 等价替换原 {@code ProcSettingMapper.updateStatus} 自定义 SQL 原样转发。
     *
     * @param id       设置ID
     * @param status   目标状态
     * @param updateBy 更新人
     * @return 受影响行数
     */
    int updateStatus(Long id, Integer status, String updateBy);

    /**
     * 分页查询设置列表。
     * <p>
     * 等价替换原 ProcessSettingApplicationService.queryPage 的 Wrapper + selectPage：
     * 固定 {@code del_flag = 0}，按 {@code update_time DESC, id DESC} 排序；
     * id / procDefKey / settingType 精确匹配，settingKey 模糊匹配，status 精确匹配。
     *
     * @param id         设置ID（可空）
     * @param procDefKey 流程定义Key（可空）
     * @param settingType 设置类型（可空）
     * @param settingKey 设置Key（模糊，可空）
     * @param status     状态（可空）
     * @param pageNum    页码
     * @param pageSize   每页数量
     * @return 命中的设置列表，未命中时返回空列表
     */
    List<ProcSetting> queryPage(Long id, String procDefKey, String settingType, String settingKey,
                                Integer status, int pageNum, int pageSize);

    /**
     * 根据流程定义Key查询设置列表。
     * <p>
     * 等价替换原 {@code ProcSettingMapper.selectByProcDefKey} 自定义 SQL 原样转发。
     *
     * @param procDefKey 流程定义Key
     * @return 命中的设置列表，未命中时返回空列表
     */
    List<ProcSetting> findByProcDefKey(String procDefKey);

    /**
     * 根据流程定义Key和设置类型查询设置列表。
     * <p>
     * 等价替换原 {@code ProcSettingMapper.selectByProcDefKeyAndType} 自定义 SQL 原样转发。
     *
     * @param procDefKey  流程定义Key
     * @param settingType 设置类型
     * @return 命中的设置列表，未命中时返回空列表
     */
    List<ProcSetting> findByProcDefKeyAndType(String procDefKey, String settingType);
}
