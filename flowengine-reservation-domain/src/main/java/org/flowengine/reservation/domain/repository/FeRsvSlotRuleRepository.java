package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvSlotRule;

import java.time.LocalDate;
import java.util.List;

/**
 * 时段规则仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvSlotRuleRepository {

    /**
     * 查某服务启用的时段规则，按优先级升序。
     * 同一优先级下按主键升序，保证多次生成时段的结果稳定——
     * 否则同名规则顺序抖动会导致生成出重复时段。
     *
     * @param serviceId 服务主键
     * @return 规则列表，无则返回空列表
     */
    List<FeRsvSlotRule> listEnabledByServiceId(Long serviceId);

    /**
     * 查某服务全部时段规则（含停用），供后台管理页展示。
     *
     * @param serviceId 服务主键
     * @return 规则列表，无则返回空列表
     */
    List<FeRsvSlotRule> listByServiceId(Long serviceId);

    /**
     * 查覆盖指定日期的规则：服务级 + 该资源的全部规则。
     * 时段生成任务据此判断哪些规则在目标日期上生效。
     *
     * @param serviceId  服务主键
     * @param resourceId 资源主键，可空（纯服务级生成）
     * @param date       目标日期
     * @return 规则列表，无则返回空列表
     */
    List<FeRsvSlotRule> listEffectiveOnDate(Long serviceId, Long resourceId, LocalDate date);

    /**
     * 按主键查规则（只查未删除）。
     *
     * @param id 规则主键
     * @return 规则实体，不存在返回 null
     */
    FeRsvSlotRule selectById(Long id);

    /**
     * 新增规则。
     *
     * @param rule 规则实体
     * @return 影响行数
     */
    int insert(FeRsvSlotRule rule);

    /**
     * 整行更新规则。
     *
     * @param rule 规则实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvSlotRule rule);

    /**
     * 逻辑删除规则，带 del_flag='0' 谓词。
     *
     * @param id 规则主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 分页查时段规则（仅未删除），供后台管理页。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param keyword 名称/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvSlotRule> selectPage(int pageNum, int pageSize, String keyword);
}
