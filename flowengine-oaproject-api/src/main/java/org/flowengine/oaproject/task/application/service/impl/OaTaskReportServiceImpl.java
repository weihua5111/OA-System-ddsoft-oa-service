package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.oaproject.task.application.dto.OaTaskReportCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportReviewDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportVO;
import org.flowengine.oaproject.task.application.dto.OaTaskTeamSummaryVO;
import org.flowengine.oaproject.task.application.service.OaTaskReportService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskChecklistPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReportPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReviewActionPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskChecklistMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskReportMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskReviewActionMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * OA任务汇报服务实现（B-P1-05 真持久化）
 *
 * <p>将原空壳实现落库到 collab_task_report，并新增上级批阅、整改转子任务/检查项、
 * 团队周报汇总能力。显式 bean 名 "oaProjectTaskReportServiceImpl" 用于和
 * org.flowengine.community.application 下同名 Impl 区分，避免 Bean 冲突。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service("oaProjectTaskReportServiceImpl")
public class OaTaskReportServiceImpl implements OaTaskReportService {

    /** 未批阅 */
    private static final int REVIEW_NONE = 0;
    /** 已批阅 */
    private static final int REVIEW_DONE = 1;

    private final CollabTaskReportMapper reportMapper;
    private final CollabTaskChecklistMapper checklistMapper;
    private final CollabTaskReviewActionMapper reviewActionMapper;

    public OaTaskReportServiceImpl(CollabTaskReportMapper reportMapper,
                                   CollabTaskChecklistMapper checklistMapper,
                                   CollabTaskReviewActionMapper reviewActionMapper) {
        this.reportMapper = reportMapper;
        this.checklistMapper = checklistMapper;
        this.reviewActionMapper = reviewActionMapper;
    }

    @Override
    public List<OaTaskReportVO> getReportList(Long taskId) {
        return reportMapper.selectList(new LambdaQueryWrapper<CollabTaskReportPO>()
                        .eq(CollabTaskReportPO::getTaskId, taskId)
                        .orderByDesc(CollabTaskReportPO::getCreateTime))
                .stream().map(OaTaskReportServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    public List<OaTaskReportVO> getReportListByOrderId(String orderId) {
        if (!StringUtils.hasText(orderId)) {
            return List.of();
        }
        try {
            Long taskId = Long.valueOf(orderId.trim());
            return getReportList(taskId);
        } catch (NumberFormatException e) {
            return List.of();
        }
    }

    @Override
    public List<OaTaskReportVO> getReportListByUserId(Long userId) {
        return reportMapper.selectList(new LambdaQueryWrapper<CollabTaskReportPO>()
                        .eq(CollabTaskReportPO::getCreateBy, userId)
                        .orderByDesc(CollabTaskReportPO::getCreateTime))
                .stream().map(OaTaskReportServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    public IPage<OaTaskReportVO> getReportPage(Long taskId, int pageNo, int pageSize) {
        long total = reportMapper.selectCount(new LambdaQueryWrapper<CollabTaskReportPO>()
                .eq(CollabTaskReportPO::getTaskId, taskId));
        Page<OaTaskReportVO> page = new Page<>(pageNo, pageSize, total);
        List<CollabTaskReportPO> rows = reportMapper.selectList(new LambdaQueryWrapper<CollabTaskReportPO>()
                .eq(CollabTaskReportPO::getTaskId, taskId)
                .orderByDesc(CollabTaskReportPO::getCreateTime)
                .last("LIMIT " + pageSize + " OFFSET " + (long) (pageNo - 1) * pageSize));
        page.setRecords(rows.stream().map(OaTaskReportServiceImpl::toVO).collect(Collectors.toList()));
        return page;
    }

    @Override
    public OaTaskReportVO getReportDetail(Long id) {
        CollabTaskReportPO po = getOrNull(id);
        return po == null ? null : toVO(po);
    }

    @Override
    public Long createReport(OaTaskReportCreateDTO dto, Long userId, String userName) {
        CollabTaskReportPO po = new CollabTaskReportPO();
        po.setTaskId(dto.taskId());
        po.setReportType("daily");
        po.setContent(dto.content());
        po.setWorkDate(LocalDate.now().toString());
        po.setReviewStatus(REVIEW_NONE);
        po.setCreateBy(userId);
        reportMapper.insert(po);
        log.info("[OaTaskReportService] 创建汇报, taskId={}, id={}", dto.taskId(), po.getId());
        return po.getId();
    }

    @Override
    public void updateReport(Long id, OaTaskReportCreateDTO dto, Long userId) {
        CollabTaskReportPO po = getOrNull(id);
        if (po == null) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("汇报不存在: id=" + id);
        }
        po.setContent(dto.content());
        // 修改后回到未批阅状态，需重新批阅
        po.setReviewStatus(REVIEW_NONE);
        reportMapper.updateById(po);
    }

    @Override
    public void deleteReport(Long id, Long userId) {
        CollabTaskReportPO po = getOrNull(id);
        if (po == null) {
            return;
        }
        reportMapper.deleteById(id);
    }

    @Override
    public void likeReport(Long id) {
        // 点赞量未建模；留空实现，避免破坏既有接口契约
        log.info("[OaTaskReportService] 点赞汇报, id={}", id);
    }

    @Override
    public List<OaTaskReportVO> getMyReports(Long userId) {
        return getReportListByUserId(userId);
    }

    @Override
    public void reviewReport(Long id, OaTaskReportReviewDTO dto, Long reviewerId, String reviewerName) {
        CollabTaskReportPO po = getOrNull(id);
        if (po == null) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("汇报不存在: id=" + id);
        }
        po.setReviewStatus(REVIEW_DONE);
        po.setReviewComment(dto.reviewComment());
        po.setReviewerId(reviewerId);
        po.setReviewerName(reviewerName);
        po.setReviewTime(LocalDateTime.now());
        reportMapper.updateById(po);
    }

    @Override
    public Long convertToChecklist(Long reportId, String content, Long userId) {
        if (!StringUtils.hasText(content)) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("整改要求不能为空");
        }
        CollabTaskReportPO po = getOrNull(reportId);
        if (po == null) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("汇报不存在: reportId=" + reportId);
        }
        // 生成检查项
        CollabTaskChecklistPO item = new CollabTaskChecklistPO();
        item.setTaskId(po.getTaskId());
        item.setTitle(content);
        item.setChecked(0);
        item.setSortOrder(0);
        item.setCreateBy(userId);
        checklistMapper.insert(item);
        // 记录整改动作（闭环留痕）
        CollabTaskReviewActionPO action = new CollabTaskReviewActionPO();
        action.setReportId(reportId);
        action.setTaskId(po.getTaskId());
        action.setActionType("checklist");
        action.setTargetId(item.getId());
        action.setContent(content);
        action.setCreateBy(userId);
        reviewActionMapper.insert(action);
        return item.getId();
    }

    @Override
    public List<OaTaskTeamSummaryVO> teamSummary(String workDatePrefix, int limit) {
        LambdaQueryWrapper<CollabTaskReportPO> wrapper = new LambdaQueryWrapper<CollabTaskReportPO>()
                .like(StringUtils.hasText(workDatePrefix), CollabTaskReportPO::getWorkDate, workDatePrefix)
                .orderByDesc(CollabTaskReportPO::getCreateTime)
                .last(limit > 0 ? "LIMIT " + limit : "");
        List<CollabTaskReportPO> rows = reportMapper.selectList(wrapper);
        // 按 (汇报人, 归属周期) 分组
        Map<String, List<CollabTaskReportPO>> groups = rows.stream().collect(
                Collectors.groupingBy(r -> groupKey(r.getCreateBy(), r.getWorkDate()), LinkedHashMap::new,
                        Collectors.toList()));
        List<OaTaskTeamSummaryVO> result = new ArrayList<>();
        groups.forEach((key, list) -> {
            CollabTaskReportPO first = list.get(0);
            long reviewed = list.stream().filter(r -> r.getReviewStatus() != null && r.getReviewStatus() == REVIEW_DONE).count();
            result.add(new OaTaskTeamSummaryVO(
                    first.getCreateBy(),
                    null,
                    first.getWorkDate(),
                    list.size(),
                    reviewed,
                    list.stream().map(OaTaskReportServiceImpl::toVO).collect(Collectors.toList())
            ));
        });
        return result;
    }

    private String groupKey(Long createBy, String workDate) {
        return (createBy == null ? "0" : createBy) + "#" + (workDate == null ? "" : workDate);
    }

    private CollabTaskReportPO getOrNull(Long id) {
        return id == null ? null : reportMapper.selectById(id);
    }

    private static OaTaskReportVO toVO(CollabTaskReportPO po) {
        OaTaskReportVO.TaskMemberVO member = new OaTaskReportVO.TaskMemberVO(po.getCreateBy(), null, null);
        return new OaTaskReportVO(
                po.getId(),
                po.getTaskId(),
                member,
                po.getReportType(),
                po.getReviewStatus() != null && po.getReviewStatus() == REVIEW_DONE ? "已批阅" : "未批阅",
                po.getWorkDate(),
                po.getContent(),
                null,
                java.util.List.of(),
                po.getCreateTime() == null ? null : po.getCreateTime().toString()
        );
    }
}