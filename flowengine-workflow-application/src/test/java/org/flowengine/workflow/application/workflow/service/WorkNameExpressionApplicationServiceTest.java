package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.domain.model.definition.WorkNameConfig;
import org.flowengine.workflow.domain.repository.WorkNameConfigRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link WorkNameExpressionApplicationService} 行为规约测试。
 * <p>
 * 关注入参校验、默认值兜底、反查校验失败的失败语义，不启动 Spring 容器。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("WorkNameExpressionApplicationService 行为测试")
@Tag("dev")
@Tag("local")
class WorkNameExpressionApplicationServiceTest {

    @Mock
    private WorkNameConfigRepository workNameConfigRepository;

    @InjectMocks
    private WorkNameExpressionApplicationService service;

    private static WorkNameExpressionApplicationService.WorkNameExpressionCommand newCommand(String definitionId) {
        WorkNameExpressionApplicationService.WorkNameExpressionCommand cmd =
                new WorkNameExpressionApplicationService.WorkNameExpressionCommand();
        cmd.setDefinitionId(definitionId);
        return cmd;
    }

    private static WorkNameConfig newPo(String procId, Integer autoBeginNumber,
                                          Integer autoNumberLength, String workNameExpression,
                                          Integer maxNumber) {
        WorkNameConfig po = new WorkNameConfig();
        po.setId(100L);
        po.setProcId(procId);
        po.setAutoBeginNumber(autoBeginNumber);
        po.setAutoNumberLength(autoNumberLength);
        po.setWorkNameExpression(workNameExpression);
        po.setMaxNumber(maxNumber);
        return po;
    }

    // ==================== getByDefinitionId ====================

    @Nested
    @DisplayName("getByDefinitionId 入参校验")
    class GetByDefinitionIdValidation {

        @Test
        @DisplayName("definitionId 为 null 抛 IllegalArgumentException 且不查 DB")
        void nullDefinitionId_throws() {
            assertThatThrownBy(() -> service.getByDefinitionId(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("definitionId");

            verify(workNameConfigRepository, never()).selectByProcId(anyString());
        }

        @Test
        @DisplayName("definitionId 为空串抛 IllegalArgumentException 且不查 DB")
        void emptyDefinitionId_throws() {
            assertThatThrownBy(() -> service.getByDefinitionId(""))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("definitionId");

            verify(workNameConfigRepository, never()).selectByProcId(anyString());
        }

        @Test
        @DisplayName("definitionId 为空白字符串抛 IllegalArgumentException")
        void blankDefinitionId_throws() {
            assertThatThrownBy(() -> service.getByDefinitionId("   "))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("definitionId");
        }
    }

    @Nested
    @DisplayName("getByDefinitionId 默认值与回填")
    class GetByDefinitionIdDefaults {

        @Test
        @DisplayName("无记录时返回前端默认配置（autoBeginNumber=1, 其余兜底）")
        void noRecord_returnsFrontendDefaults() {
            when(workNameConfigRepository.selectByProcId("proc-1")).thenReturn(null);

            WorkNameExpressionApplicationService.WorkNameExpressionCommand cmd =
                    service.getByDefinitionId("proc-1");

            assertThat(cmd.getDefinitionId()).isEqualTo("proc-1");
            assertThat(cmd.getAutoBeginNumber()).isEqualTo(1);
            assertThat(cmd.getAutoNumberLength()).isEqualTo(0);
            assertThat(cmd.getMaxNumber()).isEqualTo(0);
            assertThat(cmd.getWorkNameExpression()).isEmpty();
        }

        @Test
        @DisplayName("有记录时按 PO 字段回填，null 字段按默认值兜底")
        void recordExists_fillsFromPoNullFieldsFallback() {
            when(workNameConfigRepository.selectByProcId("proc-2"))
                    .thenReturn(newPo("proc-2", 5, 3, "成建委发[{Y}]{N}号", null));

            WorkNameExpressionApplicationService.WorkNameExpressionCommand cmd =
                    service.getByDefinitionId("proc-2");

            assertThat(cmd.getDefinitionId()).isEqualTo("proc-2");
            assertThat(cmd.getAutoBeginNumber()).isEqualTo(5);
            assertThat(cmd.getAutoNumberLength()).isEqualTo(3);
            assertThat(cmd.getWorkNameExpression()).isEqualTo("成建委发[{Y}]{N}号");
            assertThat(cmd.getMaxNumber()).isEqualTo(0);
        }

        @Test
        @DisplayName("PO 多个字段为 null 时全部按默认值兜底")
        void recordExists_allNullFieldsFallback() {
            when(workNameConfigRepository.selectByProcId("proc-3"))
                    .thenReturn(newPo("proc-3", null, null, null, null));

            WorkNameExpressionApplicationService.WorkNameExpressionCommand cmd =
                    service.getByDefinitionId("proc-3");

            assertThat(cmd.getAutoBeginNumber()).isEqualTo(1);
            assertThat(cmd.getAutoNumberLength()).isEqualTo(0);
            assertThat(cmd.getMaxNumber()).isEqualTo(0);
            assertThat(cmd.getWorkNameExpression()).isEmpty();
        }
    }

    // ==================== save ====================

    @Nested
    @DisplayName("save 入参校验")
    class SaveValidation {

        @Test
        @DisplayName("definitionId 为 null 抛 IllegalArgumentException")
        void nullDefinitionId_throws() {
            assertThatThrownBy(() -> service.save(newCommand(null)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("definitionId");

            verify(workNameConfigRepository, never()).upsertWorkNameConfig(
                    anyString(), anyInt(), anyInt(), anyString(), anyInt());
        }

        @Test
        @DisplayName("definitionId 为空串抛 IllegalArgumentException")
        void emptyDefinitionId_throws() {
            assertThatThrownBy(() -> service.save(newCommand("")))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("definitionId");
        }

        @Test
        @DisplayName("cmd 为 null 抛 IllegalArgumentException")
        void nullCommand_throws() {
            assertThatThrownBy(() -> service.save(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("definitionId");
        }
    }

    @Nested
    @DisplayName("save 字段兜底与持久化")
    class SaveDefaultsAndPersistence {

        @Test
        @DisplayName("字段缺失时按默认值兜底并写入 DB")
        void missingFields_useDefaults() {
            WorkNameExpressionApplicationService.WorkNameExpressionCommand cmd = newCommand("proc-4");
            when(workNameConfigRepository.upsertWorkNameConfig(
                    eq("proc-4"), eq(1), eq(0), eq(""), eq(0))).thenReturn(1);
            when(workNameConfigRepository.selectByProcId("proc-4"))
                    .thenReturn(newPo("proc-4", 1, 0, "", 0));

            SaveResult result = service.save(cmd);

            assertThat(result.isSaved()).isTrue();
            assertThat(result.getId()).isEqualTo("100");

            ArgumentCaptor<Integer> beginCap = ArgumentCaptor.forClass(Integer.class);
            ArgumentCaptor<Integer> lenCap = ArgumentCaptor.forClass(Integer.class);
            ArgumentCaptor<String> exprCap = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<Integer> maxCap = ArgumentCaptor.forClass(Integer.class);
            verify(workNameConfigRepository).upsertWorkNameConfig(
                    eq("proc-4"), beginCap.capture(), lenCap.capture(),
                    exprCap.capture(), maxCap.capture());
            assertThat(beginCap.getValue()).isEqualTo(1);
            assertThat(lenCap.getValue()).isEqualTo(0);
            assertThat(exprCap.getValue()).isEmpty();
            assertThat(maxCap.getValue()).isEqualTo(0);
        }

        @Test
        @DisplayName("提交值非空时直接原样落库")
        void nonNullFields_passedThrough() {
            WorkNameExpressionApplicationService.WorkNameExpressionCommand cmd = newCommand("proc-5");
            cmd.setAutoBeginNumber(10);
            cmd.setAutoNumberLength(4);
            cmd.setWorkNameExpression("公文[{Y}]{N}号");
            cmd.setMaxNumber(7);
            when(workNameConfigRepository.upsertWorkNameConfig(
                    eq("proc-5"), eq(10), eq(4), eq("公文[{Y}]{N}号"), eq(7))).thenReturn(1);
            when(workNameConfigRepository.selectByProcId("proc-5"))
                    .thenReturn(newPo("proc-5", 10, 4, "公文[{Y}]{N}号", 7));

            SaveResult result = service.save(cmd);

            assertThat(result.isSaved()).isTrue();
            assertThat(result.getExpected()).isEqualTo(1);
            assertThat(result.getActual()).isEqualTo(1);
            verify(workNameConfigRepository).upsertWorkNameConfig(
                    "proc-5", 10, 4, "公文[{Y}]{N}号", 7);
        }
    }

    @Nested
    @DisplayName("save 反查校验")
    class SaveVerification {

        @Test
        @DisplayName("upsert 影响行数 0 抛 IllegalStateException")
        void zeroRows_throws() {
            WorkNameExpressionApplicationService.WorkNameExpressionCommand cmd = newCommand("proc-6");
            when(workNameConfigRepository.upsertWorkNameConfig(
                    eq("proc-6"), eq(1), eq(0), eq(""), eq(0))).thenReturn(0);

            assertThatThrownBy(() -> service.save(cmd))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("proc-6");
        }

        @Test
        @DisplayName("upsert 后反查 null 抛 IllegalStateException")
        void verificationNull_throws() {
            WorkNameExpressionApplicationService.WorkNameExpressionCommand cmd = newCommand("proc-7");
            when(workNameConfigRepository.upsertWorkNameConfig(
                    eq("proc-7"), eq(1), eq(0), eq(""), eq(0))).thenReturn(1);
            when(workNameConfigRepository.selectByProcId("proc-7")).thenReturn(null);

            assertThatThrownBy(() -> service.save(cmd))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("proc-7");
        }

        @Test
        @DisplayName("反查字段不一致抛 IllegalStateException")
        void verificationMismatch_throws() {
            WorkNameExpressionApplicationService.WorkNameExpressionCommand cmd = newCommand("proc-8");
            cmd.setAutoBeginNumber(10);
            when(workNameConfigRepository.upsertWorkNameConfig(
                    eq("proc-8"), eq(10), eq(0), eq(""), eq(0))).thenReturn(1);
            // DB 端是 99，与提交值 10 不一致
            when(workNameConfigRepository.selectByProcId("proc-8"))
                    .thenReturn(newPo("proc-8", 99, 0, "", 0));

            assertThatThrownBy(() -> service.save(cmd))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("proc-8");
        }

        @Test
        @DisplayName("成功保存时返回 SaveResult.ok 并回填主键 id")
        void success_returnsOk() {
            WorkNameExpressionApplicationService.WorkNameExpressionCommand cmd = newCommand("proc-9");
            when(workNameConfigRepository.upsertWorkNameConfig(
                    eq("proc-9"), eq(1), eq(0), eq(""), eq(0))).thenReturn(1);
            when(workNameConfigRepository.selectByProcId("proc-9"))
                    .thenReturn(newPo("proc-9", 1, 0, "", 0));

            SaveResult result = service.save(cmd);

            assertThat(result.isSaved()).isTrue();
            assertThat(result.getExpected()).isEqualTo(1);
            assertThat(result.getActual()).isEqualTo(1);
            assertThat(result.getFailedIds()).isEmpty();
            assertThat(result.getId()).isEqualTo("100");
            verify(workNameConfigRepository).upsertWorkNameConfig(
                    eq("proc-9"), eq(1), eq(0), eq(""), eq(0));
            // maxNumber 为 null 时实现会先读一次保留库内计数器，再 upsert 后同事务反查校验——共 2 次
            verify(workNameConfigRepository, org.mockito.Mockito.times(2)).selectByProcId("proc-9");
        }
    }
}
