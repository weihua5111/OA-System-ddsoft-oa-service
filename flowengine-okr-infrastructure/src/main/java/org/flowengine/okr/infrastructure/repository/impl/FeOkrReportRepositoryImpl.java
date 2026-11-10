package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.okr.domain.entity.FeOkrReport;
import org.flowengine.okr.domain.enums.ReportTypeEnum;
import org.flowengine.okr.domain.repository.FeOkrReportRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrReportMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrReportPO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrReportConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * OKR 报告仓储实现。
 * 20261110-chenweihua：读一律带 del_flag='0'，删除走软删，与模块内其它仓储实现同构。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrReportRepositoryImpl implements FeOkrReportRepository {

    private final FeOkrReportMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    /** 复盘判重只看 report_type=review 的行，取值走枚举，避免这里与领域侧各写一份串 */
    private static final String REVIEW_TYPE = ReportTypeEnum.REVIEW.getCode();

    @Override
    public FeOkrReport selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrReportPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrReportPO::getId, id)
                .eq(FeOkrReportPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrReportConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrReport> selectBySource(String sourceType, Long sourceId) {
        if (sourceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrReportPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrReportPO::getSourceType, sourceType)
                .eq(FeOkrReportPO::getSourceId, sourceId)
                .eq(FeOkrReportPO::getDelFlag, NOT_DELETED)
                // 报告按周期倒序：刚写的报告在最前面，与打卡日历的读法一致。
                // period_start 同一天可能有多条（日报 + 周报），再按雪花 id 倒序兜底，顺序稳定
                .orderByDesc(FeOkrReportPO::getPeriodStart)
                .orderByDesc(FeOkrReportPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrReportConverter::toDomain).toList();
    }

    @Override
    public boolean existsPeriod(String sourceType, Long sourceId, String reportType, LocalDate periodStart) {
        if (sourceId == null || periodStart == null) {
            return false;
        }
        LambdaQueryWrapper<FeOkrReportPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrReportPO::getSourceType, sourceType)
                .eq(FeOkrReportPO::getSourceId, sourceId)
                .eq(FeOkrReportPO::getReportType, reportType)
                .eq(FeOkrReportPO::getPeriodStart, periodStart)
                .eq(FeOkrReportPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper) != null;
    }

    @Override
    public boolean existsReviewCycle(String sourceType, Long sourceId, Long cycleId) {
        if (sourceId == null || cycleId == null) {
            return false;
        }
        LambdaQueryWrapper<FeOkrReportPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrReportPO::getSourceType, sourceType)
                .eq(FeOkrReportPO::getSourceId, sourceId)
                .eq(FeOkrReportPO::getCycleId, cycleId)
                .eq(FeOkrReportPO::getReportType, REVIEW_TYPE)
                .eq(FeOkrReportPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper) != null;
    }

    @Override
    public Long insert(FeOkrReport report) {
        FeOkrReportPO po = FeOkrReportConverter.toPO(report);
        mapper.insert(po);
        // 回填雪花主键：调用方（应用服务）要把 id 返给前端做后续编辑，不回填就只能再查一次
        report.setId(po.getId());
        return po.getId();
    }

    @Override
    public int update(FeOkrReport report) {
        // 20261110-chenweihua：这里不用模块里常见的 mapper.updateById —— 它的字段策略会跳过 null，
        // 而报告的 KPTP 五段允许被清空（把 Problem 那段删干净是常态编辑）。
        // 跳过 null 会让「清空」在界面上看着成功了、实际没落库，属于会骗人的写路径。
        // 因此显式列全可改字段，null 也照样写回列上。
        LambdaUpdateWrapper<FeOkrReportPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrReportPO::getId, report.getId())
                .eq(FeOkrReportPO::getDelFlag, NOT_DELETED)
                .set(FeOkrReportPO::getPeriodStart, report.getPeriodStart())
                .set(FeOkrReportPO::getKeepText, report.getKeepText())
                .set(FeOkrReportPO::getProblemText, report.getProblemText())
                .set(FeOkrReportPO::getTryText, report.getTryText())
                .set(FeOkrReportPO::getUnfinishedText, report.getUnfinishedText())
                .set(FeOkrReportPO::getPlanText, report.getPlanText())
                .set(FeOkrReportPO::getConfidence, report.getConfidence())
                .set(FeOkrReportPO::getStatus, report.getStatus())
                .set(FeOkrReportPO::getUpdateBy, report.getUpdateBy())
                .set(FeOkrReportPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeOkrReportPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrReportPO::getId, id)
                .eq(FeOkrReportPO::getDelFlag, NOT_DELETED)
                .set(FeOkrReportPO::getDelFlag, DELETED)
                .set(FeOkrReportPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
