package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvRecurringTemplate;

import java.time.LocalDate;
import java.util.List;

/**
 * 周期性预约模板仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvRecurringTemplateRepository {

    /**
     * 按主键查模板（只查未删除）。
     *
     * @param id 模板主键
     * @return 模板实体，不存在返回 null
     */
    FeRsvRecurringTemplate selectById(Long id);

    /**
     * 列出待补齐的模板（已启用，且今天在生效区间内）。
     *
     * <p>每日补齐任务每轮只调这一个方法。
     *
     * @param today    今天
     * @param limit    最多返回条数
     * @return 模板列表
     */
    List<FeRsvRecurringTemplate> listForDailyFill(LocalDate today, int limit);

    /**
     * 查某服务的全部模板（含停用），供后台管理页展示。
     *
     * @param serviceId 服务主键，为空则查全部
     * @return 模板列表
     */
    List<FeRsvRecurringTemplate> listByServiceId(Long serviceId);

    /**
     * 新增模板。
     *
     * @param template 模板实体
     * @return 模板主键
     */
    Long insert(FeRsvRecurringTemplate template);

    /**
     * 整行更新模板。
     *
     * @param template 模板实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvRecurringTemplate template);

    /**
     * 条件推进最后生成日期。
     *
     * <p>必须走条件更新：多实例部署时两个补齐任务会同时查到同一条模板，
     * 都认为今天该补，各补一批，同一天出现重复子单。
     * 条件更新让其中一个实例的影响行数为 0，从而放弃补齐。
     *
     * <p>谓词是 {@code last_generate_date IS DISTINCT FROM today}：
     * 用 IS DISTINCT FROM 而非 =，是因为首次补齐时 last_generate_date 为 NULL，
     * {@code NULL = today} 恒为 NULL 而非 true，会让新模板永远补不上第一期。
     *
     * @param id    模板主键
     * @param today 今天
     * @return 影响行数；0 表示已被他人补齐或今天已补过
     */
    int advanceLastGenerateDate(Long id, LocalDate today);

    /**
     * 逻辑删除模板，带 del_flag='0' 谓词。
     *
     * @param id 模板主键
     * @return 影响行数
     */
    int deleteById(Long id);
}