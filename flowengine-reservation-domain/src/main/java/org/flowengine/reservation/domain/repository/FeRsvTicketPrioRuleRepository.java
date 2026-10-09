package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvTicketPrioRule;

import java.util.List;

/**
 * 工单优先级判定规则仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvTicketPrioRuleRepository {

    /**
     * 列出可用于判定的规则（已启用未删除），按 sort 升序。
     *
     * <p>同时返回服务级与全局规则：判定要跨两者比对，
     * 若只按服务过滤，全局规则形同虚设；而调用方拿到全量后按 targetPrio 取最小即可，
     * 比让仓储先猜「该给哪些规则」更不容易错。
     *
     * @param serviceId 服务 ID，可空（仅取全局规则）
     * @return 规则列表，按 sort 升序、主键升序
     */
    List<FeRsvTicketPrioRule> listEnabledForJudge(Long serviceId);

    /**
     * 查某服务的全部规则（含停用），供后台管理页展示。
     *
     * @param serviceId 服务 ID，为空则查全部
     * @return 规则列表
     */
    List<FeRsvTicketPrioRule> listByServiceId(Long serviceId);

    /**
     * 按主键查规则（只查未删除）。
     *
     * @param id 规则主键
     * @return 规则实体，不存在返回 null
     */
    FeRsvTicketPrioRule selectById(Long id);

    /**
     * 新增规则。
     *
     * @param rule 规则实体
     * @return 规则主键
     */
    Long insert(FeRsvTicketPrioRule rule);

    /**
     * 整行更新规则。
     *
     * @param rule 规则实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvTicketPrioRule rule);

    /**
     * 逻辑删除规则，带 del_flag='0' 谓词。
     *
     * @param id 规则主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 分页查优先级规则（仅未删除），供后台管理页。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param serviceId 服务主键，为空则不限
     * @param keyword   名称模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvTicketPrioRule> selectPage(int pageNum, int pageSize, Long serviceId, String keyword);
}