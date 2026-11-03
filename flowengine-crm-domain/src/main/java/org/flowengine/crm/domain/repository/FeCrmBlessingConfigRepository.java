package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.entity.FeCrmBlessingConfig;

/**
 * 自动祝福配置仓储端口（BP-07）。
 *
 * <p>20261102-chenweihua：领域层只认端口（规范 R1/R2/R4）；
 * 实现落在基础设施侧，用 MyBatis-Plus 的条件构造器查询，零 XML、零裸 SQL。
 */
public interface FeCrmBlessingConfigRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FeCrmBlessingConfig selectById(Long id);

    /** 按配置类型查（只查未删除），不存在返回 null */
    FeCrmBlessingConfig selectByKind(String configKind);

    /** 新增，返回主键 */
    Long insert(FeCrmBlessingConfig entity);

    /** 整行更新，返回影响行数 */
    int update(FeCrmBlessingConfig entity);
}
