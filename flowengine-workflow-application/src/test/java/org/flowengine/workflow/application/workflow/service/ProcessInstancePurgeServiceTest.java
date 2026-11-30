package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.infrastructure.workflow.mapper.AttachmentMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ForwardRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.HistoricTaskMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstBackMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstHoldUpMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstRelatedDataMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstinfoUeditorStampMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcOpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TempSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeNotifyMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfUrgeRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 彻底删除（物理清理）的清理清单约束测试。
 *
 * <p><b>守住的是什么</b>：清理清单里的每一张表都必须在库里真实存在。
 * 清单曾混进两张从未建表的「幽灵表」（fe_workflow_related_data / fe_workflow_stamp_usage），
 * 执行时 PG 报 relation does not exist → BadSqlGrammarException → DataAccessException →
 * 全局处理返回 500「数据访问异常，请稍后重试」；又因为整个方法在一个事务里，
 * 前面已经删掉的行全部回滚 —— 用户看到的是「既没删掉、还报错」。
 *
 * <p>这类缺陷靠肉眼读清理清单抓不住：表名写在 SQL 注解里，不执行就不会暴露。
 * 所以用一条结构约束把「不得依赖不存在的表」钉在代码上。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ProcessInstancePurgeServiceTest {

    // 20261130-chenweihua：彻底删除改为直接终止引擎实例，不再复用生命周期服务的软删除
    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private InstInfoMapper instInfoMapper;
    @Mock
    private InstStepMapper instStepMapper;
    @Mock
    private StepSignUserMapper stepSignUserMapper;
    @Mock
    private TempSignUserMapper tempSignUserMapper;
    @Mock
    private InstCCMapper instCCMapper;
    @Mock
    private ProcOpinionMapper procOpinionMapper;
    @Mock
    private AttachmentMapper attachmentMapper;
    @Mock
    private ForwardRecordMapper forwardRecordMapper;
    @Mock
    private HistoricTaskMapper historicTaskMapper;
    @Mock
    private WfSubscribeMapper wfSubscribeMapper;
    @Mock
    private WfSubscribeNotifyMapper wfSubscribeNotifyMapper;
    @Mock
    private InstRelatedDataMapper instRelatedDataMapper;
    @Mock
    private InstinfoUeditorStampMapper instinfoUeditorStampMapper;
    @Mock
    private InstHoldUpMapper instHoldUpMapper;
    @Mock
    private InstBackMapper instBackMapper;
    @Mock
    private WfUrgeRecordMapper wfUrgeRecordMapper;

    @InjectMocks
    private ProcessInstancePurgeService purgeService;

    /**
     * 清理清单里不得出现指向从未建表的 Mapper。
     *
     * <p>用类名字符串比对而不是直接引用那两个类型：它们迟早要被删掉，
     * 测试若直接 import 就跟着一起编译不过。
     */
    @Test
    void purgeShouldNotDependOnPhantomTables() {
        String[] phantom = {"WorkflowRelatedDataMapper", "WorkflowStampUsageMapper"};
        for (Field field : ProcessInstancePurgeService.class.getDeclaredFields()) {
            String typeName = field.getType().getSimpleName();
            assertFalse(Arrays.asList(phantom).contains(typeName),
                    "字段 " + field.getName() + " 依赖了不存在的表对应的 Mapper：" + typeName);
        }
    }

    /** 关联数据要走真实表 fe_wf_inst_related_data（按 inst_id 定位） */
    @Test
    void purgeShouldCleanRelatedDataByInstId() {
        when(instInfoMapper.selectByInstId("inst-1")).thenReturn(new InstInfoPO());
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("proc-1");
        when(flowableEngineGateway.isInstanceRunningInEngine("proc-1")).thenReturn(true);

        purgeService.purgeInstance("inst-1", "admin");

        verify(flowableEngineGateway).stopProcessInstance("proc-1", "thorough-delete");
        verify(instRelatedDataMapper).deleteByInstId("inst-1");
        verify(instinfoUeditorStampMapper).deleteByInstId("inst-1");
        verify(instInfoMapper).physicalDeleteByInstId("inst-1");
    }

    /** 引擎侧删除失败时不再往下删表，避免半截删除落到库里 */
    @Test
    void purgeShouldStopWhenEngineDeleteFails() {
        when(instInfoMapper.selectByInstId("inst-1")).thenReturn(new InstInfoPO());
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("proc-1");
        when(flowableEngineGateway.isInstanceRunningInEngine("proc-1")).thenReturn(true);
        org.mockito.Mockito.doThrow(new RuntimeException("引擎删除失败"))
                .when(flowableEngineGateway).stopProcessInstance("proc-1", "thorough-delete");

        assertThrows(RuntimeException.class, () -> purgeService.purgeInstance("inst-1", "admin"));

        verify(instCCMapper, never()).deleteByInstId("inst-1");
        verify(instInfoMapper, never()).physicalDeleteByInstId("inst-1");
        verifyNoInteractions(instRelatedDataMapper, instinfoUeditorStampMapper);
    }
}
