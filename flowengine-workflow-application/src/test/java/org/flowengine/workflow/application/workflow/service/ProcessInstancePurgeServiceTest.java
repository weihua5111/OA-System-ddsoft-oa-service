package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.AttachmentRepository;
import org.flowengine.workflow.domain.repository.ForwardRecordRepository;
import org.flowengine.workflow.domain.repository.HistoricTaskRepository;
import org.flowengine.workflow.domain.repository.InstBackRepository;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstHoldUpRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstRelatedDataRepository;
import org.flowengine.workflow.domain.repository.InstinfoUeditorStampRepository;
import org.flowengine.workflow.domain.repository.ProcOpinionRepository;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.TempSignUserRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeNotifyRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeRepository;
import org.flowengine.workflow.domain.repository.WfUrgeRecordRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Optional;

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
 *
 * <p>AD-002 第五批端口化：注入类型由 Mapper 换为 domain 端口，断言口径不变。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ProcessInstancePurgeServiceTest {

    // 20261130-chenweihua：彻底删除改为直接终止引擎实例，不再复用生命周期服务的软删除
    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private StepInstanceRepository stepInstanceRepository;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private TempSignUserRepository tempSignUserRepository;
    @Mock
    private InstCcRepository instCcRepository;
    @Mock
    private ProcOpinionRepository procOpinionRepository;
    @Mock
    private AttachmentRepository attachmentRepository;
    @Mock
    private ForwardRecordRepository forwardRecordRepository;
    @Mock
    private HistoricTaskRepository historicTaskRepository;
    @Mock
    private WfSubscribeRepository wfSubscribeRepository;
    @Mock
    private WfSubscribeNotifyRepository wfSubscribeNotifyRepository;
    @Mock
    private InstRelatedDataRepository instRelatedDataRepository;
    @Mock
    private InstinfoUeditorStampRepository instinfoUeditorStampRepository;
    @Mock
    private InstHoldUpRepository instHoldUpRepository;
    @Mock
    private InstBackRepository instBackRepository;
    @Mock
    private WfUrgeRecordRepository wfUrgeRecordRepository;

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
        when(instInfoRepository.findByInstId("inst-1")).thenReturn(Optional.of(new InstInfo()));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("proc-1");
        when(flowableEngineGateway.isInstanceRunningInEngine("proc-1")).thenReturn(true);

        purgeService.purgeInstance("inst-1", "admin");

        verify(flowableEngineGateway).stopProcessInstance("proc-1", "thorough-delete");
        verify(instRelatedDataRepository).deleteByInstId("inst-1");
        verify(instinfoUeditorStampRepository).deleteByInstId("inst-1");
        verify(instInfoRepository).physicalDeleteByInstId("inst-1");
    }

    /** 引擎侧删除失败时不再往下删表，避免半截删除落到库里 */
    @Test
    void purgeShouldStopWhenEngineDeleteFails() {
        when(instInfoRepository.findByInstId("inst-1")).thenReturn(Optional.of(new InstInfo()));
        when(flowableEngineGateway.findProcInstIdByBusinessKey("inst-1")).thenReturn("proc-1");
        when(flowableEngineGateway.isInstanceRunningInEngine("proc-1")).thenReturn(true);
        org.mockito.Mockito.doThrow(new RuntimeException("引擎删除失败"))
                .when(flowableEngineGateway).stopProcessInstance("proc-1", "thorough-delete");

        assertThrows(RuntimeException.class, () -> purgeService.purgeInstance("inst-1", "admin"));

        verify(instCcRepository, never()).deleteByInstId("inst-1");
        verify(instInfoRepository, never()).physicalDeleteByInstId("inst-1");
        verifyNoInteractions(instRelatedDataRepository, instinfoUeditorStampRepository);
    }
}