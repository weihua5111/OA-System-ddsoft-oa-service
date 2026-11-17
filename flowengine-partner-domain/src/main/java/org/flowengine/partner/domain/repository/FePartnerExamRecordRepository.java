package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerExamRecord;
import org.flowengine.partner.domain.query.FePartnerExamRecordQuery;

import java.util.Collection;
import java.util.List;

/**
 * 考试记录仓储端口（契约 05 卷 §5.5 专项族 training / 附录 A.100.12）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * selectByPartnerAndCourse 供考试次数累加与已通过判定；selectAlive 供指标统计。
 */
public interface FePartnerExamRecordRepository {

    /** 分页（Query 非空字段裁剪） */
    PageResult<FePartnerExamRecord> selectPage(int pageNum, int pageSize, FePartnerExamRecordQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerExamRecord selectById(Long id);

    /** 某伙伴某课程的全部考试记录（attempt 累加 + 已通过判定） */
    List<FePartnerExamRecord> selectByPartnerAndCourse(Long partnerId, Long courseId);

    /** 全部未删除考试记录（不分页，供培训指标统计） */
    List<FePartnerExamRecord> selectAlive();

    /** 新增，返回主键 */
    Long insert(FePartnerExamRecord entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerExamRecord entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}