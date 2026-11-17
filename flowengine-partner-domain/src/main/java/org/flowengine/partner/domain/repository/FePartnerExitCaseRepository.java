package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerExitCase;
import org.flowengine.partner.domain.query.FePartnerExitCaseQuery;

import java.util.Collection;
import java.util.List;

/**
 * 退出案件仓储端口（契约 05 卷 §5.8 专项族 exit）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 读面补充按 partnerId/status/type/keyword 过滤（exit 无 owner 列，不做三档收敛）。
 */
public interface FePartnerExitCaseRepository {

    /** 分页（条件过滤） */
    PageResult<FePartnerExitCase> selectPage(int pageNum, int pageSize, FePartnerExitCaseQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerExitCase selectById(Long id);

    /** 查指定伙伴的全部退出案件（只查未删除），供 hasActiveExit 查重门禁 */
    List<FePartnerExitCase> selectByPartnerId(Long partnerId);

    /** 新增，返回主键 */
    Long insert(FePartnerExitCase entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerExitCase entity);

    /** 逻辑删（del_flag 置 1），返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}