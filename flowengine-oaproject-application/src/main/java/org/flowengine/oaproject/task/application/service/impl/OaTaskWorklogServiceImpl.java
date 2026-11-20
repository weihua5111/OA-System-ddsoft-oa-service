package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.OaTaskWorklogCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskWorklogVO;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.application.service.OaTaskWorklogService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskWorklogPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskWorklogMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 任务工时填报与审批服务实现（B-P1-04）
 *
 * <p>填报进入待审批；单日工时超过 {@link OaTaskConstants#DAILY_WORKHOUR_LIMIT}
 * 自动标记异常预警；审批人通过/驳回留痕。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskWorklogServiceImpl implements OaTaskWorklogService {

    /** 待审批 */
    private static final int STATUS_PENDING = 0;
    /** 已通过 */
    private static final int STATUS_APPROVED = 1;
    /** 已驳回 */
    private static final int STATUS_REJECTED = 2;

    /** 正常 */
    private static final int ABNORMAL_NO = 0;
    /** 单日超标准 */
    private static final int ABNORMAL_YES = 1;

    private final CollabTaskWorklogMapper worklogMapper;
    private final OaTaskLogService taskLogService;

    public OaTaskWorklogServiceImpl(CollabTaskWorklogMapper worklogMapper,
                                    OaTaskLogService taskLogService) {
        this.worklogMapper = worklogMapper;
        this.taskLogService = taskLogService;
    }

    @Override
    public List<OaTaskWorklogVO> listByTask(Long taskId) {
        return worklogMapper.selectList(new LambdaQueryWrapper<CollabTaskWorklogPO>()
                        .eq(CollabTaskWorklogPO::getTaskId, taskId)
                        .orderByDesc(CollabTaskWorklogPO::getWorkDate))
                .stream().map(OaTaskWorklogServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    public List<OaTaskWorklogVO> listMine(Long userId, Integer status) {
        return worklogMapper.selectList(new LambdaQueryWrapper<CollabTaskWorklogPO>()
                        .eq(CollabTaskWorklogPO::getCreateBy, userId)
                        .eq(status != null, CollabTaskWorklogPO::getStatus, status)
                        .orderByDesc(CollabTaskWorklogPO::getWorkDate))
                .stream().map(OaTaskWorklogServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    public Long create(OaTaskWorklogCreateDTO dto, Long userId) {
        CollabTaskWorklogPO po = new CollabTaskWorklogPO();
        po.setTaskId(dto.taskId());
        po.setWorkDate(dto.workDate());
        po.setHours(dto.hours() == null ? 0 : dto.hours());
        po.setContent(dto.content());
        po.setStatus(STATUS_PENDING);
        po.setAbnormalFlag(po.getHours() > OaTaskConstants.DAILY_WORKHOUR_LIMIT ? ABNORMAL_YES : ABNORMAL_NO);
        po.setCreateBy(userId);
        worklogMapper.insert(po);
        // 20261120-chenweihua 补操作日志：登记工时
        taskLogService.record(dto.taskId(), "worklog", "登记工时", null, po.getHours() + "小时",
                userId, LoginHelper.getUsername());
        return po.getId();
    }

    @Override
    public void approve(Long id, String comment, Long userId, String userName) {
        CollabTaskWorklogPO po = getPending(id);
        po.setStatus(STATUS_APPROVED);
        po.setAuditUserId(userId);
        po.setAuditUserName(userName);
        po.setAuditComment(StringUtils.hasText(comment) ? comment : "同意");
        po.setAuditTime(LocalDateTime.now());
        worklogMapper.updateById(po);
        // 20261120-chenweihua 补操作日志：工时审批通过
        taskLogService.record(po.getTaskId(), "worklog", "工时审批通过", "待审批", "已通过", userId, userName);
    }

    @Override
    public void reject(Long id, String comment, Long userId, String userName) {
        CollabTaskWorklogPO po = getPending(id);
        po.setStatus(STATUS_REJECTED);
        po.setAuditUserId(userId);
        po.setAuditUserName(userName);
        po.setAuditComment(StringUtils.hasText(comment) ? comment : "驳回");
        po.setAuditTime(LocalDateTime.now());
        worklogMapper.updateById(po);
        // 20261120-chenweihua 补操作日志：工时审批驳回
        taskLogService.record(po.getTaskId(), "worklog", "工时审批驳回", "待审批", "已驳回", userId, userName);
    }

    /** 取出待审批记录，非待审批则拒绝审批。 */
    private CollabTaskWorklogPO getPending(Long id) {
        CollabTaskWorklogPO po = worklogMapper.selectById(id);
        if (po == null) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("工时记录不存在: id=" + id);
        }
        if (!Objects.equals(po.getStatus(), STATUS_PENDING)) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("该工时记录已审批，不能重复操作");
        }
        return po;
    }

    private static OaTaskWorklogVO toVO(CollabTaskWorklogPO po) {
        return new OaTaskWorklogVO(
                po.getId(),
                po.getTaskId(),
                po.getWorkDate(),
                po.getHours(),
                po.getContent(),
                po.getStatus(),
                statusName(po.getStatus()),
                po.getAbnormalFlag(),
                po.getAuditUserId(),
                po.getAuditUserName(),
                po.getAuditComment(),
                po.getAuditTime()
        );
    }

    private static String statusName(Integer status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case STATUS_PENDING -> "待审批";
            case STATUS_APPROVED -> "已通过";
            case STATUS_REJECTED -> "已驳回";
            default -> "未知";
        };
    }
}