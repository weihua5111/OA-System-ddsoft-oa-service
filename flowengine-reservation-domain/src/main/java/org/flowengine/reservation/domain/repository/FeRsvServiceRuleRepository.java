package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvServiceRule;

import java.util.List;

/**
 * 服务规则仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvServiceRuleRepository {

    /**
     * 查某服务的全部规则（只查未删除）。
     *
     * @param serviceId 服务主键
     * @return 规则列表，服务级规则（resourceId 为空）在前，资源级在后
     */
    List<FeRsvServiceRule> listByServiceId(Long serviceId);

    /**
     * 查某资源的规则（只查未删除）。
     *
     * @param serviceId  服务主键
     * @param resourceId 资源主键
     * @return 规则列表，不存在返回空列表
     */
    List<FeRsvServiceRule> listByResourceId(Long serviceId, Long resourceId);

    /**
     * 解析某资源生效的规则：资源级优先，缺失项回落到服务级。
     *
     * <p>这是仓储层而非应用层的方法，因为「逐字段回落」是规则本身的语义，
     * 不该由每个调用方各自实现一遍——多实现几次必然出现不一致。
     *
     * @param serviceId  服务主键
     * @param resourceId 资源主键，可空（纯服务级查询）
     * @return 生效规则，服务级为空且无资源级时返回 null
     */
    FeRsvServiceRule resolveEffective(Long serviceId, Long resourceId);

    /**
     * 按主键查规则（只查未删除）。
     *
     * @param id 规则主键
     * @return 规则实体，不存在返回 null
     */
    FeRsvServiceRule selectById(Long id);

    /**
     * 新增规则。
     *
     * @param rule 规则实体
     * @return 影响行数
     */
    int insert(FeRsvServiceRule rule);

    /**
     * 整行更新规则。
     *
     * @param rule 规则实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvServiceRule rule);

    /**
     * 逻辑删除规则，带 del_flag='0' 谓词。
     *
     * @param id 规则主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 某服务下是否已有规则。
     *
     * @param serviceId 服务主键
     * @return true=已有
     */
    boolean existsByServiceId(Long serviceId);
}
