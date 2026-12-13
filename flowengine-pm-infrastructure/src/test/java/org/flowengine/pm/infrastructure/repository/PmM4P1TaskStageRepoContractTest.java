package org.flowengine.pm.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.pm.mapper.PmStageMapper;
import org.flowengine.infrastructure.pm.mapper.PmStakeholderMapper;
import org.flowengine.infrastructure.pm.mapper.PmTaskDepMapper;
import org.flowengine.infrastructure.pm.mapper.PmTaskUserMapper;
import org.flowengine.infrastructure.pm.persistence.PmStagePO;
import org.flowengine.infrastructure.pm.persistence.PmStakeholderPO;
import org.flowengine.infrastructure.pm.persistence.PmTaskDepPO;
import org.flowengine.infrastructure.pm.persistence.PmTaskUserPO;
import org.flowengine.pm.domain.model.entity.PmStage;
import org.flowengine.pm.domain.model.entity.PmTaskUser;
import org.flowengine.pm.domain.repository.impl.PmStageRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmStakeholderRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmTaskDepRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmTaskUserRepositoryImpl;
import org.junit.jupiter.api.BeforeAll;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M4 pm P1 第二批适配器契约（TaskUser/TaskDep/Stage/Stakeholder）：
 * 钉死依赖 OR/AND 拼装顺序（口径逐字保留）、参与人判重三条件、
 * 阶段 sort_no 排序、干系人方格双降序、雪花 ID 回写。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PM P1 任务阶段适配器契约")
@Tag("dev")
@Tag("local")
class PmM4P1TaskStageRepoContractTest {

    @Mock
    private PmTaskUserMapper taskUserMapper;
    @Mock
    private PmTaskDepMapper taskDepMapper;
    @Mock
    private PmStageMapper stageMapper;
    @Mock
    private PmStakeholderMapper stakeholderMapper;

    @InjectMocks
    private PmTaskUserRepositoryImpl taskUserRepository;
    @InjectMocks
    private PmTaskDepRepositoryImpl taskDepRepository;
    @InjectMocks
    private PmStageRepositoryImpl stageRepository;
    @InjectMocks
    private PmStakeholderRepositoryImpl stakeholderRepository;

    @BeforeAll
    static void initTableInfo() {
        PmRepoTestSupport.initTableInfo(PmTaskUserPO.class, PmTaskDepPO.class, PmStagePO.class, PmStakeholderPO.class);
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<LambdaQueryWrapper> queryCaptor() {
        return ArgumentCaptor.forClass(LambdaQueryWrapper.class);
    }

    @Test
    @DisplayName("taskUser selectByTaskId/selectByTaskIds：等值与 IN 均追加 del_flag")
    @SuppressWarnings("unchecked")
    void taskUser_按任务查询() {
        when(taskUserMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        taskUserRepository.selectByTaskId(20L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(taskUserMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("task_id =").contains("del_flag =");

        taskUserRepository.selectByTaskIds(List.of(20L, 21L));
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(taskUserMapper, org.mockito.Mockito.times(2)).selectList(captor2.capture());
        assertThat(captor2.getAllValues().get(1).getSqlSegment()).contains("task_id IN").contains("del_flag =");
    }

    @Test
    @DisplayName("taskUser countByTaskIdAndUserIdAndKind：三条件等值 + del_flag")
    @SuppressWarnings("unchecked")
    void taskUser_参与人判重() {
        when(taskUserMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        assertThat(taskUserRepository.countByTaskIdAndUserIdAndKind(20L, 2L, "participant")).isEqualTo(1L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(taskUserMapper).selectCount(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("task_id =").contains("user_id =").contains("kind =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(20L, 2L, "participant", "0");
    }

    @Test
    @DisplayName("taskUser insert：雪花 ID 回写域实体")
    void taskUser_insert回写ID() {
        when(taskUserMapper.insert(any(PmTaskUserPO.class))).thenAnswer(inv -> {
            PmTaskUserPO po = inv.getArgument(0);
            po.setId(55L);
            return 1;
        });
        PmTaskUser entity = new PmTaskUser();
        entity.setTaskId(20L);
        entity.setUserId(2L);
        entity.setKind("watcher");
        taskUserRepository.insert(entity);
        assertThat(entity.getId()).isEqualTo(55L);
    }

    @Test
    @DisplayName("taskDep selectByPredIdOrSuccId：OR/AND 拼装顺序与纯化前逐字一致")
    @SuppressWarnings("unchecked")
    void taskDep_OR拼装顺序() {
        when(taskDepMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        taskDepRepository.selectByPredIdOrSuccId(20L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(taskDepMapper).selectList(captor.capture());
        String segment = captor.getValue().getSqlSegment();
        // 纯化前语义：pred = ? OR (succ = ? AND del_flag = ?)，顺序不得重排
        assertThat(segment).contains("pred_id =").contains(" OR ").contains("succ_id =").contains("del_flag =");
        assertThat(segment.indexOf("pred_id =")).isLessThan(segment.indexOf(" OR "));
        assertThat(segment.indexOf(" OR ")).isLessThan(segment.indexOf("succ_id ="));
        assertThat(segment.indexOf("succ_id =")).isLessThan(segment.indexOf("del_flag ="));
    }

    @Test
    @DisplayName("taskDep countByPredIdAndSuccId：双等值 + del_flag")
    @SuppressWarnings("unchecked")
    void taskDep_依赖判重() {
        when(taskDepMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        assertThat(taskDepRepository.countByPredIdAndSuccId(20L, 21L)).isZero();
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(taskDepMapper).selectCount(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("pred_id =").contains("succ_id =").contains("del_flag =");
    }

    @Test
    @DisplayName("stage selectByProjectIdOrderBySortNo：project_id 等值 + sort_no ASC")
    @SuppressWarnings("unchecked")
    void stage_列表排序() {
        when(stageMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        stageRepository.selectByProjectIdOrderBySortNo(100L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(stageMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("project_id =").contains("ORDER BY sort_no ASC").contains("del_flag =");
    }

    @Test
    @DisplayName("stage updateWithVersion：关口字段非 null 写库 + version 自增")
    @SuppressWarnings("unchecked")
    void stage_关口更新() {
        when(stageMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        PmStage patch = new PmStage();
        patch.setId(20L);
        patch.setGateResult("go");
        patch.setStatus("passed");
        assertThat(stageRepository.updateWithVersion(patch, 1)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(stageMapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet())
                .contains("gate_result=").contains("status=").contains("version = version + 1");
        assertThat(captor.getValue().getSqlSet()).doesNotContain("name=").doesNotContain("actual_end=");
        assertThat(captor.getValue().getSqlSegment()).contains("version =");
    }

    @Test
    @DisplayName("stakeholder selectByProjectIdOrderByInfluenceDesc：influence DESC + interest DESC")
    @SuppressWarnings("unchecked")
    void stakeholder_方格排序() {
        when(stakeholderMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        stakeholderRepository.selectByProjectIdOrderByInfluenceDesc(100L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(stakeholderMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("project_id =").contains("ORDER BY influence DESC,interest DESC").contains("del_flag =");
    }
}