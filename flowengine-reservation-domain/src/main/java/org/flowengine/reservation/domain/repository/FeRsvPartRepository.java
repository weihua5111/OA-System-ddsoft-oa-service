package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvPart;

import java.util.List;

/**
 * 配件/ 耗材仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvPartRepository {

    /**
     * 按主键查（只查未删除）。
     *
     * @param id 配件主键
     * @return 配件实体，不存在返回 null
     */
    FeRsvPart selectById(Long id);

    /**
     * 按编码查（只查未删除）。
     *
     * @param code 配件编码
     * @return 配件实体，不存在返回 null
     */
    FeRsvPart selectByCode(String code);

    /**
     * 按 ID 批量查，用于维修结果录入时一次性补齐配件信息（避免 N+1 查询）。
     *
     * @param ids 配件主键列表
     * @return 配件列表
     */
    List<FeRsvPart> selectByIds(List<Long> ids);

    /**
     * 分页查配件。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param status  状态，为空则不限
     * @param keyword 编码/名称/规格模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvPart> selectPage(int pageNum, int pageSize, String status, String keyword);

    /**
     * 条件扣减库存。
     *
     * <p>与时段库存同一条纪律：扣减只走条件更新，影响行数 0 即库存不足，
     * 严禁先查后写。stock = -1 表示不管理库存，这类配件不做扣减，
     * 由调用方跳过而不是让 SQL 去判-1 >= n。
     *
     * @param id    配件主键
     * @param count 扣减数量，必须 ≥ 1
     * @return 影响行数；0 表示库存不足或配件不存在
     */
    int decreaseStock(Long id, int count);

    /**
     * 新增配件。
     *
     * @param part 配件实体
     * @return 配件主键
     */
    Long insert(FeRsvPart part);

    /**
     * 整行更新配件。
     *
     * @param part 配件实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvPart part);

    /**
     * 逻辑删除配件，带 del_flag='0' 谓词。
     *
     * @param id 配件主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 编码是否已被占用。
     *
     * @param code     待校验编码
     * @param excludeId 修改时排除自身主键，新增传 null
     * @return true=已存在
     */
    boolean existsByCode(String code, Long excludeId);
}