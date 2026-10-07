package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvNotifyTpl;

import java.util.List;

/**
 * 通知模板仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvNotifyTplRepository {

    /**
     * 查某事件在某时刻该发的通知模板。
     *
     * <p>「服务级优先、全局模板兜底」：先取服务级模板，
     * 没配的渠道回落到全局模板（serviceId 为空的那条）。
     * 这样常见提醒只需配一次全局模板，
     * 特殊服务再单独覆盖，不必每个服务都复制一遍全套模板。
     *
     * @param serviceId 服务主键，可空
     * @param eventKey  事件键
     * @return 模板列表，无则返回空列表
     */
    List<FeRsvNotifyTpl> listEnabledByEvent(Long serviceId, String eventKey);

    /**
     * 查某服务的全部模板，供后台管理页展示。
     *
     * @param serviceId 服务主键，为空则查全局模板
     * @return 模板列表，无则返回空列表
     */
    List<FeRsvNotifyTpl> listByServiceId(Long serviceId);

    /**
     * 按主键查模板（只查未删除）。
     *
     * @param id 模板主键
     * @return 模板实体，不存在返回 null
     */
    FeRsvNotifyTpl selectById(Long id);

    /**
     * 新增模板。
     *
     * @param tpl 模板实体
     * @return 影响行数
     */
    int insert(FeRsvNotifyTpl tpl);

    /**
     * 整行更新模板。
     *
     * @param tpl 模板实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvNotifyTpl tpl);

    /**
     * 逻辑删除模板，带 del_flag='0' 谓词。
     *
     * @param id 模板主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 同一服务同一事件同一渠道是否已存在模板。
     *
     * @param serviceId 服务主键，为空表示全局模板
     * @param eventKey  事件键
     * @param channel   渠道
     * @param excludeId 校验修改时排除自身主键，新增传 null
     * @return true=已存在
     */
    boolean existsByEvent(Long serviceId, String eventKey, String channel, Long excludeId);
}
