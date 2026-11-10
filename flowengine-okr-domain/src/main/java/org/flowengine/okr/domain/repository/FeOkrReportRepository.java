package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.entity.FeOkrReport;

import java.time.LocalDate;
import java.util.List;

/**
 * 20261110-chenweihua：OKR 报告仓储端口（日报 / 周报 / 月报 / 复盘）。
 *
 * <p>读侧一律排除已软删行；写侧的审计列（create_by / create_time）由应用层显式赋值 ——
 * 本表不是 BaseEntity 体系，公共字段填充不生效，这是 OKR 域的统一做法。
 */
public interface FeOkrReportRepository {

    /** 主键查（仅未删除）。 */
    FeOkrReport selectById(Long id);

    /**
     * 某归属对象的全部报告，按周期倒序（新报告在前）。
     * 可见性由调用方按源对象断言，这里不加数据范围过滤 —— 与 fe_okr_relation 一致。
     */
    List<FeOkrReport> selectBySource(String sourceType, Long sourceId);

    /** 同一对象 + 同一类型 + 同一周期是否已有报告（应用层预检，DB 唯一索引兜底并发）。 */
    boolean existsPeriod(String sourceType, Long sourceId, String reportType, LocalDate periodStart);

    /** 同一对象在本周期是否已有复盘报告（复盘按周期判重，不看成文日期）。 */
    boolean existsReviewCycle(String sourceType, Long sourceId, Long cycleId);

    Long insert(FeOkrReport report);

    int update(FeOkrReport report);

    /** 按主键软删。 */
    int deleteById(Long id);
}
