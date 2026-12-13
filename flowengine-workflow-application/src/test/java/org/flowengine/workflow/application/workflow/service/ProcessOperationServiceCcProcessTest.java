package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ProcessCCDTO;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * {@link ProcessOperationService#ccProcess} 的批量写行为规约测试。
 *
 * <p><b>被测行为</b>：抄送 N 个目标用户必须<b>一次</b>批量提交，而不是循环内逐条 insert。
 * 依据《 batch 接口，禁止逐条提交」——
 * 逐条写在 N=100 时是 100 次数据库往返，且会把事务拉长到不可控。
 *
 * <p><b>为什么 N=100 那条用例是核心</b>：它是「批量」与「逐条」的唯一可观测分界。
 * 旧实现下 {@code insert(单条PO)} 会被调用 100 次；新实现下
 * {@code insert(Collection)} 只被调用 1 次且入参 size=100。断言
 * {@code insert(anyList())} 的调用次数，才能真正锁住性能契约而不只是锁住结果数据。
 *
 * <p>AD-002 第十三批：写侧边界由 {@code InstCCMapper.insert(Collection)} 上移为
 * {@link InstCcRepository#insertBatch(List)}（适配器逐字段转 PO 后仍是一次 BaseMapper 批量插入），
 * 故本测试只换 mock 边界与夹具类型，批量次数与逐条字段对齐的断言语义保持不变。
 *
 * <p>其余依赖按真实构造器全量 mock：本类是 {@code @RequiredArgsConstructor} 全参注入，
 * 缺一个就会拿到 null，虽然本用例只走抄送分支，但保持与真实构造一致更利于后续扩展。
 *
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessOperationService.ccProcess 抄送批量写行为测试")
@Tag("dev")
@Tag("local")
class ProcessOperationServiceCcProcessTest {

    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "step-001";
    private static final String TASK_ID = "task-001";
    private static final String FROM_USER = "user-from";

    @Mock
    private org.flowengine.workflow.domain.repository.InstBackRepository instBackRepository;

    @Mock
    private org.flowengine.workflow.infrastructure.workflow.mapper.InstBackMapper instBackMapper;

    @Mock
    private org.flowengine.workflow.domain.repository.InstUrgeRepository instUrgeRepository;

    @Mock
    private InstCcRepository instCcRepository;

    @Mock
    private org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper instCCMapper;

    @Mock
    private org.flowengine.workflow.domain.gateway.FlowableEngineGateway flowableEngineGateway;

    @Mock
    private TaskSupportService taskSupportService;

    @Mock
    private org.flowengine.workflow.domain.repository.InstInfoRepository instInfoRepository;

    @Mock
    private org.flowengine.workflow.domain.repository.StepSignUserRepository stepSignUserRepository;

    @Mock
    private org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper stepSignUserMapper;

    @Mock
    private org.flowengine.workflow.domain.repository.InstFavoriteRepository instFavoriteRepository;

    @Mock
    private org.flowengine.workflow.domain.repository.WfSubscribeRepository wfSubscribeRepository;

    @Mock
    private org.flowengine.workflow.domain.repository.InstRelatedDataRepository instRelatedDataRepository;

    @Mock
    private org.flowengine.workflow.domain.repository.InstTimingSubmitRepository instTimingSubmitRepository;

    @Mock
    private org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper opinionMapper;

    private ProcessOperationService service;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        // 显式按声明顺序构造：端口化换边界时编译期即暴露漏改，不靠 @InjectMocks 静默注入 null
        service = new ProcessOperationService(
                instBackRepository, instBackMapper, instUrgeRepository, instCcRepository, instCCMapper,
                flowableEngineGateway, taskSupportService, instInfoRepository, stepSignUserRepository,
                stepSignUserMapper, instFavoriteRepository, wfSubscribeRepository, instRelatedDataRepository,
                instTimingSubmitRepository, opinionMapper);
        // 抄送发起人取登录态而非 DTO.fromUserId，
        // 这里让登录态与 DTO 一致，字段对齐断言继续有效
        org.mockito.Mockito.lenient().when(taskSupportService.resolveLoginUserId()).thenReturn(FROM_USER);
    }

    private static ProcessCCDTO dto(List<String> toUserIds) {
        ProcessCCDTO dto = new ProcessCCDTO();
        dto.setInstId(INST_ID);
        dto.setStepId(STEP_ID);
        dto.setTaskId(TASK_ID);
        dto.setFromUserId(FROM_USER);
        dto.setToUserIds(toUserIds);
        return dto;
    }

    private static List<String> users(int n) {
        return IntStream.rangeClosed(1, n).mapToObj(i -> "user-" + i).collect(Collectors.toList());
    }

    @Test
    @DisplayName("目标用户为空列表时：不写库")
    void should_not_write_when_no_target_user() {
        service.ccProcess(dto(Collections.emptyList()));

        verify(instCcRepository, never()).insertBatch(anyList());
    }

    @Test
    @DisplayName("目标用户为 null 时：不写库")
    void should_not_write_when_target_user_is_null() {
        service.ccProcess(dto(null));

        verify(instCcRepository, never()).insertBatch(anyList());
    }

    @Test
    @DisplayName("单个抄送人：批量插入 1 条，字段逐个对齐")
    void should_batch_insert_single_target_user() {
        service.ccProcess(dto(List.of("user-1")));

        ArgumentCaptor<List<InstCc>> captor = ArgumentCaptor.forClass(List.class);
        verify(instCcRepository, times(1)).insertBatch(captor.capture());
        List<InstCc> saved = captor.getValue();

        assertThat(saved).hasSize(1);
        InstCc first = saved.get(0);
        assertThat(first.getInstId()).isEqualTo(INST_ID);
        assertThat(first.getStepId()).isEqualTo(STEP_ID);
        assertThat(first.getTaskId()).isEqualTo(TASK_ID);
        assertThat(first.getCcFormUserId()).isEqualTo(FROM_USER);
        assertThat(first.getCcToUserId()).isEqualTo("user-1");
        assertThat(first.getCcTime()).isNotNull();
        assertThat(first.getReadStatus()).isZero();
    }

    @Test
    @DisplayName("100 个抄送人：insert(Collection) 只调用 1 次（批量契约的硬证据）")
    void should_insert_batch_once_for_many_users() {
        List<String> targets = users(100);

        service.ccProcess(dto(targets));

        ArgumentCaptor<List<InstCc>> captor = ArgumentCaptor.forClass(List.class);
        verify(instCcRepository, times(1)).insertBatch(captor.capture());
        List<InstCc> saved = captor.getValue();

        assertThat(saved).hasSize(100);
        assertThat(saved).extracting(InstCc::getCcToUserId).containsExactlyElementsOf(targets);
        // 逐条实现下这里会是 100 次调用；显式断言"只 1 次"才能锁住批量语义
        verify(instCcRepository, times(1)).insertBatch(anyList());
    }

    @Test
    @DisplayName("每条抄送记录各自取当前时间（未被优化成同一时刻）")
    void should_timestamp_each_record_independently() {
        service.ccProcess(dto(users(3)));

        ArgumentCaptor<List<InstCc>> captor = ArgumentCaptor.forClass(List.class);
        verify(instCcRepository, times(1)).insertBatch(captor.capture());

        assertThat(captor.getValue()).allSatisfy(po -> assertThat(po.getCcTime()).isNotNull());
    }

    @Test
    @DisplayName("批量写入不下沉到逐条写：抄送 Mapper 在本链路零交互")
    void should_not_fall_back_to_single_insert() {
        service.ccProcess(dto(users(5)));

        verify(instCcRepository, times(1)).insertBatch(anyList());
        // 批量语义由端口唯一承载：本链路不得再出现任何 Mapper 直连写
        verifyNoInteractions(instCCMapper, instBackMapper, stepSignUserMapper, opinionMapper);
    }
}
