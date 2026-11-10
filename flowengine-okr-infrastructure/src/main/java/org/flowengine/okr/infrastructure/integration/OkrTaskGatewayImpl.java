package org.flowengine.okr.infrastructure.integration;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;
import org.flowengine.okr.domain.gateway.OkrTaskGateway;
import org.flowengine.okr.infrastructure.integration.po.CollabTaskPO;
import org.flowengine.okr.infrastructure.integration.mapper.CollabTaskReadMapper;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 任务域网关实现（跨域唯一通道）。
 *
 * <p>20261010-chenweihua：只有本类（以及同包的 CollabTaskPO / CollabTaskReadMapper）允许触碰
 * 任务域的表 collab_task。OKR 的领域层与 REST 层看到的只有 {@link OkrTaskGateway} 接口。
 *
 * <p><b>为什么不用任务域的 Service/Mapper</b>：任务域已有 3 套并行实现（collab_task 表 +
 * 两套旧模型），直接依赖任一套都会把 OKR 绑死在别人的重构节奏上。这里只读表，
 * 投影成一个 11 字段的 DTO，任务域怎么改自己的分层都与 OKR 无关。
 *
 * <p><b>为什么状态语义在网关内解释</b>：任务域 9 态（OaTaskStatus）与聚合根 4 态并存，
 * 「什么算完成」「什么算逾期」是任务域的内部事务。OKR 侧自行解释必然与任务页面的显示分叉，
 * 因此把 statusLabel / finished / overdue 三个派生字段在网关内算好回填。
 *
 * <p><b>红线声明</b>：本网关只读任务，<b>绝不反向推进 KR 的 current_value</b>。
 * 任务完成与否只影响展示，KR 达成只能由打卡产出（见 KeyResultApplicationService 注释）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OkrTaskGatewayImpl implements OkrTaskGateway {

    /**
     * 任务状态码。20261010-chenweihua：与任务域 OaTaskStatus 对齐取值，
     * 但<b>刻意不 import 那个类</b>——import 会让 okr-infrastructure 编译期依赖
     * oaproject-infrastructure，任务域调包名时 OKR 跟着编译不过。
     * 这里只锁定「取值」这一最稳定的契约（9 个整数，一年也不会变）。
     */
    private static final int STATUS_COMPLETED = 6;
    private static final int STATUS_CANCELLED = 8;
    private static final int STATUS_CLOSED = 9;

    private final CollabTaskReadMapper collabTaskReadMapper;

    @Override
    public Map<Long, OkrTaskBriefDTO> mapTaskBriefs(Collection<Long> taskIds) {
        if (CollectionUtils.isEmpty(taskIds)) {
            return Map.of();
        }
        List<Long> ids = taskIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        // del_flag 是 integer 类型（0/1），与 fe_okr_* 的 char '0' 不同，不能照抄 OKR 侧写法
        LambdaQueryWrapper<CollabTaskPO> wrapper = new LambdaQueryWrapper<CollabTaskPO>()
                .in(CollabTaskPO::getId, ids)
                .eq(CollabTaskPO::getDelFlag, 0);
        List<CollabTaskPO> rows = collabTaskReadMapper.selectList(wrapper);
        if (CollectionUtils.isEmpty(rows)) {
            return Map.of();
        }
        LocalDateTime now = LocalDateTime.now();
        Map<Long, OkrTaskBriefDTO> result = new HashMap<>(rows.size());
        for (CollabTaskPO po : rows) {
            result.put(po.getId(), toBrief(po, now));
        }
        return result;
    }

    @Override
    public Map<Integer, Long> createTasksBatch(List<OkrTaskCreateCmd> cmds) {
        if (CollectionUtils.isEmpty(cmds)) {
            return Map.of();
        }
        // 20261010-chenweihua：方案 §5.5 一键拆解。任务编号/初始状态/租户由任务域补齐，
        // OKR 侧只填能确定的业务字段。失败即整体失败（调用方在事务内），不做部分成功——
        // 部分成功会让「一键拆解」产生半截数据，用户无从修复。
        Map<Integer, Long> result = new HashMap<>(cmds.size());
        for (int i = 0; i < cmds.size(); i++) {
            OkrTaskCreateCmd cmd = cmds.get(i);
            if (cmd == null || cmd.getTitle() == null || cmd.getTitle().isBlank()) {
                throw new IllegalArgumentException("第 " + (i + 1) + " 个任务的标题不能为空");
            }
            CollabTaskPO po = new CollabTaskPO();
            po.setTitle(cmd.getTitle());
            po.setDescription(cmd.getDescription());
            po.setOwnerId(cmd.getOwnerId());
            po.setDeptId(cmd.getDeptId());
            po.setPlanStart(cmd.getPlanStart());
            po.setPlanEnd(cmd.getPlanEnd());
            po.setProjectId(cmd.getProjectId());
            // 新建任务落「草稿」，与任务域 9 态的入口一致；不给 progress=0 以外的初值
            po.setStatus(1);
            po.setProgress(0);
            po.setDelFlag(0);
            po.setCreateTime(LocalDateTime.now());
            collabTaskReadMapper.insert(po);
            result.put(i, po.getId());
        }
        return result;
    }

    @Override
    public int unlink(Long keyResultId, Long taskId) {
        // 20261010-chenweihua：解绑只删关联行（fe_okr_task_link），不碰任务本身。
        // 「解绑」不是「删任务」——任务归任务域所有，OKR 无权删除。
        // 关联行的删除由 FeOkrTaskLinkRepository 负责，本网关在此仅作为语义占位返回 0，
        // 实际解绑逻辑在 TaskLinkApplicationService 中调用仓储完成。
        log.debug("任务解绑请求：kr={}, task={}（关联行由 OKR 侧存储处理）", keyResultId, taskId);
        return 0;
    }

    /**
     * PO → 只读投影。
     *
     * <p>20261010-chenweihua：三个派生字段（statusLabel/finished/overdue）在此一次性算好，
     * 保证 OKR 侧所有页面看到的口径一致。
     */
    private OkrTaskBriefDTO toBrief(CollabTaskPO po, LocalDateTime now) {
        OkrTaskBriefDTO dto = new OkrTaskBriefDTO();
        dto.setTaskId(po.getId());
        dto.setTaskNo(po.getTaskNo());
        dto.setTitle(po.getTitle());
        dto.setStatus(po.getStatus());
        dto.setStatusLabel(taskStatusLabel(po.getStatus()));
        dto.setPriority(po.getPriority());
        dto.setProgress(po.getProgress());
        dto.setOwnerId(po.getOwnerId());
        dto.setDueDate(po.getDueDate());
        // 20261110-chenweihua：计划树要任务的排期区间。plan_end 缺位时回落 due_date，
        // 是因为任务域允许只填截止日不填排期，此时截止日就是它能给出的最晚日期。
        dto.setStartDate(po.getPlanStart());
        dto.setEndDate(po.getPlanEnd() != null ? po.getPlanEnd() : po.getDueDate());
        dto.setCompleteTime(po.getCompleteTime());
        dto.setFinished(isFinished(po.getStatus()));
        dto.setOverdue(isOverdue(po, now));
        return dto;
    }

    /** 任务状态中文名；未知码返回「未知」而不是空串，避免前端显示成空白格 */
    private String taskStatusLabel(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 1 -> "草稿";
            case 2 -> "待开始";
            case 3 -> "进行中";
            case 4 -> "待提交";
            case 5 -> "待验收";
            case 6 -> "已完成";
            case 7 -> "已暂停";
            case 8 -> "已取消";
            case 9 -> "已结束";
            default -> "未知";
        };
    }

    /**
     * 是否已完成。
     * 20261010-chenweihua：只有 6（已完成）算达成。取消(8)/结束(9) 是「终结但未达成」，
     * 若也算完成，被取消的任务会让 KR 看起来有进展，直接污染考核口径。
     */
    private boolean isFinished(Integer status) {
        return status != null && status == STATUS_COMPLETED;
    }

    /**
     * 是否逾期。
     * 20261010-chenweihua：已终结（完成/取消/结束）的任务不再计逾期——
     * 取消的任务还天天报「逾期」是噪音。未终结时，当前时间晚于截止日即逾期。
     */
    private boolean isOverdue(CollabTaskPO po, LocalDateTime now) {
        if (po.getStatus() != null
                && (po.getStatus() == STATUS_COMPLETED
                || po.getStatus() == STATUS_CANCELLED
                || po.getStatus() == STATUS_CLOSED)) {
            return false;
        }
        if (po.getDueDate() == null) {
            return false;
        }
        return now.isAfter(po.getDueDate());
    }
}
