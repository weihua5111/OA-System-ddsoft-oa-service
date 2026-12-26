package org.flowengine.audit.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;
import org.flowengine.audit.domain.model.stat.CoverageGroup;
import org.flowengine.audit.domain.model.stat.CountGroup;
import org.flowengine.audit.domain.model.stat.HeatmapCell;
import org.flowengine.audit.domain.model.stat.TrendPoint;
import org.flowengine.audit.domain.model.stat.UncoveredRisk;

import java.util.List;

/**
 * 内控看板读模型统计 SQL（只读聚合）。
 *
 * <p>口径：全部过滤 `is_deleted = 0`；风险排除 `CANCELLED`，控制排除 `INVALID`。
 * 分组取值可能为 NULL，统一 `COALESCE` 兜底；分组计数走数据库侧 GROUP BY。
 * 列名在固有/剩余两套之间固定映射，不做外部字符串拼接，避免注入。
 */
@Mapper
public interface AuditDashboardStatMapper {

    // ---------- 风险 ----------

    @Select("SELECT COUNT(*) FROM audit_risk WHERE is_deleted = 0 AND status <> 'CANCELLED'")
    Long countRisks();

    @Select("SELECT COUNT(*) FROM audit_risk WHERE is_deleted = 0 AND status IN ('ASSESSED','ACTIVE','CLOSED')")
    Long countAssessedRisks();

    @Select("SELECT COUNT(*) FROM audit_risk WHERE is_deleted = 0 AND status <> 'CANCELLED' AND risk_level = #{level}")
    Long countRisksByLevel(@Param("level") String level);

    @Select("SELECT COUNT(*) FROM audit_risk_assess WHERE is_deleted = 0")
    Long countAssessRecords();

    // ---------- 控制 ----------

    @Select("SELECT COUNT(*) FROM audit_control WHERE is_deleted = 0 AND status <> 'INVALID'")
    Long countControls();

    @Select("SELECT COUNT(*) FROM audit_control WHERE is_deleted = 0 AND status <> 'INVALID' AND is_key = 1")
    Long countKeyControls();

    @Select("SELECT COUNT(*) FROM audit_control WHERE is_deleted = 0 AND status <> 'INVALID' "
            + "AND operating_effectiveness <> 'NONE'")
    Long countTestedControls();

    @Select("SELECT COUNT(*) FROM audit_control WHERE is_deleted = 0 AND status <> 'INVALID' "
            + "AND operating_effectiveness = 'EFFECTIVE'")
    Long countEffectiveControls();

    // ---------- RCM ----------

    @Select("SELECT COUNT(*) FROM audit_rcm WHERE is_deleted = 0")
    Long countRcm();

    @Select("SELECT COUNT(*) FROM audit_rcm WHERE is_deleted = 0 AND status = #{status}")
    Long countRcmByStatus(@Param("status") String status);

    @Select("SELECT version_no FROM audit_rcm WHERE is_deleted = 0 AND status = 'PUBLISHED' "
            + "ORDER BY published_at DESC NULLS LAST, version_no DESC LIMIT 1")
    Integer latestPublishedRcmVersion();

    // ---------- 缺陷 ----------

    @Select("SELECT COUNT(*) FROM audit_deficiency WHERE is_deleted = 0")
    Long countDeficiencies();

    @Select("SELECT COUNT(*) FROM audit_deficiency WHERE is_deleted = 0 AND level = #{level}")
    Long countDeficienciesByLevel(@Param("level") String level);

    @Select("SELECT COUNT(*) FROM audit_deficiency WHERE is_deleted = 0 AND status = #{status}")
    Long countDeficienciesByStatus(@Param("status") String status);

    @Select("SELECT COUNT(*) FROM audit_deficiency WHERE is_deleted = 0 AND is_overdue = 1")
    Long countOverdueDeficiencies();

    @Select("SELECT level AS key_value, COUNT(*) AS cnt FROM audit_deficiency WHERE is_deleted = 0 GROUP BY level")
    List<CountGroup> deficiencyGroupByLevel();

    @Select("SELECT COALESCE(source,'') AS key_value, COUNT(*) AS cnt FROM audit_deficiency WHERE is_deleted = 0 GROUP BY source")
    List<CountGroup> deficiencyGroupBySource();

    @Select("SELECT COALESCE(org_name,'(未填单位)') AS key_value, COUNT(*) AS cnt FROM audit_deficiency WHERE is_deleted = 0 GROUP BY org_name")
    List<CountGroup> deficiencyGroupByOrg();

    @Select("SELECT COALESCE(status,'') AS key_value, COUNT(*) AS cnt FROM audit_deficiency WHERE is_deleted = 0 GROUP BY status")
    List<CountGroup> deficiencyGroupByStatus();

    // ---------- CSA ----------

    @Select("SELECT COUNT(*) FROM audit_csa_scheme WHERE is_deleted = 0")
    Long countCsaSchemes();

    @Select("SELECT COUNT(*) FROM audit_csa_task WHERE is_deleted = 0")
    Long countCsaTasks();

    @Select("SELECT COUNT(*) FROM audit_csa_task WHERE is_deleted = 0 AND submitted_at IS NOT NULL")
    Long countCsaTasksDone();

    // ---------- SoD ----------

    @Select("SELECT COUNT(*) FROM audit_sod_conflict WHERE is_deleted = 0 AND status = #{status}")
    Long countSodConflictsByStatus(@Param("status") String status);

    // ---------- 认证 ----------

    @Select("SELECT COUNT(DISTINCT control_id) FROM audit_cert_control WHERE is_deleted = 0 "
            + "AND assessment = 'COMPLIANT' AND control_id IS NOT NULL")
    Long countCertCompliantControls();

    @Select("SELECT COUNT(*) FROM audit_cert_control WHERE is_deleted = 0")
    Long countCertControlEntries();

    // ---------- 外审发现 ----------

    @Select("SELECT COUNT(*) FROM audit_external_finding WHERE is_deleted = 0")
    Long countExternalFindings();

    @Select("SELECT COUNT(*) FROM audit_external_finding WHERE is_deleted = 0 AND status IN ('OPEN','RECTIFYING')")
    Long countExternalOpenFindings();

    // ---------- 热力图 ----------

    @Select("SELECT inherent_likelihood AS likelihood, inherent_impact AS impact, COUNT(*) AS cnt FROM audit_risk "
            + "WHERE is_deleted = 0 AND status <> 'CANCELLED' GROUP BY inherent_likelihood, inherent_impact")
    List<HeatmapCell> heatmapInherent();

    @Select("SELECT residual_likelihood AS likelihood, residual_impact AS impact, COUNT(*) AS cnt FROM audit_risk "
            + "WHERE is_deleted = 0 AND status <> 'CANCELLED' GROUP BY residual_likelihood, residual_impact")
    List<HeatmapCell> heatmapResidual();

    // ---------- 覆盖率 ----------

    @Select("SELECT COALESCE(r.dimension,'') AS dimension, COUNT(*) AS total_risks, "
            + "COUNT(c.risk_id) AS covered_risks "
            + "FROM audit_risk r LEFT JOIN (SELECT DISTINCT risk_id FROM audit_rcm_item WHERE is_deleted = 0) c "
            + "ON c.risk_id = r.id "
            + "WHERE r.is_deleted = 0 AND r.status <> 'CANCELLED' GROUP BY r.dimension")
    List<CoverageGroup> coverageByDimension();

    @Select("SELECT r.id AS id, r.code AS code, r.name AS name, r.risk_level AS risk_level, r.dimension AS dimension "
            + "FROM audit_risk r WHERE r.is_deleted = 0 AND r.status <> 'CANCELLED' "
            + "AND r.id NOT IN (SELECT DISTINCT risk_id FROM audit_rcm_item WHERE is_deleted = 0) "
            + "ORDER BY r.code LIMIT #{limit}")
    List<UncoveredRisk> listUncoveredRisks(@Param("limit") int limit);

    // ---------- 趋势 ----------

    @Select("SELECT TO_CHAR(assessed_at,'YYYY-MM') AS period, COUNT(*) AS risk_assess FROM audit_risk_assess "
            + "WHERE is_deleted = 0 GROUP BY TO_CHAR(assessed_at,'YYYY-MM')")
    List<TrendPoint> trendAssessments();

    @Select("SELECT TO_CHAR(created_at,'YYYY-MM') AS period, COUNT(*) AS control_test FROM audit_control_test "
            + "WHERE is_deleted = 0 GROUP BY TO_CHAR(created_at,'YYYY-MM')")
    List<TrendPoint> trendControlTests();

    @Select("SELECT TO_CHAR(created_at,'YYYY-MM') AS period, COUNT(*) AS deficiency_new FROM audit_deficiency "
            + "WHERE is_deleted = 0 GROUP BY TO_CHAR(created_at,'YYYY-MM')")
    List<TrendPoint> trendDeficiencyNew();

    @Select("SELECT TO_CHAR(closed_at,'YYYY-MM') AS period, COUNT(*) AS deficiency_closed FROM audit_deficiency "
            + "WHERE is_deleted = 0 AND closed_at IS NOT NULL GROUP BY TO_CHAR(closed_at,'YYYY-MM')")
    List<TrendPoint> trendDeficiencyClosed();

    @Select("SELECT TO_CHAR(submitted_at,'YYYY-MM') AS period, COUNT(*) AS csa_done FROM audit_csa_task "
            + "WHERE is_deleted = 0 AND submitted_at IS NOT NULL GROUP BY TO_CHAR(submitted_at,'YYYY-MM')")
    List<TrendPoint> trendCsaDone();
}
