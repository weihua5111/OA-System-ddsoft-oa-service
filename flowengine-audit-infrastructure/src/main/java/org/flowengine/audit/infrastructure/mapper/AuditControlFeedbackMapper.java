package org.flowengine.audit.infrastructure.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;

/**
 * 控制测试结论回写 audit_control 有效性字段（仅回写 design/operating_effectiveness、last_test_at、next_test_at，
 * 不改动控制档案其他字段；缺陷台账由 BE-C 模块维护）。
 */
@Mapper
public interface AuditControlFeedbackMapper {

    @Update("UPDATE audit_control SET design_effectiveness = #{effectiveness}, last_test_at = now(), "
            + "updated_at = now() WHERE id = #{controlId} AND is_deleted = 0")
    int updateDesignEffectiveness(@Param("controlId") String controlId, @Param("effectiveness") String effectiveness);

    @Update("UPDATE audit_control SET operating_effectiveness = #{effectiveness}, last_test_at = now(), "
            + "updated_at = now() WHERE id = #{controlId} AND is_deleted = 0")
    int updateOperatingEffectiveness(@Param("controlId") String controlId, @Param("effectiveness") String effectiveness);

    @Update("UPDATE audit_control SET next_test_at = #{nextTestAt}, updated_at = now() "
            + "WHERE id = #{controlId} AND is_deleted = 0")
    int updateNextTestAt(@Param("controlId") String controlId, @Param("nextTestAt") LocalDate nextTestAt);
}
