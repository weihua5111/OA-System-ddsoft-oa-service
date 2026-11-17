package org.flowengine.hr.domain.talent.repository;

import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrCandidate;

import java.util.List;

/**
 * 候选人仓储端口。
 * 20261117-chenweihua：查询永远带 del_flag='0' 过滤；逻辑删显式 UPDATE（不用 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不用 @Version）；
 * 黑名单命中判定（手机比对 P0 hr_blacklist）与人才库沉淀由应用层。
 */
public interface HrCandidateRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    HrCandidate selectById(Long id);

    /**
     * 分页查（condition 非空字段作过滤条件：talentId 非 null、blacklistHit 非 null 精确匹配，
     * name/phone/channel 字符串 isNotBlank 精确匹配；tags JSON 整块列与 resumeUrl 不作过滤），
     * 按 create_time 倒序 + id 倒序稳定排序。condition 为 null 时不过滤。
     */
    PageResult<HrCandidate> selectPage(int pageNum, int pageSize, HrCandidate condition);

    /** 新增，返回主键 */
    Long insert(HrCandidate entity);

    /**
     * 整行更新（显式 revision 乐观锁，业务列全量 SET，null 覆盖），返回影响行数：0 表示版本冲突或已删除。
     * <b>调用方必须先读后改</b>：先 selectById 取当前行与 revision，改目标字段后回写，否则未赋值列会被置空。
     */
    int updateById(HrCandidate entity);

    /** 批量逻辑删除（显式 UPDATE del_flag，update_by 记录操作人 operator；照 B0-T7 口径），返回影响行数 */
    int deleteByIds(List<Long> ids, String operator);

    /**
     * 查应聘某职位的全部候选人（只查未删除；候选人表无 posting_id 列，
     * 借 hr_interview 两步查询：postingId→candidateIds→候选人，照 B2 selectByUserMonth 先例），
     * 按 create_time 倒序 + id 倒序稳定排序；postingId 为 null 或无面试记录返回空列表。
     */
    List<HrCandidate> selectByPostingId(Long postingId);
}
