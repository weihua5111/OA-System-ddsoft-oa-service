package org.flowengine.audit.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.audit.domain.model.stat.DeficiencyCandidate;

import java.util.List;

/**
 * 跨模块只读候选聚合 + 转化回写：audit_control_test / audit_csa_item 由 BE-B 迁移与维护。
 * 本模块不建、不改这两张表结构；上游表尚不存在时由仓储层捕获异常并返回空态/跳过回写。
 */
@Mapper
public interface AuditCandidateMapper {

    @Select("SELECT id AS sourceRefId, 'TEST' AS source, 'TEST' AS sourceRefType, "
            + "COALESCE(code, control_name) AS title, control_id AS controlId, control_name AS controlName, "
            + "NULL AS riskName, NULL AS score, deficiency_id AS deficiencyId "
            + "FROM audit_control_test "
            + "WHERE COALESCE(deficiency_candidate, 0) = 1 AND deficiency_id IS NULL")
    List<DeficiencyCandidate> selectTestCandidates();

    @Select("SELECT id AS sourceRefId, 'CSA' AS source, 'CSA' AS sourceRefType, "
            + "COALESCE(question_id, item_type) AS title, NULL AS controlId, NULL AS controlName, "
            + "NULL AS riskName, score AS score, deficiency_id AS deficiencyId "
            + "FROM audit_csa_item "
            + "WHERE deficiency_id IS NULL AND COALESCE(score, 5) < 4")
    List<DeficiencyCandidate> selectCsaCandidates();

    @Select("SELECT COUNT(*) FROM audit_control_test")
    Long countTestAll();

    @Select("SELECT COUNT(*) FROM audit_csa_item")
    Long countCsaAll();

    @Update("UPDATE audit_control_test SET deficiency_id = #{deficiencyId} WHERE id = #{testId}")
    int markTestConverted(String testId, String deficiencyId);

    @Update("UPDATE audit_csa_item SET deficiency_id = #{deficiencyId}, status = 'CONVERTED' WHERE id = #{csaItemId}")
    int markCsaConverted(String csaItemId, String deficiencyId);
}
