package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InstInfoRepositoryAdapter} 第二批新增方法的委托契约测试
 * （AD-002 第二批，TaskExecutionService 注入端口化）。
 *
 * <p>钉死：findNotDeletedByTaskId 走 selectByTaskId 自定义 SQL（COLS_BASE + del_flag 过滤），
 * 不是 findByTaskid 的 BaseMapper.selectOne（无 del_flag 过滤），两者口径不同不可互换；
 * null/空白入参不下发 SQL；不吞异常。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstInfoRepositoryAdapter findNotDeletedByTaskId 委托契约")
@Tag("dev")
class InstInfoRepositoryAdapterTest {

    private static final String TASK_ID = "task-001";

    @Mock
    private InstInfoMapper instInfoMapper;

    @InjectMocks
    private InstInfoRepositoryAdapter adapter;

    @Test
    @DisplayName("findNotDeletedByTaskId：委托 selectByTaskId，准入校验所需字段逐字映射")
    void findNotDeletedByTaskId_should_delegate_and_map_operability_fields() {
        InstInfoPO po = new InstInfoPO();
        po.setInstId("inst-001");
        po.setStatus(1);
        po.setDeleteStatus(0);
        po.setHoldUpStatus(0);
        po.setStarter("1001");
        po.setProcKey("leaveProcess");
        po.setProcId("leaveProcess:7:2501");
        po.setModelid("model-001");
        po.setProcVersion(7);
        when(instInfoMapper.selectByTaskId(TASK_ID)).thenReturn(po);

        Optional<InstInfo> found = adapter.findNotDeletedByTaskId(TASK_ID);

        assertThat(found).isPresent();
        InstInfo inst = found.get();
        assertThat(inst.getInstId()).isEqualTo("inst-001");
        assertThat(inst.getStatus()).isEqualTo(1);
        assertThat(inst.getDeleteStatus()).isEqualTo(0);
        assertThat(inst.getHoldUpStatus()).isEqualTo(0);
        assertThat(inst.getStarter()).isEqualTo("1001");
        assertThat(inst.getProcKey()).isEqualTo("leaveProcess");
        assertThat(inst.getProcId()).isEqualTo("leaveProcess:7:2501");
        assertThat(inst.getModelid()).isEqualTo("model-001");
        assertThat(inst.getProcVersion()).isEqualTo(7);
        verify(instInfoMapper).selectByTaskId(TASK_ID);
        verifyNoMoreInteractions(instInfoMapper);
    }

    @Test
    @DisplayName("findNotDeletedByTaskId：未命中返回 empty，不抛异常")
    void findNotDeletedByTaskId_should_return_empty_when_missing() {
        when(instInfoMapper.selectByTaskId(TASK_ID)).thenReturn(null);

        assertThat(adapter.findNotDeletedByTaskId(TASK_ID)).isEmpty();
    }

    @Test
    @DisplayName("findNotDeletedByTaskId：null/空白入参不下发 SQL，与既有单查方法一致")
    void findNotDeletedByTaskId_should_skip_sql_for_blank_input() {
        assertThat(adapter.findNotDeletedByTaskId(null)).isEmpty();
        assertThat(adapter.findNotDeletedByTaskId("  ")).isEmpty();

        verifyNoInteractions(instInfoMapper);
    }

    @Test
    @DisplayName("findNotDeletedByTaskId：Mapper 异常原样上抛，不吞不降级")
    void findNotDeletedByTaskId_should_propagate_exception() {
        RuntimeException boom = new RuntimeException("db down");
        when(instInfoMapper.selectByTaskId(TASK_ID)).thenThrow(boom);

        assertThatThrownBy(() -> adapter.findNotDeletedByTaskId(TASK_ID))
                .isSameAs(boom);
    }
}