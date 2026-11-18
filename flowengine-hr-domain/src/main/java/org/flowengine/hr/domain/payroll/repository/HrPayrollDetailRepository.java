package org.flowengine.hr.domain.payroll.repository;

import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;

import java.util.List;

/**
 * 薪酬核算明细仓储端口。
 * 20261117-chenweihua：查询永远带 del_flag='0' 过滤；逻辑删显式 UPDATE（不用 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不用 @Version）——签收/重算并发安全靠它兜底；
 * 工资条=本人明细+计税过程（hr:pay:payslip 本人强制，越权防护由应用层承接）。
 */
public interface HrPayrollDetailRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrPayrollDetail selectById(Long id);

    /**
     * 分页查（condition 非空字段作精确匹配过滤；JSON 整块列不作过滤），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrPayrollDetail> selectPage(int pageNum, int pageSize, HrPayrollDetail condition);

    /** 新增，返回主键 */
    Long insert(HrPayrollDetail entity);

    /**
     * 整行更新（显式 revision 乐观锁，业务列全量 SET，null 覆盖），返回影响行数：0 表示版本冲突或已删除。
     * <b>调用方必须先读后改</b>：先 selectById 取当前行与 revision，改目标字段后回写，否则未赋值列会被置空。
     */
    int updateById(HrPayrollDetail entity);

    /** 批量逻辑删除（显式 UPDATE del_flag，update_by 记录操作人 operator；照 B0-T7 口径），返回影响行数 */
    int deleteByIds(List<Long> ids, String operator);

    /**
     * 查核算单下全部逐人明细（只查未删除；run_id+user_id 部分唯一索引保证每人至多一条），
     * 按 id 升序稳定排序（生成顺序）；runId 为 null 返回空列表。
     */
    List<HrPayrollDetail> selectByRunId(Long runId);

    /**
     * 工资条本人查询：查员工在指定核算月份的全部明细（只查未删除；明细表无 month 列，
     * 实现先按 month 查未删除核算单 id 集合再 IN 过滤，两步均带 del_flag='0'），
     * 按 run_id 倒序 + id 升序稳定排序（雪花 run_id 近似时间倒序）；任一参数空白/null 返回空列表。
     */
    List<HrPayrollDetail> selectByUserMonth(Long userId, String month);

    /**
     * 工资条本人全月份查询（B4-T2，mine month 空=全部月份）：查员工全部未删除明细，
     * 按 run_id 倒序 + id 升序稳定排序（雪花 run_id 近似时间倒序）；userId 为 null 返回空列表。
     * draft run 骨架/孤儿明细的排除由应用层按 run 状态过滤（myPayslips 既有口径），本端口不桥接 run 表。
     */
    List<HrPayrollDetail> selectByUser(Long userId);
}
