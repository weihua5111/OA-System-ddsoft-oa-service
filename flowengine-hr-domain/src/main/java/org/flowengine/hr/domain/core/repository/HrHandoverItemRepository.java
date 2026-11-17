package org.flowengine.hr.domain.core.repository;

import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHandoverItem;

import java.util.List;

/**
 * 离职交接项（离职单子表）仓储端口。
 * 20261117-chenweihua：查询永远带 del_flag='0' 过滤；逻辑删显式 UPDATE（不用 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不用 @Version）。
 */
public interface HrHandoverItemRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrHandoverItem selectById(Long id);

    /**
     * 分页查（condition 非空字段作过滤条件，名称类字段模糊匹配，其余精确匹配），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrHandoverItem> selectPage(int pageNum, int pageSize, HrHandoverItem condition);

    /** 新增，返回主键 */
    Long insert(HrHandoverItem entity);

    /** 整行更新（显式 revision 乐观锁，业务列全量 SET），返回影响行数：0 表示版本冲突或已删除 */
    int updateById(HrHandoverItem entity);

    /** 批量逻辑删除（显式 UPDATE del_flag，update_by 记录操作人 operator；20261117-chenweihua 审查 T3 Minor#5），返回影响行数 */
    int deleteByIds(List<Long> ids, String operator);

    /** 查离职单全部交接项（只查未删除，按 id 升序）—— T6 离职生效交接门禁 */
    List<HrHandoverItem> selectByOffboardingId(Long offboardingId);
}
