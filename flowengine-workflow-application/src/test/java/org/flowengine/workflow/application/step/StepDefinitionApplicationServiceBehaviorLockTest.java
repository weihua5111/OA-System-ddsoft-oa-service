package org.flowengine.workflow.application.step;

import org.flowengine.workflow.application.step.dto.BatchStepDefinitionSaveRequest;
import org.flowengine.workflow.application.step.dto.StepDefinitionDTO;
import org.flowengine.workflow.application.step.dto.StepDefinitionSaveRequest;
import org.flowengine.workflow.application.step.dto.StepSortRequest;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.step.StepDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.step.StepDefinitionPO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link StepDefinitionApplicationService} 行为锁定测试（AD-002 第十四批）。
 *
 * <p>锁定面：
 * <ul>
 *   <li>list 的三源并集口径——主源 definition_id 查询为空（含 null）才回落 proc_id 查询；
 *       兜底源 step_setting 活跃 stepId 投影补「虚拟步骤」（definitionId/stepId/stepKey/stepName
 *       四字段其余全 null），与主源按 stepId 去重、null stepId 跳过；</li>
 *   <li>convertToDTO 的字段读写口径——dto.stepId/definitionId 刻意不映射（恒 null），
 *       因此 fillStepSetting 恒走 stepId==null 短路、stepSet 恒为 null（findLatest 不被调用），
 *       procId 取 definitionId 优先、allowCc 复用 allowBack；</li>
 *   <li>stepType 过滤 null/空串不过滤；BPMN 回填以 stepKey 兜底取键、needsBackfill 为 false
 *       或 BPMN 名空/异常时保留原名；</li>
 *   <li>syncStepDefinitionFromSetting 的空参短路、exists&gt;0 不覆盖、插入行的 21 字段全量口径
 *       （stepName 空回退 stepId、assigneeType=user、delFlag=0、status=ACTIVE、
 *       createBy/updateBy=system、priority/stepOrder 等其余字段保持 null）与异常吞掉不阻塞；</li>
 *   <li>getById 的「非数字 stepId → 联查实参传字符串 "null"」既有怪癖；</li>
 *   <li>save/batchSave/updateSort 的校验顺序（batchSave 先步骤列表后 definitionId、
 *       updateSort 先 stepIds 后 definitionId）、异常文案逐字（含影响行数=0、
 *       verified=null 的全文、批量反查 actualDbCount 全文）、审计字段（userId=0 → "0"、
 *       更新路径 createBy/createTime 保持 null）、批量步序默认 i+1 与 definitionId 整批覆盖；</li>
 *   <li>delete 的 null/非数字短路。</li>
 * </ul>
 *
 * <p>本批只换 mock 边界、不改任何断言：端口化后同一批断言平移到仓储端口上。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("StepDefinitionApplicationService 行为锁定（列表三源并集/保存反查/批量/排序/同步）")
@Tag("dev")
class StepDefinitionApplicationServiceBehaviorLockTest {

    private static final String DEF_ID = "def-001";

    @Mock
    private StepDefinitionMapper stepDefinitionMapper;
    @Mock
    private StepSettingRepository stepSettingLegacyRepository;
    @Mock
    private BpmnStepNameResolver bpmnStepNameResolver;

    private StepDefinitionApplicationService service;

    /** 显式按声明顺序构造：端口化换边界时编译期即暴露漏改，不靠 @InjectMocks 静默注入 null。 */
    @BeforeEach
    void setUp() {
        service = new StepDefinitionApplicationService(
                stepDefinitionMapper, stepSettingLegacyRepository, bpmnStepNameResolver);
    }

    // ==================== 夹具 ====================

    /** 21 个「服务实际触碰字段」全赋可辨识值的 PO，用于锁定 convertToDTO 的读写口径。 */
    private static StepDefinitionPO fullPo(String stepId, String definitionId) {
        StepDefinitionPO po = new StepDefinitionPO();
        po.setId(100L);
        po.setStepId(stepId);
        po.setDefinitionId(definitionId);
        po.setProcId("model-x");
        po.setStepName("申请填单");
        po.setStepKey("k-apply");
        po.setStepType("NORMAL");
        po.setStepOrder(3);
        po.setAssigneeType("user");
        po.setAssigneeValue("[1,2]");
        po.setFormId("form-9");
        po.setDueDate(48);
        po.setTimeoutAction("notify");
        po.setAllowBack(Boolean.TRUE);
        po.setAllowTransfer(Boolean.FALSE);
        po.setStatus("ACTIVE");
        po.setDelFlag(0);
        po.setCreateBy("0");
        po.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        po.setUpdateBy("0");
        po.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        return po;
    }

    private static StepDefinitionSaveRequest saveRequest(String stepId) {
        StepDefinitionSaveRequest request = new StepDefinitionSaveRequest();
        request.setDefinitionId(DEF_ID);
        request.setStepId(stepId);
        request.setStepKey("k-1");
        request.setStepName("步骤一");
        request.setStepType("NORMAL");
        request.setStepOrder(5);
        request.setAssigneeType("role");
        request.setAssigneeValue("[7]");
        request.setFormId("form-1");
        request.setTimeLimit(24);
        request.setTimeLimitAction("auto");
        request.setAllowBack(Boolean.TRUE);
        request.setAllowTransfer(Boolean.FALSE);
        return request;
    }

    /** 让 insert 模拟 MyBatis-Plus ASSIGN_ID 回填主键。 */
    private void stubInsertBackfill(long id) {
        when(stepDefinitionMapper.insert(any(StepDefinitionPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, StepDefinitionPO.class).setId(id);
            return 1;
        });
    }

    // ==================== list ====================

    @Test
    @DisplayName("list：convertToDTO 十四字段映射，stepId/definitionId/stepSet 恒不填")
    void list主源字段映射口径() {
        when(stepDefinitionMapper.selectByDefinitionId(DEF_ID))
                .thenReturn(new ArrayList<>(List.of(fullPo("s-1", DEF_ID))));
        when(stepSettingLegacyRepository.listActiveStepIds(DEF_ID)).thenReturn(List.of());
        when(bpmnStepNameResolver.resolveStepNames(DEF_ID)).thenReturn(Map.of());

        List<StepDefinitionDTO> result = service.list(DEF_ID, null);

        assertThat(result).hasSize(1);
        StepDefinitionDTO dto = result.get(0);
        assertThat(dto.getId()).isEqualTo(100L);
        assertThat(dto.getProcId()).isEqualTo(DEF_ID); // definitionId 优先于 procId
        assertThat(dto.getStepKey()).isEqualTo("k-apply");
        assertThat(dto.getStepName()).isEqualTo("申请填单");
        assertThat(dto.getStepType()).isEqualTo("NORMAL");
        assertThat(dto.getStepOrder()).isEqualTo(3);
        assertThat(dto.getAssigneeType()).isEqualTo("user");
        assertThat(dto.getAssigneeValue()).isEqualTo("[1,2]");
        assertThat(dto.getFormId()).isEqualTo("form-9");
        assertThat(dto.getTimeLimit()).isEqualTo(48); // dueDate → timeLimit
        assertThat(dto.getTimeLimitAction()).isEqualTo("notify"); // timeoutAction
        assertThat(dto.getAllowBack()).isTrue();
        assertThat(dto.getAllowTransfer()).isFalse();
        assertThat(dto.getAllowCc()).isTrue(); // allowCc 复用 allowBack
        // 既有口径：convertToDTO 不映射 stepId/definitionId，故 stepSet 兜底恒不触发
        assertThat(dto.getStepId()).isNull();
        assertThat(dto.getDefinitionId()).isNull();
        assertThat(dto.getStepSet()).isNull();
        verify(stepSettingLegacyRepository, never()).findLatest(anyString(), anyString());
        // 主源非空时不得再发 proc_id 兜底查询
        verify(stepDefinitionMapper, never()).selectByProcId(anyString());
    }

    @Test
    @DisplayName("list：主源空列表回落 proc_id 查询；proc_id 命中行按同口径转换")
    void list空主源回落procId() {
        StepDefinitionPO po = fullPo("s-2", null);
        po.setProcId(DEF_ID); // 主源为空、proc_id 兜底命中
        when(stepDefinitionMapper.selectByDefinitionId(DEF_ID)).thenReturn(new ArrayList<>());
        when(stepDefinitionMapper.selectByProcId(DEF_ID)).thenReturn(new ArrayList<>(List.of(po)));
        when(stepSettingLegacyRepository.listActiveStepIds(DEF_ID)).thenReturn(List.of());
        when(bpmnStepNameResolver.resolveStepNames(DEF_ID)).thenReturn(Map.of());

        List<StepDefinitionDTO> result = service.list(DEF_ID, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProcId()).isEqualTo(DEF_ID);
        verify(stepDefinitionMapper).selectByProcId(DEF_ID);
    }

    @Test
    @DisplayName("list：主源返回 null 同样回落 proc_id 查询")
    void list主源null回落procId() {
        when(stepDefinitionMapper.selectByDefinitionId(DEF_ID)).thenReturn(null);
        when(stepDefinitionMapper.selectByProcId(DEF_ID)).thenReturn(new ArrayList<>());
        when(stepSettingLegacyRepository.listActiveStepIds(DEF_ID)).thenReturn(List.of());
        when(bpmnStepNameResolver.resolveStepNames(DEF_ID)).thenReturn(Map.of());

        assertThat(service.list(DEF_ID, null)).isEmpty();
        verify(stepDefinitionMapper).selectByProcId(DEF_ID);
    }

    @Test
    @DisplayName("list：step_setting 活跃 stepId 补虚拟步骤——null 跳过、重复去重")
    void list兜底源补虚拟步骤() {
        StepDefinitionPO main = fullPo("s-1", DEF_ID);
        when(stepDefinitionMapper.selectByDefinitionId(DEF_ID))
                .thenReturn(new ArrayList<>(List.of(main)));
        when(stepSettingLegacyRepository.listActiveStepIds(DEF_ID))
                .thenReturn(Arrays.asList("s-1", null, "s-9", "s-9"));
        when(bpmnStepNameResolver.resolveStepNames(DEF_ID)).thenReturn(Map.of());

        List<StepDefinitionDTO> result = service.list(DEF_ID, null);

        // s-1 与主源 stepId 重复去重；null 跳过；第二个 s-9 已补过不再重复
        assertThat(result).hasSize(2);
        StepDefinitionDTO virtual = result.get(1);
        assertThat(virtual.getId()).isNull();
        assertThat(virtual.getProcId()).isEqualTo(DEF_ID);
        assertThat(virtual.getStepKey()).isEqualTo("s-9");
        assertThat(virtual.getStepName()).isEqualTo("s-9");
        assertThat(virtual.getStepType()).isNull();
        assertThat(virtual.getStepOrder()).isNull();
        assertThat(virtual.getAssigneeType()).isNull();
        assertThat(virtual.getStepSet()).isNull();
    }

    @Test
    @DisplayName("list：兜底源 null stepId 跳过；listActiveStepIds 返回 null 时不补且主源原样返回")
    void list兜底源null语义() {
        when(stepDefinitionMapper.selectByDefinitionId(DEF_ID)).thenReturn(new ArrayList<>());
        when(stepDefinitionMapper.selectByProcId(DEF_ID)).thenReturn(new ArrayList<>());
        when(stepSettingLegacyRepository.listActiveStepIds(DEF_ID)).thenReturn(null);
        when(bpmnStepNameResolver.resolveStepNames(DEF_ID)).thenReturn(Map.of());

        assertThat(service.list(DEF_ID, null)).isEmpty();
    }

    @Test
    @DisplayName("list：stepType 过滤命中；null 与空串不过滤")
    void list步骤类型过滤口径() {
        StepDefinitionPO a = fullPo("s-a", DEF_ID);
        StepDefinitionPO b = fullPo("s-b", DEF_ID);
        b.setStepType("SIGN");
        when(stepDefinitionMapper.selectByDefinitionId(DEF_ID))
                .thenReturn(new ArrayList<>(List.of(a, b)));
        when(stepSettingLegacyRepository.listActiveStepIds(DEF_ID)).thenReturn(List.of());
        when(bpmnStepNameResolver.resolveStepNames(DEF_ID)).thenReturn(Map.of());

        assertThat(service.list(DEF_ID, "SIGN")).hasSize(1);
        assertThat(service.list(DEF_ID, "SIGN").get(0).getStepKey()).isEqualTo("k-apply");
        assertThat(service.list(DEF_ID, null)).hasSize(2);
        assertThat(service.list(DEF_ID, "")).hasSize(2);
    }

    @Test
    @DisplayName("list：BPMN 回填以 needsBackfill 为准，取键 stepId 缺失时回退 stepKey")
    void list回填命中与保留() {
        when(stepDefinitionMapper.selectByDefinitionId(DEF_ID))
                .thenReturn(new ArrayList<>(List.of(fullPo("s-1", DEF_ID))));
        when(stepSettingLegacyRepository.listActiveStepIds(DEF_ID)).thenReturn(List.of());
        when(bpmnStepNameResolver.resolveStepNames(DEF_ID)).thenReturn(Map.of("k-apply", "申请填单真实名"));
        when(bpmnStepNameResolver.needsBackfill("k-apply", "申请填单")).thenReturn(true);

        List<StepDefinitionDTO> result = service.list(DEF_ID, null);

        assertThat(result.get(0).getStepName()).isEqualTo("申请填单真实名");
        // dto.stepId 恒 null，实际以 stepKey 作为取键与 needsBackfill 第一参
        verify(bpmnStepNameResolver).needsBackfill("k-apply", "申请填单");
    }

    @Test
    @DisplayName("list：needsBackfill 为 false、BPMN 名缺失或空白时保留原 stepName")
    void list回填保留原名三种情形() {
        when(stepDefinitionMapper.selectByDefinitionId(DEF_ID))
                .thenReturn(new ArrayList<>(List.of(fullPo("s-1", DEF_ID))));
        when(stepSettingLegacyRepository.listActiveStepIds(DEF_ID)).thenReturn(List.of());
        when(bpmnStepNameResolver.needsBackfill(anyString(), any())).thenReturn(true);

        when(bpmnStepNameResolver.resolveStepNames(DEF_ID)).thenReturn(Map.of("k-apply", "  "));
        assertThat(service.list(DEF_ID, null).get(0).getStepName()).isEqualTo("申请填单");

        when(bpmnStepNameResolver.resolveStepNames(DEF_ID)).thenReturn(Map.of("other", "名"));
        assertThat(service.list(DEF_ID, null).get(0).getStepName()).isEqualTo("申请填单");

        when(bpmnStepNameResolver.needsBackfill(anyString(), any())).thenReturn(false);
        when(bpmnStepNameResolver.resolveStepNames(DEF_ID)).thenReturn(Map.of("k-apply", "名"));
        assertThat(service.list(DEF_ID, null).get(0).getStepName()).isEqualTo("申请填单");
    }

    @Test
    @DisplayName("list：BPMN 解析抛异常被吞，保持原 step_name；兜底源抛异常同样不中断")
    void list回填与兜底源异常吞掉() {
        when(stepDefinitionMapper.selectByDefinitionId(DEF_ID))
                .thenReturn(new ArrayList<>(List.of(fullPo("s-1", DEF_ID))));
        when(stepSettingLegacyRepository.listActiveStepIds(DEF_ID))
                .thenThrow(new RuntimeException("legacy table down"));
        when(bpmnStepNameResolver.resolveStepNames(DEF_ID))
                .thenThrow(new RuntimeException("bpmn parse fail"));

        List<StepDefinitionDTO> result = service.list(DEF_ID, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStepName()).isEqualTo("申请填单");
    }

    // ==================== syncStepDefinitionFromSetting ====================

    @Test
    @DisplayName("sync：definitionId/stepId 为 null 或空白直接短路，不碰库")
    void sync空参短路() {
        service.syncStepDefinitionFromSetting(null, "s", "名");
        service.syncStepDefinitionFromSetting("  ", "s", "名");
        service.syncStepDefinitionFromSetting(DEF_ID, null, "名");
        service.syncStepDefinitionFromSetting(DEF_ID, " ", "名");
        verifyNoInteractions(stepDefinitionMapper);
    }

    @Test
    @DisplayName("sync：existsByStepKey(definitionId, stepId, -1) 命中则不覆盖不插入")
    void sync已存在不覆盖() {
        when(stepDefinitionMapper.existsByStepKey(DEF_ID, "s-1", -1L)).thenReturn(1);

        service.syncStepDefinitionFromSetting(DEF_ID, "s-1", "步骤名");

        verify(stepDefinitionMapper).existsByStepKey(DEF_ID, "s-1", -1L);
        verify(stepDefinitionMapper, never()).insert(any(StepDefinitionPO.class));
    }

    @Test
    @DisplayName("sync：新增行 21 字段全量口径——stepName 空回退 stepId、其余列保持 null")
    void sync新增行字段全量() {
        when(stepDefinitionMapper.existsByStepKey(DEF_ID, "s-2", -1L)).thenReturn(0);
        when(stepDefinitionMapper.insert(any(StepDefinitionPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, StepDefinitionPO.class).setId(9L);
            return 1;
        });

        service.syncStepDefinitionFromSetting(DEF_ID, "s-2", "  ");

        ArgumentCaptor<StepDefinitionPO> captor = ArgumentCaptor.forClass(StepDefinitionPO.class);
        verify(stepDefinitionMapper).insert(captor.capture());
        StepDefinitionPO po = captor.getValue();
        assertThat(po.getDefinitionId()).isEqualTo(DEF_ID);
        assertThat(po.getStepId()).isEqualTo("s-2");
        assertThat(po.getStepKey()).isEqualTo("s-2");
        assertThat(po.getStepName()).isEqualTo("s-2"); // stepName 空白回退 stepId
        assertThat(po.getAssigneeType()).isEqualTo("user");
        assertThat(po.getDelFlag()).isEqualTo(0);
        assertThat(po.getStatus()).isEqualTo("ACTIVE");
        assertThat(po.getCreateBy()).isEqualTo("system");
        assertThat(po.getUpdateBy()).isEqualTo("system");
        assertThat(po.getCreateTime()).isNotNull();
        assertThat(po.getUpdateTime()).isNotNull();
        // 注意：captured PO 与 insert 入参同一实例，主键已被桩回填（9L），
        // 「服务传入 id=null」由 ASSIGN_ID 回填语义本身保证，不在此断言。
        // 服务不触碰的其余字段必须保持 null（列默认值口径不得改变）
        assertThat(po.getProcId()).isNull();
        assertThat(po.getStepType()).isNull();
        assertThat(po.getStepOrder()).isNull();
        assertThat(po.getAssigneeValue()).isNull();
        assertThat(po.getCandidateUsers()).isNull();
        assertThat(po.getCandidateGroups()).isNull();
        assertThat(po.getDueDate()).isNull();
        assertThat(po.getTimeoutAction()).isNull();
        assertThat(po.getPriority()).isNull();
        assertThat(po.getFormId()).isNull();
        assertThat(po.getConditionExpression()).isNull();
        assertThat(po.getAllowBack()).isNull();
        assertThat(po.getAllowDelegate()).isNull();
        assertThat(po.getAllowTransfer()).isNull();
        assertThat(po.getExtensionElements()).isNull();
        assertThat(po.getRemark()).isNull();
    }

    @Test
    @DisplayName("sync：insert 抛异常被吞掉，不阻塞主流程")
    void sync插入异常吞掉() {
        when(stepDefinitionMapper.existsByStepKey(DEF_ID, "s-3", -1L)).thenReturn(0);
        when(stepDefinitionMapper.insert(any(StepDefinitionPO.class)))
                .thenThrow(new RuntimeException("duplicate"));

        service.syncStepDefinitionFromSetting(DEF_ID, "s-3", "名");

        verify(stepDefinitionMapper).insert(any(StepDefinitionPO.class));
    }

    // ==================== getById ====================

    @Test
    @DisplayName("getById：数字 stepId 命中 selectByStepId 即返回，不再联查")
    void getById主查询命中() {
        when(stepDefinitionMapper.selectByStepId("123")).thenReturn(fullPo("s-1", DEF_ID));

        StepDefinitionDTO dto = service.getById("123", DEF_ID, "u", "i", "t");

        assertThat(dto.getId()).isEqualTo(100L);
        verify(stepDefinitionMapper, never()).selectByDefinitionIdAndStepKey(anyString(), anyString());
    }

    @Test
    @DisplayName("getById：主查询未命中且 definitionId 有值时按 (definitionId, stepId字符串) 联查")
    void getById回落联查() {
        when(stepDefinitionMapper.selectByStepId("123")).thenReturn(null);
        when(stepDefinitionMapper.selectByDefinitionIdAndStepKey(DEF_ID, "123"))
                .thenReturn(fullPo("s-1", DEF_ID));

        assertThat(service.getById("123", DEF_ID, null, null, null).getId()).isEqualTo(100L);
    }

    @Test
    @DisplayName("getById：stepId 非数字解析失败后联查实参传字符串 \"null\"（既有怪癖原样保留）")
    void getById非数字传null字面量() {
        when(stepDefinitionMapper.selectByDefinitionIdAndStepKey(DEF_ID, "null"))
                .thenReturn(null);

        assertThat(service.getById("abc", DEF_ID, null, null, null)).isNull();

        verify(stepDefinitionMapper, never()).selectByStepId(anyString());
        verify(stepDefinitionMapper).selectByDefinitionIdAndStepKey(DEF_ID, "null");
    }

    @Test
    @DisplayName("getById：stepId 与 definitionId 均无效时不发任何查询，返回 null")
    void getById无有效参数零查询() {
        assertThat(service.getById(null, null, null, null, null)).isNull();
        assertThat(service.getById("abc", "", null, null, null)).isNull();
        verifyNoInteractions(stepDefinitionMapper);
    }

    // ==================== save ====================

    @Test
    @DisplayName("save：request 为 null 或 definitionId 空白抛「definitionId 不能为空」")
    void save校验文案() {
        assertThatThrownBy(() -> service.save(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("definitionId 不能为空");
        StepDefinitionSaveRequest blank = saveRequest(null);
        blank.setDefinitionId(" ");
        assertThatThrownBy(() -> service.save(blank))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("definitionId 不能为空");
        verifyNoInteractions(stepDefinitionMapper);
    }

    @Test
    @DisplayName("save：stepId 为 null 走新增——自动生成 STEP_ 前缀 stepId 并反查通过")
    void save新增自动步ID() {
        stubInsertBackfill(555L);
        when(stepDefinitionMapper.selectById(555L)).thenReturn(fullPo("ignored", DEF_ID));

        SaveResult result = service.save(saveRequest(null));

        assertThat(result.isSaved()).isTrue();
        assertThat(result.getExpected()).isEqualTo(1);
        assertThat(result.getActual()).isEqualTo(1);
        assertThat(result.getId()).isEqualTo("555");
        assertThat(result.getFailedIds()).isEmpty();

        ArgumentCaptor<StepDefinitionPO> captor = ArgumentCaptor.forClass(StepDefinitionPO.class);
        verify(stepDefinitionMapper).insert(captor.capture());
        StepDefinitionPO po = captor.getValue();
        assertThat(po.getStepId()).matches("STEP_\\d+_\\d+");
        assertThat(po.getDefinitionId()).isEqualTo(DEF_ID);
        assertThat(po.getStepKey()).isEqualTo("k-1");
        assertThat(po.getStepName()).isEqualTo("步骤一");
        assertThat(po.getStepType()).isEqualTo("NORMAL");
        assertThat(po.getStepOrder()).isEqualTo(5);
        assertThat(po.getAssigneeType()).isEqualTo("role");
        assertThat(po.getAssigneeValue()).isEqualTo("[7]");
        assertThat(po.getFormId()).isEqualTo("form-1");
        assertThat(po.getDueDate()).isEqualTo(24); // timeLimit → dueDate
        assertThat(po.getTimeoutAction()).isEqualTo("auto");
        assertThat(po.getAllowBack()).isTrue();
        assertThat(po.getAllowTransfer()).isFalse();
        assertThat(po.getDelFlag()).isEqualTo(0);
        assertThat(po.getStatus()).isEqualTo("ACTIVE");
        assertThat(po.getCreateBy()).isEqualTo("0"); // userId=0 恒字符串 "0"
        assertThat(po.getUpdateBy()).isEqualTo("0");
        assertThat(po.getCreateTime()).isNotNull();
        assertThat(po.getUpdateTime()).isNotNull();
        verify(stepDefinitionMapper).selectById(555L);
    }

    @Test
    @DisplayName("save：stepId 空串按新增处理且空串原样落库（不回退自动生成）")
    void save空串stepId原样落库() {
        stubInsertBackfill(556L);
        when(stepDefinitionMapper.selectById(556L)).thenReturn(fullPo("x", DEF_ID));

        service.save(saveRequest(""));

        ArgumentCaptor<StepDefinitionPO> captor = ArgumentCaptor.forClass(StepDefinitionPO.class);
        verify(stepDefinitionMapper).insert(captor.capture());
        assertThat(captor.getValue().getStepId()).isEmpty();
        verify(stepDefinitionMapper, never()).updateById(any(StepDefinitionPO.class));
    }

    @Test
    @DisplayName("save：新增影响行数=0 或主键未回填抛「新增步骤定义失败(影响行数=0)」")
    void save新增零行() {
        when(stepDefinitionMapper.insert(any(StepDefinitionPO.class))).thenReturn(0);
        StepDefinitionSaveRequest r1 = saveRequest(null);
        assertThatThrownBy(() -> service.save(r1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageMatching("新增步骤定义失败\\(影响行数=0\\): stepId=STEP_\\d+_\\d+");

        when(stepDefinitionMapper.insert(any(StepDefinitionPO.class))).thenReturn(1); // id 不回填
        assertThatThrownBy(() -> service.save(saveRequest(null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageMatching("新增步骤定义失败\\(影响行数=0\\): stepId=STEP_\\d+_\\d+");
        verify(stepDefinitionMapper, never()).selectById(anyLong());
    }

    @Test
    @DisplayName("save：更新路径字段口径——id/updateBy/updateTime 赋值而 createBy/createTime 保持 null")
    void save更新路径口径() {
        when(stepDefinitionMapper.updateById(any(StepDefinitionPO.class))).thenReturn(1);
        when(stepDefinitionMapper.selectById(77L)).thenReturn(fullPo("77", DEF_ID));

        SaveResult result = service.save(saveRequest("77"));

        assertThat(result.getId()).isEqualTo("77");
        ArgumentCaptor<StepDefinitionPO> captor = ArgumentCaptor.forClass(StepDefinitionPO.class);
        verify(stepDefinitionMapper).updateById(captor.capture());
        StepDefinitionPO po = captor.getValue();
        assertThat(po.getId()).isEqualTo(77L);
        assertThat(po.getStepId()).isEqualTo("77");
        assertThat(po.getUpdateBy()).isEqualTo("0");
        assertThat(po.getUpdateTime()).isNotNull();
        assertThat(po.getCreateBy()).isNull();
        assertThat(po.getCreateTime()).isNull();
        assertThat(po.getDelFlag()).isEqualTo(0);
        assertThat(po.getStatus()).isEqualTo("ACTIVE");
        verify(stepDefinitionMapper, never()).insert(any(StepDefinitionPO.class));
    }

    @Test
    @DisplayName("save：stepId 非数字走更新分支抛「stepId格式不正确: 7a」")
    void save更新步ID非法() {
        assertThatThrownBy(() -> service.save(saveRequest("7a")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("stepId格式不正确: 7a");
        verifyNoInteractions(stepDefinitionMapper);
    }

    @Test
    @DisplayName("save：更新影响行数=0 抛「更新步骤定义失败(影响行数=0): id=77」")
    void save更新零行() {
        when(stepDefinitionMapper.updateById(any(StepDefinitionPO.class))).thenReturn(0);

        assertThatThrownBy(() -> service.save(saveRequest("77")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("更新步骤定义失败(影响行数=0): id=77");
        verify(stepDefinitionMapper, never()).selectById(anyLong());
    }

    @Test
    @DisplayName("save：反查为 null 抛全文「步骤定义持久化校验失败: id=…, verified=null」")
    void save反查null全文文案() {
        stubInsertBackfill(555L);
        when(stepDefinitionMapper.selectById(555L)).thenReturn(null);

        assertThatThrownBy(() -> service.save(saveRequest(null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("步骤定义持久化校验失败: id=555, definitionId=" + DEF_ID
                        + ", verified=null");
    }

    @Test
    @DisplayName("save：反查 definitionId 不一致抛校验失败（前缀稳定 + 载荷含不一致值）")
    void save反查不一致() {
        stubInsertBackfill(555L);
        StepDefinitionPO other = fullPo("s-1", "other-def");
        when(stepDefinitionMapper.selectById(555L)).thenReturn(other);

        assertThatThrownBy(() -> service.save(saveRequest(null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("步骤定义持久化校验失败: id=555, definitionId=" + DEF_ID
                        + ", verified=")
                .hasMessageContaining("other-def");
    }

    // ==================== batchSave ====================

    @Test
    @DisplayName("batchSave：steps 为 null 或空列表抛「步骤列表不能为空」；definitionId 校验在其后")
    void batchSave校验顺序() {
        BatchStepDefinitionSaveRequest nullSteps = new BatchStepDefinitionSaveRequest();
        nullSteps.setDefinitionId(DEF_ID);
        assertThatThrownBy(() -> service.batchSave(nullSteps))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("步骤列表不能为空");

        nullSteps.setSteps(List.of());
        assertThatThrownBy(() -> service.batchSave(nullSteps))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("步骤列表不能为空");

        // 两项都非法：先报步骤列表（顺序锁定）
        nullSteps.setDefinitionId(" ");
        nullSteps.setSteps(null);
        assertThatThrownBy(() -> service.batchSave(nullSteps))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("步骤列表不能为空");

        BatchStepDefinitionSaveRequest blankDef = new BatchStepDefinitionSaveRequest();
        blankDef.setDefinitionId("");
        blankDef.setSteps(List.of(saveRequest(null)));
        assertThatThrownBy(() -> service.batchSave(blankDef))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("definitionId 不能为空");
        verifyNoInteractions(stepDefinitionMapper);
    }

    @Test
    @DisplayName("batchSave：整批 definitionId 覆盖 + 缺省步序 i+1，反查总数达标返回 batchOk")
    void batchSave成功口径() {
        StepDefinitionSaveRequest s1 = saveRequest(null); // stepOrder=5 显式保留
        StepDefinitionSaveRequest s2 = saveRequest(null);
        s2.setStepOrder(null);
        s2.setDefinitionId("stale-def"); // 必须被整批覆盖

        BatchStepDefinitionSaveRequest request = new BatchStepDefinitionSaveRequest();
        request.setDefinitionId(DEF_ID);
        request.setSteps(new ArrayList<>(List.of(s1, s2)));

        when(stepDefinitionMapper.insert(any(StepDefinitionPO.class))).thenAnswer(inv -> {
            StepDefinitionPO po = inv.getArgument(0);
            po.setId(po.getStepOrder() != null && po.getStepOrder() == 5 ? 11L : 12L);
            return 1;
        });
        when(stepDefinitionMapper.selectById(anyLong())).thenReturn(fullPo("s", DEF_ID));
        when(stepDefinitionMapper.selectByDefinitionId(DEF_ID)).thenReturn(new ArrayList<>(
                List.of(fullPo("a", DEF_ID), fullPo("b", DEF_ID))));

        SaveResult result = service.batchSave(request);

        assertThat(result.isSaved()).isTrue();
        assertThat(result.getExpected()).isEqualTo(2);
        assertThat(result.getActual()).isEqualTo(2);
        assertThat(s1.getDefinitionId()).isEqualTo(DEF_ID);
        assertThat(s2.getDefinitionId()).isEqualTo(DEF_ID);
        assertThat(s2.getStepOrder()).isEqualTo(2); // 缺省步序 = 下标+1
        assertThat(s1.getStepOrder()).isEqualTo(5); // 显式步序不被覆盖
    }

    @Test
    @DisplayName("batchSave：按 definitionId 反查总数不足抛全文校验失败")
    void batchSave反查总数不足() {
        BatchStepDefinitionSaveRequest request = new BatchStepDefinitionSaveRequest();
        request.setDefinitionId(DEF_ID);
        request.setSteps(new ArrayList<>(List.of(saveRequest("11"), saveRequest("22"))));
        when(stepDefinitionMapper.updateById(any(StepDefinitionPO.class))).thenReturn(1);
        when(stepDefinitionMapper.selectById(anyLong())).thenReturn(fullPo("s", DEF_ID));
        when(stepDefinitionMapper.selectByDefinitionId(DEF_ID)).thenReturn(new ArrayList<>(
                List.of(fullPo("a", DEF_ID))));

        assertThatThrownBy(() -> service.batchSave(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("批量保存步骤定义持久化校验失败: definitionId=" + DEF_ID
                        + ", expected>= 2, actualDbCount=1");
    }

    @Test
    @DisplayName("batchSave：任一条保存失败异常整体上抛（同事务回滚口径）")
    void batchSave单条失败上抛() {
        BatchStepDefinitionSaveRequest request = new BatchStepDefinitionSaveRequest();
        request.setDefinitionId(DEF_ID);
        request.setSteps(new ArrayList<>(List.of(saveRequest("11"), saveRequest("22"))));
        when(stepDefinitionMapper.updateById(any(StepDefinitionPO.class))).thenAnswer(inv -> {
            StepDefinitionPO po = inv.getArgument(0);
            return po.getId() == 11L ? 1 : 0;
        });
        when(stepDefinitionMapper.selectById(11L)).thenReturn(fullPo("s", DEF_ID));

        assertThatThrownBy(() -> service.batchSave(request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("更新步骤定义失败(影响行数=0): id=22");
    }

    // ==================== delete ====================

    @Test
    @DisplayName("delete：stepId 为 null 或非数字都不碰库")
    void delete短路() {
        service.delete(null);
        service.delete("abc");
        verify(stepDefinitionMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("delete：数字 stepId 按主键删除")
    void delete按主键() {
        service.delete("5");
        verify(stepDefinitionMapper).deleteById(5L);
    }

    // ==================== updateSort ====================

    @Test
    @DisplayName("updateSort：stepIds 空列表/null 文案优先，definitionId 校验其次")
    void updateSort校验顺序() {
        StepSortRequest r = new StepSortRequest();
        r.setDefinitionId(DEF_ID);
        assertThatThrownBy(() -> service.updateSort(r))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("步骤ID列表不能为空");
        r.setStepIds(List.of());
        assertThatThrownBy(() -> service.updateSort(r))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("步骤ID列表不能为空");

        r.setDefinitionId(" ");
        r.setStepIds(null);
        assertThatThrownBy(() -> service.updateSort(r))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("步骤ID列表不能为空");

        r.setStepIds(List.of("1"));
        assertThatThrownBy(() -> service.updateSort(r))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("definitionId 不能为空");
        verifyNoInteractions(stepDefinitionMapper);
    }

    @Test
    @DisplayName("updateSort：非法 stepId 抛「非法 stepId: x」且整批不写库")
    void updateSort非法步ID() {
        StepSortRequest r = new StepSortRequest();
        r.setDefinitionId(DEF_ID);
        r.setStepIds(List.of("10", "x"));

        assertThatThrownBy(() -> service.updateSort(r))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("非法 stepId: x")
                .hasCauseInstanceOf(NumberFormatException.class);
        verify(stepDefinitionMapper, never()).updateSortOrder(anyLong(), any(), any(), anyString());
    }

    @Test
    @DisplayName("updateSort：逐条写 (id, i+1, i+1, \"0\") 并反查 stepOrder 一致后 batchOk")
    void updateSort成功口径() {
        StepSortRequest r = new StepSortRequest();
        r.setDefinitionId(DEF_ID);
        r.setStepIds(List.of("10", "20"));
        StepDefinitionPO v1 = fullPo("10", DEF_ID);
        v1.setStepOrder(1);
        StepDefinitionPO v2 = fullPo("20", DEF_ID);
        v2.setStepOrder(2);
        when(stepDefinitionMapper.selectByStepId("10")).thenReturn(v1);
        when(stepDefinitionMapper.selectByStepId("20")).thenReturn(v2);

        SaveResult result = service.updateSort(r);

        assertThat(result.isSaved()).isTrue();
        assertThat(result.getExpected()).isEqualTo(2);
        assertThat(result.getActual()).isEqualTo(2);
        verify(stepDefinitionMapper).updateSortOrder(10L, 1, 1, "0");
        verify(stepDefinitionMapper).updateSortOrder(20L, 2, 2, "0");
    }

    @Test
    @DisplayName("updateSort：反查为 null 抛全文「…, verified=null」")
    void updateSort反查null全文文案() {
        StepSortRequest r = new StepSortRequest();
        r.setDefinitionId(DEF_ID);
        r.setStepIds(List.of("10"));
        when(stepDefinitionMapper.selectByStepId("10")).thenReturn(null);

        assertThatThrownBy(() -> service.updateSort(r))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("步骤排序持久化校验失败: stepId=10, expectedOrder=1, verified=null");
    }

    @Test
    @DisplayName("updateSort：反查 stepOrder 为 null 或与期望不一致都抛校验失败（前缀锁定）")
    void updateSort反查步序不符() {
        StepSortRequest r = new StepSortRequest();
        r.setDefinitionId(DEF_ID);
        r.setStepIds(List.of("10"));
        StepDefinitionPO noOrder = fullPo("10", DEF_ID);
        noOrder.setStepOrder(null);
        when(stepDefinitionMapper.selectByStepId("10")).thenReturn(noOrder);

        assertThatThrownBy(() -> service.updateSort(r))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("步骤排序持久化校验失败: stepId=10, expectedOrder=1, verified=")
                .hasMessageContaining("stepOrder=null");

        noOrder.setStepOrder(9);
        assertThatThrownBy(() -> service.updateSort(r))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("步骤排序持久化校验失败: stepId=10, expectedOrder=1, verified=")
                .hasMessageContaining("stepOrder=9");
    }

}
