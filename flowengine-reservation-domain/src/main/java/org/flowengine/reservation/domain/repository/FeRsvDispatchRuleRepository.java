package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvDispatchRule;

import java.util.List;

/**
 * 派单规则仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvDispatchRuleRepository {

    /**
     * 查某服务已启用的派单规则，按优先级升序。
     * 只返回启用的：未启用的规则留在配置表里不影响派单，
     * 若在此返回，调用方每次派单都要重新判 enabled，是把配置语义外泄给调用方。
     *
     * @param serviceId 服务主键
     * @return 规则列表，无则返回空列表
     */
    List<FeRsvDispatchRule> listEnabledByServiceId(Long serviceId);

    /**
     * 查某服务全部派单规则（含未启用），供后台管理页展示。
     *
     * @param serviceId 服务主键
     * @return 规则列表，无则返回空列表
     */
    List<FeRsvDispatchRule> listByServiceId(Long serviceId);

    /**
     * 按主键查规则（只查未删除）。
     *
     * @param id 规则主键
     * @return 规则实体，不存在返回 null
     */
    FeRsvDispatchRule selectById(Long id);

    /**
     * 新增规则。
     *
     * @param rule 规则实体
     * @return 影响行数
     */
    int insert(FeRsvDispatchRule rule);

    /**
     * 整行更新规则。
     *
     * @param rule 规则实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvDispatchRule rule);

    /**
     * 逻辑删除规则，带 del_flag='0' 谓词。
     *
     * @param id 规则主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 推进轮流派单游标。
     * 落库而非内存：多实例部署时内存游标各自为政，同一人会被连派多次，
     * 而负载均衡正是轮流派单要解决的问题。
     * 必须走条件更新而非先查后写，否则并发派单会把游标推回旧值。
     *
     * @param id      规则主键
     * @param expect  期望的当前游标值
     * @param next    新的游标值
     * @return 影响行数，0 表示已被他人推进
     */
    int advanceCursor(Long id, Long expect, Long next);

    /**
     * 分页查派单规则（仅未删除），供后台管理页。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param keyword 名称/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvDispatchRule> selectPage(int pageNum, int pageSize, String keyword);
}
