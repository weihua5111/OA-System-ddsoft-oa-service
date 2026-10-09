package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvSlaPolicy;

import java.util.List;

/**
 * SLA 策略仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvSlaPolicyRepository {

    /**
     * 解析某服务某优先级实际生效的 SLA 策略。
     *
     * <p><b>解析顺序</b>（前者优先命中，都查不到才返回 null）：
     * 服务 + 优先级同时匹配 → 服务级（不限优先级） → 全局 + 优先级匹配 → 全局级。
     * 先按「服务 + 优先级」是因为它最具体；服务级不限优先级的策略是对该服务所有优先级兜底，
     * 放在全局优先级策略之前是因为「服务专属」比「优先级专属」更贴近实际运营意图——
     * 运营给某服务配策略时心里想的通常是「这个服务的事都按这个来」。
     *
     * @param serviceId服务 ID
     * @param priority  优先级，为空表示不限优先级
     * @return 生效的策略，无匹配返回 null
     */
    FeRsvSlaPolicy resolveEffective(Long serviceId, String priority);

    /**
     * 按主键查策略（只查未删除）。
     *
     * @param id 策略主键
     * @return 策略实体，不存在返回 null
     */
    FeRsvSlaPolicy selectById(Long id);

    /**
     * 查某服务的全部策略，含未启用的，供后台管理页展示。
     *
     * @param serviceId 服务 ID，为空则查全部
     * @return 策略列表
     */
    List<FeRsvSlaPolicy> listByServiceId(Long serviceId);

    /**
     * 分页查策略。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param serviceId 服务 ID，为空则不限
     * @param status    状态，为空则不限
     * @param keyword   名称/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvSlaPolicy> selectPage(int pageNum, int pageSize, Long serviceId, String status, String keyword);

    /**
     * 新增策略。
     *
     * @param policy 策略实体
     * @return 策略主键
     */
    Long insert(FeRsvSlaPolicy policy);

    /**
     * 整行更新策略。
     *
     * @param policy 策略实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvSlaPolicy policy);

    /**
     * 逻辑删除策略，带 del_flag='0' 谓词。
     *
     * @param id 策略主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 编码是否已被占用。
     *
     * @param code      待校验的编码
     * @param excludeId 修改时排除自身主键，新增传 null
     * @return true=已存在
     */
    boolean existsByCode(String code, Long excludeId);
}