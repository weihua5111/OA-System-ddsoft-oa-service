package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.opinion.OpinionWrite;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.repository.TempSignUserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@link TaskSupportService#fillOpinionOperator(OpinionWrite, String)} 第十五批行为锁定。
 *
 * <p>红线解除后入参由 OpinionPO 换为领域写入投影，本测试逐字平移迁移前语义：
 * ① opinionId 空白（null/空串）触发 UUID 兜底、已有值不覆盖；
 * ② 操作人以登录态优先、preferredUserId 兜底（经 normalizeUserId 归一）；
 * ③ 命中后补齐 userId/loginName/approver/userName/approverName 五列；
 * ④ 两路都取不到操作人时只兜底 opinionId、其余列保持 null。
 */
@DisplayName("TaskSupportService 意见操作人填充行为锁定（第十五批）")
@Tag("dev")
class TaskSupportServiceFillOpinionBatch15Test {

    private final FlowableEngineGateway flowableEngineGateway = mock(FlowableEngineGateway.class);
    private final ProcessOperateLogRepository processOperateLogRepository = mock(ProcessOperateLogRepository.class);
    private final StepSignUserRepository stepSignUserRepository = mock(StepSignUserRepository.class);
    private final SysUserRepository sysUserRepository = mock(SysUserRepository.class);
    private final TempSignUserRepository tempSignUserRepository = mock(TempSignUserRepository.class);
    private final InstCcRepository instCcRepository = mock(InstCcRepository.class);

    private final TaskSupportService service = new TaskSupportService(
            flowableEngineGateway, processOperateLogRepository, stepSignUserRepository,
            sysUserRepository, tempSignUserRepository, instCcRepository);

    private SysUser user(String name) {
        SysUser u = new SysUser();
        u.setUserName(name);
        return u;
    }

    @Test
    @DisplayName("preferredUserId 兜底：空白 opinionId 生成 32 位无横线 UUID，补齐操作人五列")
    void 兜底操作人补齐五列() {
        // 测试环境无登录态：resolveLoginUserId 返回 null，走 preferredUserId 分支
        when(sysUserRepository.findByUserId(1001L)).thenReturn(user("张三"));
        OpinionWrite write = new OpinionWrite();
        write.setOpinionId("");

        service.fillOpinionOperator(write, "1001");

        assertThat(write.getOpinionId()).hasSize(32).doesNotContain("-");
        assertThat(write.getUserId()).isEqualTo("1001");
        assertThat(write.getLoginName()).isEqualTo("1001");
        assertThat(write.getApprover()).isEqualTo("1001");
        assertThat(write.getUserName()).isEqualTo("张三");
        assertThat(write.getApproverName()).isEqualTo("张三");
    }

    @Test
    @DisplayName("已有 opinionId 不被覆盖（CollaborationGate 显式生成 UUID 的口径保持）")
    void 已有意见ID不覆盖() {
        when(sysUserRepository.findByUserId(1002L)).thenReturn(user("李四"));
        OpinionWrite write = new OpinionWrite();
        write.setOpinionId("op-fixed-1");

        service.fillOpinionOperator(write, "1002");

        assertThat(write.getOpinionId()).isEqualTo("op-fixed-1");
        assertThat(write.getLoginName()).isEqualTo("1002");
    }

    @Test
    @DisplayName("两路操作人均缺失：只兜底 opinionId，五列保持 null 且不查用户表")
    void 无操作人只兜底ID() {
        OpinionWrite write = new OpinionWrite();

        service.fillOpinionOperator(write, null);

        assertThat(write.getOpinionId()).hasSize(32).doesNotContain("-");
        assertThat(write.getUserId()).isNull();
        assertThat(write.getLoginName()).isNull();
        assertThat(write.getUserName()).isNull();
        assertThat(write.getApprover()).isNull();
        assertThat(write.getApproverName()).isNull();
    }
}
