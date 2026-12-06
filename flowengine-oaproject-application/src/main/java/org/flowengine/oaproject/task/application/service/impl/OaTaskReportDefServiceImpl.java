package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.dto.OaTaskReportDefDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportDefVO;
import org.flowengine.oaproject.task.application.service.OaTaskReportDefService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReportDefPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskReportDefMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 自定义报表服务实现（B-P4-01）
 *
 * <p>生成逻辑：按报表 scope 拉取任务集合，统计「按状态分布 / 总数 / 逾期数 / 平均进度」，
 * 结果作为可渲染摘要返回，并刷新 lastGenerateTime。订阅调度由 {@link #generateSubscribed()} 驱动。
 *
 */
@Service
public class OaTaskReportDefServiceImpl implements OaTaskReportDefService {

    private static final Logger log = LoggerFactory.getLogger(OaTaskReportDefServiceImpl.class);

    private final CollabTaskReportDefMapper reportDefMapper;
    private final CollabTaskMapper taskMapper;
    private final org.flowengine.application.im.service.ImMailService imMailService;

    public OaTaskReportDefServiceImpl(CollabTaskReportDefMapper reportDefMapper,
                                      CollabTaskMapper taskMapper,
                                      org.flowengine.application.im.service.ImMailService imMailService) {
        this.reportDefMapper = reportDefMapper;
        this.taskMapper = taskMapper;
        this.imMailService = imMailService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(OaTaskReportDefDTO dto, Long userId) {
        CollabTaskReportDefPO po;
        if (dto.id() != null) {
            po = reportDefMapper.selectById(dto.id());
            if (po == null) {
                po = new CollabTaskReportDefPO();
            }
        } else {
            po = new CollabTaskReportDefPO();
        }
        po.setName(dto.name());
        po.setConfigJson(dto.configJson());
        po.setScope(dto.scope() == null ? "all" : dto.scope());
        po.setProjectId(dto.projectId());
        po.setScheduleCron(dto.scheduleCron());
        po.setEnabled(dto.enabled() == null ? 1 : dto.enabled());
        if (po.getId() == null) {
            po.setCreatorId(userId);
            po.setCreateTime(LocalDateTime.now());
            reportDefMapper.insert(po);
        } else {
            po.setUpdateTime(LocalDateTime.now());
            reportDefMapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public List<OaTaskReportDefVO> listMine(Long userId) {
        return reportDefMapper.selectList(Wrappers.<CollabTaskReportDefPO>lambdaQuery()
                        .eq(CollabTaskReportDefPO::getCreatorId, userId)
                        .orderByDesc(CollabTaskReportDefPO::getCreateTime))
                .stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public void delete(Long id, Long userId) {
        CollabTaskReportDefPO po = reportDefMapper.selectById(id);
        if (po == null) {
            return;
        }
        reportDefMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Map<String, Object>> generate(Long id) {
        CollabTaskReportDefPO po = getExisting(id);
        List<CollabTaskPO> tasks = loadTasks(po.getScope(), po.getProjectId(), po.getCreatorId());

        // 按状态分布
        Map<String, Object> dist = new LinkedHashMap<>();
        for (CollabTaskPO t : tasks) {
            String name = OaTaskStatus.nameOf(t.getStatus());
            dist.merge(name, 1, (a, b) -> ((Number) a).intValue() + 1);
        }
        // dueDate 为 LocalDateTime，与当天日期比较时先取 toLocalDate()，避免类型不匹配
        long overdue = tasks.stream().filter(t -> t.getDueDate() != null
                && t.getStatus() != null
                && t.getStatus() == OaTaskStatus.PENDING
                && t.getDueDate().toLocalDate().isBefore(java.time.LocalDate.now())).count();
        double avgProgress = tasks.stream().mapToInt(t -> t.getProgress() == null ? 0 : t.getProgress())
                .average().orElse(0);

        List<Map<String, Object>> result = new ArrayList<>();
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", tasks.size());
        summary.put("overdue", overdue);
        summary.put("avgProgress", avgProgress);
        summary.put("statusDistribution", dist);
        result.add(summary);

        po.setLastGenerateTime(LocalDateTime.now());
        reportDefMapper.updateById(po);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int generateSubscribed() {
        List<CollabTaskReportDefPO> subscribed = reportDefMapper.selectList(
                Wrappers.<CollabTaskReportDefPO>lambdaQuery()
                        .eq(CollabTaskReportDefPO::getEnabled, 1)
                        .isNotNull(CollabTaskReportDefPO::getScheduleCron)
                        .ne(CollabTaskReportDefPO::getScheduleCron, ""));
        int count = 0;
        for (CollabTaskReportDefPO po : subscribed) {
            List<Map<String, Object>> rows = generate(po.getId());
            // P2-11：订阅报表邮件投递（站内邮件留痕）；失败仅记日志，不影响生成
            try {
                if (po.getCreatorId() != null) {
                    StringBuilder content = new StringBuilder("订阅报表「").append(po.getName()).append("」最新生成结果：\n");
                    for (Map<String, Object> row : rows) {
                        content.append(row).append('\n');
                    }
                    org.flowengine.im.domain.model.entity.ImMail mail = new org.flowengine.im.domain.model.entity.ImMail();
                    mail.setTitle("订阅报表：" + po.getName());
                    mail.setOverview("报表已生成，共 " + rows.size() + " 项指标");
                    mail.setContent(content.toString());
                    mail.setSenderId(0L);
                    mail.setSenderName("任务系统");
                    mail.setStatus(org.flowengine.im.domain.model.entity.ImMail.STATUS_SENT);
                    // 20261206-chenweihua：定时任务线程没有登录上下文，必须走系统通道
                    // sendBySystem，走 send() 会抛「用户未登录」导致订阅报表邮件从未投递。
                    imMailService.sendBySystem(mail, java.util.List.of(po.getCreatorId()));
                }
            } catch (Exception e) {
                log.error("[P2-11] 订阅报表邮件投递失败 defId={}", po.getId(), e);
            }
            count++;
        }
        if (count > 0) {
            log.info("[B-P4-01] Subscribed report generated, count={}", count);
        }
        return count;
    }

    // ==================== 内部工具 ====================

    private List<CollabTaskPO> loadTasks(String scope, Long projectId, Long creatorId) {
        if (projectId != null) {
            return taskMapper.selectList(Wrappers.<CollabTaskPO>lambdaQuery()
                    .eq(CollabTaskPO::getProjectId, projectId));
        }
        if ("my".equalsIgnoreCase(scope)) {
            return taskMapper.selectList(Wrappers.<CollabTaskPO>lambdaQuery()
                    .eq(CollabTaskPO::getCreatorId, creatorId));
        }
        if ("project".equalsIgnoreCase(scope)) {
            return List.of();
        }
        return taskMapper.selectList(null);
    }

    private CollabTaskReportDefPO getExisting(Long id) {
        CollabTaskReportDefPO po = reportDefMapper.selectById(id);
        if (po == null) {
            throw new MybatisPlusException("报表定义不存在: id=" + id);
        }
        return po;
    }

    private OaTaskReportDefVO toVO(CollabTaskReportDefPO po) {
        return new OaTaskReportDefVO(po.getId(), po.getName(), po.getConfigJson(), po.getScope(),
                po.getProjectId(), po.getCreatorId(), po.getScheduleCron(), po.getEnabled(),
                po.getLastGenerateTime(), po.getCreateTime(), po.getUpdateTime());
    }
}