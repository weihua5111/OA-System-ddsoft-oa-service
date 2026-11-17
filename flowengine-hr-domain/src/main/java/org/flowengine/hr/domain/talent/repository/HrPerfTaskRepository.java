package org.flowengine.hr.domain.talent.repository;

import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfTask;

import java.util.List;

/**
 * 绩效任务仓储端口。
 * 20261117-chenweihua：查询永远带 del_flag='0' 过滤；逻辑删显式 UPDATE（不用 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不用 @Version）——自评→上级评→校准→确认
 * 状态机推进并发安全靠它兜底；同期间同人生成去重与 gradeOf 阈值判定由应用层。
 */
public interface HrPerfTaskRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrPerfTask selectById(Long id);

    /**
     * 分页查（condition 非空字段作过滤条件：planId/userId 非 null 精确匹配，
     * period/grade/status 字符串 isNotBlank 精确匹配（grade 空串=未评不作过滤）；
     * items JSON 整块列与得分/okrRef 列不作过滤），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrPerfTask> selectPage(int pageNum, int pageSize, HrPerfTask condition);

    /** 新增，返回主键 */
    Long insert(HrPerfTask entity);

    /**
     * 整行更新（显式 revision 乐观锁，业务列全量 SET，null 覆盖），返回影响行数：0 表示版本冲突或已删除。
     * <b>调用方必须先读后改</b>：先 selectById 取当前行与 revision，改目标字段后回写，否则未赋值列会被置空。
     */
    int updateById(HrPerfTask entity);

    /** 批量逻辑删除（显式 UPDATE del_flag，update_by 记录操作人 operator；照 B0-T7 口径），返回影响行数 */
    int deleteByIds(List<Long> ids, String operator);

    /**
     * 查绩效方案下全部任务（只查未删除；逐人逐期间；供生成去重重查与校准页消费），
     * 按 create_time 倒序 + id 倒序稳定排序；planId 为 null 返回空列表。
     */
    List<HrPerfTask> selectByPlanId(Long planId);

    /**
     * 查员工全部绩效任务（只查未删除；跨方案跨期间；本人自助查看页面/接口侧强制本人由应用层），
     * 按 create_time 倒序 + id 倒序稳定排序；userId 为 null 返回空列表。
     */
    List<HrPerfTask> selectByUserId(Long userId);
}
