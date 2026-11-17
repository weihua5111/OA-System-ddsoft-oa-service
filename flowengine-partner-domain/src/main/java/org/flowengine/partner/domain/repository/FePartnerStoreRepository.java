package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStore;

import java.util.Collection;

/**
 * 门店档案仓储端口（契约 03 卷通用资源 store / 附录 A.47，owner 档）。
 * 20261116-chenweihua：桥接简化形状，通用 CRUD；与专项终端门店（channel/store）是两个资源。
 */
public interface FePartnerStoreRepository {

    /** 分页（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerStore> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                    String keyword, String status, String sort, String orderDirection);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerStore selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerStore entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerStore entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}