package org.flowengine.hr.domain.core.repository;

import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHeadcount;

import java.util.List;

/**
 * 人事编制（部门×岗位×年度）仓储端口。
 * 20261117-chenweihua：查询永远带 del_flag='0' 过滤；逻辑删显式 UPDATE（不用 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不用 @Version）。
 */
public interface HrHeadcountRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrHeadcount selectById(Long id);

    /**
     * 分页查（condition 非空字段作过滤条件，名称类字段模糊匹配，其余精确匹配），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrHeadcount> selectPage(int pageNum, int pageSize, HrHeadcount condition);

    /** 新增，返回主键 */
    Long insert(HrHeadcount entity);

    /** 整行更新（显式 revision 乐观锁，业务列全量 SET），返回影响行数：0 表示版本冲突或已删除 */
    int updateById(HrHeadcount entity);

    /** 批量逻辑删除（显式 UPDATE del_flag，update_by 记录操作人 operator；20261117-chenweihua 审查 T3 Minor#5），返回影响行数 */
    int deleteByIds(List<Long> ids, String operator);

    /** 按部门×岗位×年度查（与部分唯一索引 uk_hr_headcount 同口径），不存在返回 null */
    HrHeadcount selectByDeptPostYear(Long deptId, Long postId, Integer year);
}
