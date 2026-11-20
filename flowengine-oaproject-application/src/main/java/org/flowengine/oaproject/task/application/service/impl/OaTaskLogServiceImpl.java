package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.OaTaskLogVO;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.application.service.OaTaskPermService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskMemberPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskLogPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskLogMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMemberMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 任务操作日志服务实现（B-P2-03）
 *
 * <p>审计级只读，不提供任何删除方法。diff 通过对比 beforeValue/afterValue 得出。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskLogServiceImpl implements OaTaskLogService {

    private final CollabTaskLogMapper logMapper;
    private final CollabTaskMapper taskMapper;
    private final CollabTaskMemberMapper memberMapper;
    private final OaTaskPermService taskPermService;

    public OaTaskLogServiceImpl(CollabTaskLogMapper logMapper,
                                CollabTaskMapper taskMapper,
                                CollabTaskMemberMapper memberMapper,
                                OaTaskPermService taskPermService) {
        this.logMapper = logMapper;
        this.taskMapper = taskMapper;
        this.memberMapper = memberMapper;
        this.taskPermService = taskPermService;
    }

    @Override
    public void record(Long taskId, String actionType, String desc,
                       String before, String after, Long operatorId, String operatorName) {
        // 20261120-chenweihua 与 OaTaskServiceImpl.writeLog 同口径：逐字段落审计表，
        // 事务随调用方（调用方须在操作成功后调用，失败不记日志）
        CollabTaskLogPO log = new CollabTaskLogPO();
        log.setTaskId(taskId);
        log.setActionType(actionType);
        log.setActionDesc(desc);
        log.setBeforeValue(before);
        log.setAfterValue(after);
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorName);
        log.setCreateTime(LocalDateTime.now());
        logMapper.insert(log);
    }

    @Override
    public IPage<OaTaskLogVO> pageLog(Long taskId, Long operatorId, String actionType,
                                      long pageNo, long pageSize) {
        // 数据范围：普通成员要么限定本人操作日志，要么只能看自己参与任务的日志
        Long currentUser = LoginHelper.getUserId();
        boolean privileged = isPrivileged(currentUser);
        if (!privileged) {
            if (taskId != null) {
                assertCollaborator(taskId, currentUser);
            } else {
                operatorId = currentUser;
            }
        }
        long current = Math.max(1, pageNo);
        long size = Math.max(1, Math.min(200, pageSize));
        Page<CollabTaskLogPO> page = new Page<>(current, size);
        logMapper.selectPage(page, Wrappers.<CollabTaskLogPO>lambdaQuery()
                .eq(taskId != null, CollabTaskLogPO::getTaskId, taskId)
                .eq(operatorId != null, CollabTaskLogPO::getOperatorId, operatorId)
                .eq(actionType != null && !actionType.isBlank(), CollabTaskLogPO::getActionType, actionType)
                .orderByDesc(CollabTaskLogPO::getId));
        Page<OaTaskLogVO> result = new Page<>(current, size, page.getTotal());
        result.setRecords(page.getRecords().stream()
                .map(OaTaskLogServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public List<OaTaskLogVO> listByTask(Long taskId) {
        Long currentUser = LoginHelper.getUserId();
        if (!isPrivileged(currentUser)) {
            assertCollaborator(taskId, currentUser);
        }
        List<CollabTaskLogPO> rows = logMapper.selectList(Wrappers.<CollabTaskLogPO>lambdaQuery()
                .eq(taskId != null, CollabTaskLogPO::getTaskId, taskId)
                .orderByAsc(CollabTaskLogPO::getId));
        return rows.stream().map(OaTaskLogServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    public String exportCsv(Long taskId, Long operatorId, String actionType) {
        Long currentUser = LoginHelper.getUserId();
        boolean privileged = isPrivileged(currentUser);
        if (!privileged) {
            if (taskId != null) {
                assertCollaborator(taskId, currentUser);
            } else {
                operatorId = currentUser;
            }
        }
        List<CollabTaskLogPO> rows = logMapper.selectList(Wrappers.<CollabTaskLogPO>lambdaQuery()
                .eq(taskId != null, CollabTaskLogPO::getTaskId, taskId)
                .eq(operatorId != null, CollabTaskLogPO::getOperatorId, operatorId)
                .eq(actionType != null && !actionType.isBlank(), CollabTaskLogPO::getActionType, actionType)
                .orderByAsc(CollabTaskLogPO::getId));
        StringBuilder csv = new StringBuilder("id,taskId,actionType,actionDesc,beforeValue,afterValue,"
                + "operatorId,operatorName,createTime\n");
        for (CollabTaskLogPO po : rows) {
            csv.append(po.getId()).append(',')
                    .append(po.getTaskId()).append(',')
                    .append(csvCell(po.getActionType())).append(',')
                    .append(csvCell(po.getActionDesc())).append(',')
                    .append(csvCell(po.getBeforeValue())).append(',')
                    .append(csvCell(po.getAfterValue())).append(',')
                    .append(po.getOperatorId()).append(',')
                    .append(csvCell(po.getOperatorName())).append(',')
                    .append(po.getCreateTime()).append('\n');
        }
        return csv.toString();
    }

    private boolean isPrivileged(Long userId) {
        String role = taskPermService.roleOf(userId);
        return OaTaskPermService.ROLE_SYSTEM.equals(role) || OaTaskPermService.ROLE_LEADER.equals(role);
    }

    /** 指定任务读取/导出日志前，校验当前用户为该任务创建人、负责人、参与者或成员。 */
    private void assertCollaborator(Long taskId, Long userId) {
        if (taskId == null) {
            throw new ServiceException("无权查看任务日志：请指定你参与的任务");
        }
        CollabTaskPO po = taskMapper.selectById(taskId);
        if (po == null) {
            throw new ServiceException("任务不存在");
        }
        if (Objects.equals(po.getCreatorId(), userId)
                || Objects.equals(po.getCreateBy(), userId)
                || Objects.equals(po.getOwnerId(), userId)
                || inIdCsv(po.getParticipantIds(), userId)
                || memberMapper.selectCount(Wrappers.<CollabTaskMemberPO>lambdaQuery()
                        .eq(CollabTaskMemberPO::getTaskId, taskId)
                        .eq(CollabTaskMemberPO::getUserId, userId)) > 0) {
            return;
        }
        throw new ServiceException("无权查看该任务日志");
    }

    private boolean inIdCsv(String csv, Long userId) {
        if (csv == null || csv.isBlank() || userId == null) {
            return false;
        }
        for (String s : csv.split(",")) {
            if (String.valueOf(userId).equals(s.trim())) {
                return true;
            }
        }
        return false;
    }

    /** CSV 单元格转义：逗号/引号/换行统一加双引号。 */
    private static String csvCell(String v) {
        if (v == null) {
            return "";
        }
        String escaped = v.replace("\"", "\"\"").replace("\n", " ").replace("\r", " ");
        if (escaped.indexOf(',') >= 0 || escaped.indexOf('"') >= 0 || escaped.indexOf(' ') >= 0) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }

    private static OaTaskLogVO toVO(CollabTaskLogPO po) {
        boolean changed = !Objects.equals(po.getBeforeValue(), po.getAfterValue());
        return new OaTaskLogVO(po.getId(), po.getTaskId(), po.getActionType(), po.getActionDesc(),
                po.getBeforeValue(), po.getAfterValue(), po.getOperatorId(), po.getOperatorName(),
                po.getCreateTime(), changed);
    }
}