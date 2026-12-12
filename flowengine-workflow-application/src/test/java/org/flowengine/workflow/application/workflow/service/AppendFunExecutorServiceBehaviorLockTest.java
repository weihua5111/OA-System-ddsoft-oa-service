package org.flowengine.workflow.application.workflow.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.flowengine.database.service.IDatabaseConnService;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link AppendFunExecutorService} 行为锁定测试（AD-002 第十一批端口化先行）。
 *
 * <p>端口化前锁住现状：writeLog 的落库字段集（IdWorker 主键/processInstanceId/
 * stepInstanceId 空串兜底/operator system 兜底/action APPEND_ 大写前缀/
 * comment 成功失败前缀与 180 字截断/extraData 四键 JSON 与 500 字截断/operateTime）、
 * instId 空白短路、未知事件不落日志、SQL 校验文案与顺序（空内容/多语句/非 DML）、
 * 结尾分号剥离与主库执行成功摘要、写日志异常吞掉不中断流程。
 * 端口化只允许把 ProcessOperateLogMapper.insertSafe 换成
 * ProcessOperateLogRepository.insertSafe（同一显式列集自定义 SQL），断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AppendFunExecutorService 行为锁定")
@Tag("dev")
class AppendFunExecutorServiceBehaviorLockTest {

    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "step-001";
    private static final String USER_ID = "1001";
    private static final String TRIGGER = "submit";

    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private ProcessOperateLogMapper processOperateLogMapper;
    @Mock
    private IDatabaseConnService databaseConnService;
    @Mock
    private DatabasePasswordEncryptor databasePasswordEncryptor;

    @InjectMocks
    private AppendFunExecutorService service;

    private ProcessOperateLogPO captureLog() {
        ArgumentCaptor<ProcessOperateLogPO> captor = ArgumentCaptor.forClass(ProcessOperateLogPO.class);
        verify(processOperateLogMapper).insertSafe(captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("recordResult：成功日志字段集逐字落位，extraData 四键 JSON")
    void recordResult成功日志字段集() {
        service.recordResult("executeSql", INST_ID, STEP_ID, USER_ID, TRIGGER, true, "影响 3 行");

        ProcessOperateLogPO po = captureLog();
        assertThat(po.getId()).isNotNull();
        assertThat(po.getProcessInstanceId()).isEqualTo(INST_ID);
        assertThat(po.getStepInstanceId()).isEqualTo(STEP_ID);
        assertThat(po.getOperator()).isEqualTo(USER_ID);
        assertThat(po.getAction()).isEqualTo("APPEND_EXECUTESQL");
        assertThat(po.getComment()).isEqualTo("附加操作成功：影响 3 行");
        assertThat(po.getOperateTime()).isNotNull();
        JSONObject extra = JSON.parseObject(po.getExtraData());
        assertThat(extra.getString("appendFun")).isEqualTo("executeSql");
        assertThat(extra.getString("trigger")).isEqualTo(TRIGGER);
        assertThat(extra.getBoolean("success")).isTrue();
        assertThat(extra.getString("detail")).isEqualTo("影响 3 行");
    }

    @Test
    @DisplayName("recordResult：失败日志前缀「附加操作失败：」，success=false")
    void recordResult失败日志前缀() {
        service.recordResult("executeInterface", INST_ID, STEP_ID, USER_ID, TRIGGER, false, "超时");

        ProcessOperateLogPO po = captureLog();
        assertThat(po.getAction()).isEqualTo("APPEND_EXECUTEINTERFACE");
        assertThat(po.getComment()).isEqualTo("附加操作失败：超时");
        assertThat(JSON.parseObject(po.getExtraData()).getBoolean("success")).isFalse();
    }

    @Test
    @DisplayName("writeLog：instId 为 null/空白短路，不落日志")
    void writeLog实例ID空白短路() {
        service.recordResult("executeSql", null, STEP_ID, USER_ID, TRIGGER, true, "x");
        service.recordResult("executeSql", " ", STEP_ID, USER_ID, TRIGGER, true, "x");
        verify(processOperateLogMapper, never()).insertSafe(any(ProcessOperateLogPO.class));
    }

    @Test
    @DisplayName("writeLog：stepId null 兜底空串，userId null 兜底 system")
    void writeLog空值兜底口径() {
        service.recordResult("executeSql", INST_ID, null, null, TRIGGER, true, "x");

        ProcessOperateLogPO po = captureLog();
        assertThat(po.getStepInstanceId()).isEmpty();
        assertThat(po.getOperator()).isEqualTo("system");
    }

    @Test
    @DisplayName("writeLog：comment 180 字截断、extraData.detail 500 字截断，均带省略号")
    void writeLog截断口径() {
        String detail = "长".repeat(600);
        service.recordResult("executeSql", INST_ID, STEP_ID, USER_ID, TRIGGER, true, detail);

        ProcessOperateLogPO po = captureLog();
        assertThat(po.getComment()).hasSize(181).endsWith("…");
        assertThat(po.getComment()).startsWith("附加操作成功：");
        String extraDetail = JSON.parseObject(po.getExtraData()).getString("detail");
        assertThat(extraDetail).hasSize(501).endsWith("…");
    }

    @Test
    @DisplayName("recordUnsupported：未上线事件落失败日志「该附加操作尚未上线」")
    void recordUnsupported未上线文案() {
        service.recordUnsupported("startBusiness", INST_ID, STEP_ID, USER_ID, TRIGGER);

        ProcessOperateLogPO po = captureLog();
        assertThat(po.getAction()).isEqualTo("APPEND_STARTBUSINESS");
        assertThat(po.getComment()).isEqualTo("附加操作失败：该附加操作尚未上线");
    }

    @Test
    @DisplayName("execute：未知事件直接返回，不落日志不触库")
    void execute未知事件短路() {
        service.execute("unknownEvent", new HashMap<>(), INST_ID, STEP_ID, USER_ID, TRIGGER);
        verifyNoInteractions(processOperateLogMapper, jdbcTemplate);
    }

    @Test
    @DisplayName("execute：SQL 空内容失败日志文案「未配置 SQL 内容」")
    void executeSQL空内容文案() {
        service.execute("executeSql", new HashMap<>(), INST_ID, STEP_ID, USER_ID, TRIGGER);

        ProcessOperateLogPO po = captureLog();
        assertThat(po.getComment()).isEqualTo("附加操作失败：未配置 SQL 内容");
        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    @DisplayName("execute：多语句与非 DML 校验文案逐字")
    void executeSQL校验文案() {
        Map<String, Object> multi = new HashMap<>();
        multi.put("executeSql", "UPDATE t SET a=1; DELETE FROM t");
        service.execute("executeSql", multi, INST_ID, STEP_ID, USER_ID, TRIGGER);
        assertThat(captureLog().getComment()).isEqualTo("附加操作失败：SQL 必须是一条 DML 语句");

        org.mockito.Mockito.reset(processOperateLogMapper);
        Map<String, Object> select = new HashMap<>();
        select.put("executeSql", "SELECT 1");
        service.execute("executeSql", select, INST_ID, STEP_ID, USER_ID, TRIGGER);
        assertThat(captureLog().getComment()).isEqualTo("附加操作失败：SQL 仅允许 INSERT / UPDATE / DELETE");
    }

    @Test
    @DisplayName("execute：结尾分号剥离后主库执行，成功摘要「SQL 执行成功，影响 {rows} 行」")
    void executeSQL成功摘要() {
        when(jdbcTemplate.update(any(PreparedStatementCreator.class))).thenReturn(3);
        Map<String, Object> config = new HashMap<>();
        config.put("executeSql", "UPDATE t SET a=1;");

        service.execute("executeSql", config, INST_ID, STEP_ID, USER_ID, TRIGGER);

        assertThat(captureLog().getComment()).isEqualTo("附加操作成功：SQL 执行成功，影响 3 行");
    }

    @Test
    @DisplayName("writeLog：落库异常吞掉记 error，不中断流程提交")
    void writeLog落库异常不中断() {
        when(processOperateLogMapper.insertSafe(any(ProcessOperateLogPO.class)))
                .thenThrow(new RuntimeException("db down"));

        assertThatCode(() -> service.recordResult("executeSql", INST_ID, STEP_ID, USER_ID, TRIGGER, true, "x"))
                .doesNotThrowAnyException();
    }
}