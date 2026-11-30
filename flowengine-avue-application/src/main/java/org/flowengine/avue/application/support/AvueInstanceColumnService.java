package org.flowengine.avue.application.support;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 3-C）
 * <p>
 * 行为 C 下业务行随流程流转，表格要显示"流程状态/当前处理人"。这些数据在流程侧，
 * 但本服务只做查询与合并：一次批量 IN 拿回本页全部实例的状态，
 * 不做任何状态回写、不监听流程事件——流转与回写是原系统流程引擎的既有职责。
 * <p>
 * 只读 fe_wf_* 业务表（项目自有），不触碰 act_* 运行时表。
 */
@Service
@RequiredArgsConstructor
public class AvueInstanceColumnService {

    private final JdbcTemplate jdbcTemplate;

    /**
     * 批量查实例状态
     *
     * @param instIds 本页业务行的 inst_id（去重、去空）
     * @return instId → {status, currentStepName, currentHandler}，查不到的实例不在 map 中
     */
    public Map<String, InstanceState> batchQuery(List<String> instIds) {
        Map<String, InstanceState> result = new HashMap<>();
        if (instIds == null || instIds.isEmpty()) {
            return result;
        }
        Set<String> ids = new HashSet<>(instIds);
        ids.removeIf(id -> id == null || id.isBlank());
        if (ids.isEmpty()) {
            return result;
        }
        // 一次 IN 查全部实例状态，避免逐行查询（N+1）
        String placeholders = String.join(",", ids.stream().map(s -> "?").toArray(String[]::new));
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT inst_id, status, current_step_name, starter FROM fe_wf_inst_info "
                        // 20261130-chenweihua：软删除实例不参与业务表格的流程状态/处理人补全
                        + "WHERE inst_id IN (" + placeholders + ") AND del_flag = 0 "
                        + "AND (delete_status = 0 OR delete_status IS NULL)", ids.toArray());
        for (Map<String, Object> row : rows) {
            String instId = str(row.get("inst_id"));
            if (instId == null) {
                continue;
            }
            result.put(instId, new InstanceState(str(row.get("status")), str(row.get("current_step_name"))));
        }
        // 当前处理人：取每个实例最新一条已接收步骤的处理人
        List<Map<String, Object>> steps = jdbcTemplate.queryForList(
                "SELECT inst_id, deal_user FROM fe_wf_inst_step WHERE inst_id IN ("
                        + placeholders + ") AND del_flag = 0 ORDER BY inst_id, sort_no DESC", ids.toArray());
        for (Map<String, Object> step : steps) {
            String instId = str(step.get("inst_id"));
            InstanceState state = result.get(instId);
            if (state != null && state.getCurrentHandler() == null) {
                state.setCurrentHandler(str(step.get("deal_user")));
            }
        }
        return result;
    }

    private String str(Object value) {
        return value == null ? null : value.toString();
    }

    /**
     * 实例状态快照
     */
    public static class InstanceState {

        private final String status;
        private final String currentStepName;
        private String currentHandler;

        public InstanceState(String status, String currentStepName) {
            this.status = status;
            this.currentStepName = currentStepName;
        }

        public String getStatus() {
            return status;
        }

        public String getCurrentStepName() {
            return currentStepName;
        }

        public String getCurrentHandler() {
            return currentHandler;
        }

        public void setCurrentHandler(String currentHandler) {
            this.currentHandler = currentHandler;
        }
    }
}
