package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvResource;

import java.util.List;

/**
 * 受约资源仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvResourceRepository {

    /** 分页查资源（仅未删除） */
    PageResult<FeRsvResource> selectPage(int pageNum, int pageSize, Long serviceId, String type, String keyword);

    /** 按主键查（仅未删除） */
    FeRsvResource selectById(Long id);

    /** 列出某服务的全部资源（仅未删除），供时段生成与派单候选 */
    List<FeRsvResource> listByServiceId(Long serviceId);

    /** 编码是否已被占用 */
    boolean existsByCode(String code, Long excludeId);

    /** 新增资源 */
    Long insert(FeRsvResource resource);

    /** 整行更新资源 */
    int update(FeRsvResource resource);

    /** 逻辑删除资源 */
    int deleteById(Long id);
}
