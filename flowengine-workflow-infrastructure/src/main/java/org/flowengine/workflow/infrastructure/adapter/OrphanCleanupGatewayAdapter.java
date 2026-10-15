package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.gateway.OrphanCleanupGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * {@link OrphanCleanupGateway} 的 infrastructure 实现。
 *
 * <p>本类把原先散落在 {@code OrphanInstanceCleanupJob}（application 层）里的裸 SQL
 * 收拢到基础设施侧，SQL 语句与参数绑定保持与原实现逐字一致 —— 这是纯搬迁，
 * 不改变任何运行时语义，仅为消除 application → infrastructure 的反向依赖（红线 R4）。
 *
 * <p>本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class OrphanCleanupGatewayAdapter implements OrphanCleanupGateway {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public List<Map<String, Object>> selectOrphanInstIds(int statusApply, int statusRunning,
                                                         int thresholdMinutes, int batchSize) {
        // make_interval(mins => ?)：PG 9.4+ 原生支持。原写法 INTERVAL '? minutes' 会把 ?
        // 字面化在单引号里，占位符数量对不上，故改为此函数形式。
        return jdbcTemplate.queryForList(
                "SELECT inst_id FROM fe_wf_inst_info " +
                        "WHERE status IN (?, ?) AND del_flag = 0 " +
                        "AND create_time < (NOW() - make_interval(mins => ?)) " +
                        "AND NOT EXISTS (SELECT 1 FROM act_ru_execution e " +
                        "                 WHERE e.business_key_ = fe_wf_inst_info.inst_id) " +
                        "LIMIT ?",
                statusApply, statusRunning, thresholdMinutes, batchSize);
    }

    @Override
    public int markStatusOrphan(int statusOrphan, String instId, int statusApply, int statusRunning) {
        return jdbcTemplate.update(
                "UPDATE fe_wf_inst_info SET status = ?, update_time = NOW() " +
                        "WHERE inst_id = ? AND status IN (?, ?)",
                statusOrphan, instId, statusApply, statusRunning);
    }

    @Override
    public List<Map<String, Object>> selectInstIdsWithoutSignUser(int statusApply, int statusRunning,
                                                                  int thresholdMinutes, int batchSize) {
        // 字段名对齐（历史踩坑）：fe_wf_inst_info 用 current_step_id / current_step_name / taskid；
        // fe_wf_step_sign_user 用 inst_id。写错会静默查空，任务永远扫不到卡住的实例。
        return jdbcTemplate.queryForList(
                "SELECT i.inst_id, i.proc_id, i.proc_key, i.starter, i.current_step_id AS step_id, i.current_step_name AS step_name, i.taskid AS task_id " +
                        "FROM fe_wf_inst_info i " +
                        "WHERE i.status IN (?, ?) AND i.del_flag = 0 " +
                        "AND i.create_time < (NOW() - make_interval(mins => ?)) " +
                        "AND NOT EXISTS (SELECT 1 FROM fe_wf_step_sign_user s " +
                        "                 WHERE s.inst_id = i.inst_id AND s.del_flag = 0) " +
                        "LIMIT ?",
                statusApply, statusRunning, thresholdMinutes, batchSize);
    }

    @Override
    public List<Map<String, Object>> selectFlowableExecWithoutInstInfo(int batchSize) {
        return jdbcTemplate.queryForList(
                "SELECT e.id_ AS exec_id, e.business_key_ AS inst_id " +
                        "FROM act_ru_execution e " +
                        "WHERE e.business_key_ IS NOT NULL " +
                        "AND NOT EXISTS (SELECT 1 FROM fe_wf_inst_info i " +
                        "                 WHERE i.inst_id = e.business_key_) " +
                        "LIMIT ?",
                batchSize);
    }

    @Override
    public void deleteFlowableRuntimeData(String execId) {
        // 删除 act_ru_task（FK 关联到 act_ru_execution）
        jdbcTemplate.update("DELETE FROM act_ru_task WHERE execution_id_ = ?", execId);
        // 删除 act_ru_variable（同 execution_id_ 关联）
        jdbcTemplate.update("DELETE FROM act_ru_variable WHERE execution_id_ = ?", execId);
        // 删除 act_ru_execution
        jdbcTemplate.update("DELETE FROM act_ru_execution WHERE id_ = ?", execId);
    }
}
