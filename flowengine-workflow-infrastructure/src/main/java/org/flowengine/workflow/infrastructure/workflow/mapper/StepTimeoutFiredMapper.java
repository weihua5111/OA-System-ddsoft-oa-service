package org.flowengine.workflow.infrastructure.workflow.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepTimeoutFiredPO;

import java.util.List;

/**
 * 步骤超时附加操作的幂等标记与候选扫描。
 *
 * <p>只做两件事：批量取「已超时且配置了 stepTimeOut 附加操作」的当前步骤，
 * 以及抢占式写入触发标记。业务触发由 application 层负责。
 */
@Mapper
public interface StepTimeoutFiredMapper {

    /**
     * 扫描超时的当前步骤。
     *
     * <p>口径：
     * <ul>
     *   <li>限办时间取步骤设置 limitTime（单位：小时），按步骤接收时间起算；</li>
     *   <li>只看未办理、未软删、实例未办结/未终止的当前步骤；</li>
     *   <li>只取确实配置了 stepTimeOut 附加操作的步骤，避免无意义占位；</li>
     *   <li>按实例版本精确匹配步骤配置，避免旧版本配置误触发；</li>
     *   <li>已触发过的不重复扫描；单次限量，避免长事务与大结果集。</li>
     * </ul>
     */
    @Select("SELECT s.inst_id AS instId, s.step_id AS stepId, s.step_name AS stepName, " +
            "s.receive_time AS receiveTime, ss.limit_time AS limitTime " +
            "FROM fe_wf_inst_step s " +
            "JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            "JOIN fe_wf_step_setting_legacy ss ON ss.step_id = s.step_id " +
            "  AND ss.model_id = COALESCE(NULLIF(CAST(i.proc_definition_db_id AS text), ''), i.proc_id, i.proc_key) " +
            "  AND ss.proc_version = i.proc_version " +
            "WHERE s.deal_time IS NULL AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "  AND COALESCE(i.status, 0) NOT IN (3, 9) " +
            "  AND ss.limit_time IS NOT NULL AND ss.limit_time > 0 " +
            "  AND ss.attach_config IS NOT NULL AND CAST(ss.attach_config AS text) LIKE '%stepTimeOut%' " +
            "  AND s.receive_time IS NOT NULL " +
            "  AND COALESCE(" +
            "        CASE WHEN ss.limit_time_cal_mode = 'submitTime' THEN (" +
            "          SELECT MAX(prev.deal_time) FROM fe_wf_inst_step prev " +
            "          WHERE prev.inst_id = s.inst_id AND prev.sort_no < s.sort_no " +
            "            AND prev.deal_time IS NOT NULL" +
            "        ) END, s.receive_time) " +
            "      <= CURRENT_TIMESTAMP - (ss.limit_time * INTERVAL '1 hour') " +
            "  AND NOT EXISTS (SELECT 1 FROM fe_wf_step_timeout_fired f " +
            "                  WHERE f.inst_id = s.inst_id AND f.step_id = s.step_id) " +
            "ORDER BY s.receive_time ASC LIMIT 200")
    List<StepTimeoutFiredPO> selectTimeoutCandidates();

    /** 抢占触发标记；返回 1 表示抢到，0 表示其它线程/实例已抢先。 */
    @Insert("INSERT INTO fe_wf_step_timeout_fired(inst_id, step_id, fired_at) " +
            "VALUES(#{instId}, #{stepId}, CURRENT_TIMESTAMP) " +
            "ON CONFLICT (inst_id, step_id) DO NOTHING")
    int insertIfAbsent(@Param("instId") String instId, @Param("stepId") String stepId);
}
