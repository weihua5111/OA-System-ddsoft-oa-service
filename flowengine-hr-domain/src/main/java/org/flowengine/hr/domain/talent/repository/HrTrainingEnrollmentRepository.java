package org.flowengine.hr.domain.talent.repository;

import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;

import java.util.List;

/**
 * 培训报名仓储端口。
 * 20261117-chenweihua：查询永远带 del_flag='0' 过滤；逻辑删显式 UPDATE（不用 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不用 @Version）——状态机推进并发安全靠它兜底；
 * 防重口径为三键唯一 (plan_id, course_id, user_id) WHERE del_flag='0' 部分唯一索引库级兜底
 * （需求说明 (plan_id,user_id) 措辞与冻结种子「同人同计划 3 门课」冲突，以种子为准，见 V20261117_11 头注释差异 1）；
 * 报名前重查防重、completed 沉淀学分证书与 creditsSum 汇总由应用层。
 */
public interface HrTrainingEnrollmentRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrTrainingEnrollment selectById(Long id);

    /**
     * 分页查（condition 非空字段作过滤条件：planId/courseId/userId 非 null 精确匹配，
     * status 字符串 isNotBlank 精确匹配；certificate JSON 整块列与成绩/学分列不作过滤），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrTrainingEnrollment> selectPage(int pageNum, int pageSize, HrTrainingEnrollment condition);

    /** 新增，返回主键 */
    Long insert(HrTrainingEnrollment entity);

    /**
     * 整行更新（显式 revision 乐观锁，业务列全量 SET，null 覆盖），返回影响行数：0 表示版本冲突或已删除。
     * <b>调用方必须先读后改</b>：先 selectById 取当前行与 revision，改目标字段后回写，否则未赋值列会被置空。
     */
    int updateById(HrTrainingEnrollment entity);

    /** 批量逻辑删除（显式 UPDATE del_flag，update_by 记录操作人 operator；照 B0-T7 口径），返回影响行数 */
    int deleteByIds(List<Long> ids, String operator);

    /**
     * 查培训计划下全部报名（只查未删除；同人同计划可多课程，三键唯一口径；
     * 供报名防重重查与名额/完成统计消费），
     * 按 create_time 倒序 + id 倒序稳定排序；planId 为 null 返回空列表。
     */
    List<HrTrainingEnrollment> selectByPlanId(Long planId);

    /**
     * 查员工全部报名（只查未删除；跨计划跨课程；学分汇总口径：应用层对 status='completed'
     * 行的 credits 求和得 creditsSum，非完成态 credits 恒 0 不入库累加；
     * 本人自助报名/查看页面/接口侧强制本人由应用层），
     * 按 create_time 倒序 + id 倒序稳定排序；userId 为 null 返回空列表。
     */
    List<HrTrainingEnrollment> selectByUserId(Long userId);
}
