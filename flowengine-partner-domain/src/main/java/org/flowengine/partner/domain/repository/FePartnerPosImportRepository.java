package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPosImport;
import org.flowengine.partner.domain.query.FePartnerPosImportQuery;

import java.util.Collection;

/**
 * POS 导入记录仓储端口（契约 04 卷通用资源 posImport / 附录 A.54，owner 档）。
 * 20261116-chenweihua：owner/dept 范围由应用服务收敛到 query.ownerId/deptId 后传入。
 */
public interface FePartnerPosImportRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerPosImport> selectPage(int pageNum, int pageSize, FePartnerPosImportQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerPosImport selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerPosImport entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerPosImport entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
