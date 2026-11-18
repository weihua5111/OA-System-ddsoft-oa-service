package org.flowengine.hr.domain.core.repository;

import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTalentFollow;

import java.util.List;

/**
 * 人才库跟进记录仓储端口。
 * 20261117-chenweihua：查询永远带 del_flag='0' 过滤；逻辑删显式 UPDATE（不用 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不用 @Version）。
 */
public interface HrTalentFollowRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrTalentFollow selectById(Long id);

    /**
     * 分页查（condition 非空字段作过滤条件，名称类字段模糊匹配，其余精确匹配），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrTalentFollow> selectPage(int pageNum, int pageSize, HrTalentFollow condition);

    /**
     * 20261117-chenweihua B4-T4：按人才 id 集合一次查全部未删除跟进（list 聚合装配防 N+1），
     * 按 follow_time 升序 + id 升序稳定排序（前端时间线 reverse 消费）；入参空返回空列表。
     */
    List<HrTalentFollow> selectByTalentIds(List<Long> talentIds);

    /** 新增，返回主键 */
    Long insert(HrTalentFollow entity);

    /** 整行更新（显式 revision 乐观锁，业务列全量 SET），返回影响行数：0 表示版本冲突或已删除 */
    int updateById(HrTalentFollow entity);

    /** 批量逻辑删除（显式 UPDATE del_flag，update_by 记录操作人 operator；20261117-chenweihua 审查 T3 Minor#5），返回影响行数 */
    int deleteByIds(List<Long> ids, String operator);
}
