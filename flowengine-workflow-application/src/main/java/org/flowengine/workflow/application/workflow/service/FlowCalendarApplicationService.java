package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.vo.FlowCalendarInstanceVO;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261026-chenweihua-流程实例日历查询服务
 *
 * <p>日历视图要把「流程实例」画成有起止的时间条：
 * <ul>
 *   <li>起点 = 实例新建（发起）时间，取 {@code fe_wf_inst_info.start_time}，缺失时退回 {@code create_time}；</li>
 *   <li>终点 = 审核结束时间，取该实例最后一个被办理步骤的 {@code fe_wf_inst_step.deal_time}；
 *       实例尚未办结时返回 {@code null}，前端按「进行中」把色条延伸到当前时刻。</li>
 * </ul>
 *
 * <p>可见范围与「流程审批」页的「全部」Tab 同口径：个人五路并集
 * （待办 ∪ 已办 ∪ 我的申请 ∪ 抄送我的 ∪ 我抄送的），按实例去重。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FlowCalendarApplicationService {

    /** 每路拉取上限：防止单用户实例爆炸式把 JVM 打爆（与 /workflow/task/all 同口径） */
    private static final int PER_SOURCE_CAP = 500;

    /** 日历条目的时间输出格式（无毫秒，前端直接按 yyyy-MM-dd HH:mm:ss 解析） */
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final TaskApplicationService taskApplicationService;
    private final TaskFrontendCompatQueryService taskFrontendCompatQueryService;
    private final InstCcApplicationService instCcApplicationService;
    private final InstStepQueryRepository instStepQueryRepository;

    /**
     * 查某时间区间内要出现在日历上的流程实例。
     *
     * @param userId     当前登录用户ID（由 Controller 用登录态解析后传入，不接受客户端直传）
     * @param rangeStart 区间起点（含）
     * @param rangeEnd   区间终点（含）
     * @return 与区间有交集的流程实例，按新建时间升序
     */
    public List<FlowCalendarInstanceVO> listInRange(String userId, LocalDateTime rangeStart, LocalDateTime rangeEnd) {
        Set<String> instIds = collectPersonalInstIds(userId);
        if (instIds.isEmpty()) {
            return List.of();
        }
        List<String> idList = new ArrayList<>(instIds);

        Map<String, InstInfo> instMap = taskFrontendCompatQueryService.batchInstInfo(idList);
        Map<String, LocalDateTime> endTimeMap = instStepQueryRepository.findLatestDealTimes(idList);
        Map<String, String> handlerMap = taskFrontendCompatQueryService.batchCurhandler(idList);

        // 发起人真实姓名一次性批量取回（避免逐条查用户表）
        List<String> starterIds = instMap.values().stream()
                .map(InstInfo::getStarter)
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .toList();
        Map<String, String> starterNameMap = taskFrontendCompatQueryService.findRealNames(starterIds);

        LocalDateTime now = LocalDateTime.now();
        List<FlowCalendarInstanceVO> result = new ArrayList<>();
        for (String instId : idList) {
            InstInfo inst = instMap.get(instId);
            if (inst == null) {
                continue;
            }
            LocalDateTime startTime = resolveStartTime(inst);
            if (startTime == null) {
                // 没有开始时间的实例画不出起点，跳过（而不是画一条从 1970 年开始的条）
                continue;
            }
            LocalDateTime endTime = endTimeMap.get(instId);
            // 未办结的实例，色条延伸到当前时刻 —— 这样「进行中」在日历上是一条还在走的条
            LocalDateTime effectiveEnd = endTime != null ? endTime : now;
            if (rangeEnd != null && startTime.isAfter(rangeEnd)) {
                continue;
            }
            if (rangeStart != null && effectiveEnd.isBefore(rangeStart)) {
                continue;
            }
            result.add(toCalendarVO(inst, handlerMap.get(instId), starterNameMap, endTime));
        }
        result.sort((a, b) -> a.getStartTime().compareTo(b.getStartTime()));
        return result;
    }

    /**
     * 收集与当前用户相关的全部实例ID（五路并集，按 instId 去重）。
     *
     * <p>口径与「流程审批」页的「全部」Tab 一致：待办 ∪ 已办 ∪ 我的申请 ∪ 抄送我的 ∪ 我抄送的。
     *
     * <p>20261112-chenweihua-性能优化：待办、已办两路改走「只取实例ID」的轻量方法。
     * 原先调 {@code getMyTasks/getMyDoneTasks} 拿完整 TaskVO，只为读其中一个 instId，
     * 却连带把两套列表富化（批量实例 + 当前办理人 + sys_user 姓名 + 步骤按钮配置 + Jackson）
     * 全跑一遍，结果整体丢弃。本方法后续本来就要用这批 instId 走
     * {@link TaskFrontendCompatQueryService#batchInstInfo} 拿实例信息，
     * 富化出来的字段和它高度重叠，属于纯重复开销。
     * 两路查询的 SQL 与审批列表页仍是同一条，可见范围没有任何变化。
     */
    private Set<String> collectPersonalInstIds(String userId) {
        Set<String> instIds = new LinkedHashSet<>();

        // 1) 我的待办
        collectInstIds(taskApplicationService.getMyTaskInstIds(userId), instIds);
        // 2) 我的已办
        collectInstIds(taskApplicationService.getMyDoneTaskInstIds(userId, 0, PER_SOURCE_CAP), instIds);
        // 3) 我的申请
        collectInstIds(taskFrontendCompatQueryService.findMyApplyForUnion(userId, PER_SOURCE_CAP).stream()
                .map(InstInfo::getInstId)
                .toList(), instIds);
        // 4) 抄送我的 + 5) 我抄送的（同一份抄送记录里两个身份字段，合并即可）
        collectInstIds(instCcApplicationService.getByUserId(userId).stream()
                .map(InstCc::getInstId)
                .toList(), instIds);

        return instIds;
    }

    private void collectInstIds(List<String> source, Set<String> target) {
        for (String instId : source) {
            if (instId != null && !instId.isBlank()) {
                target.add(instId);
            }
        }
    }

    /** 实例起点：start_time 优先，缺失时退回 create_time */
    private LocalDateTime resolveStartTime(InstInfo inst) {
        if (inst.getStartime() != null) {
            return inst.getStartime();
        }
        return inst.getCreateTime();
    }

    /** 领域模型 → 日历条目 VO */
    private FlowCalendarInstanceVO toCalendarVO(InstInfo inst,
                                                String curhandler,
                                                Map<String, String> starterNameMap,
                                                LocalDateTime endTime) {
        FlowCalendarInstanceVO vo = new FlowCalendarInstanceVO();
        vo.setInstId(inst.getInstId());
        // 20261127-chenweihua：日历条的标题必须与流程详情页同源 ——
        // 优先 fe_wf_inst_info.name（「工作名称配置」的标题表达式求值写入，详情页 profile.name 就是它），
        // 取不到（未配置表达式）才回落到流程定义名 process_name。
        // 原实现把顺序写反了：先取 process_name，导致日历上只显示「请假申请」，
        // 而详情页显示「请假申请行政管理WF20261127-…」，同一实例两处标题不一致。
        vo.setTitle(inst.getName() != null && !inst.getName().isBlank()
                ? inst.getName()
                : inst.getProcessName());
        vo.setSn(inst.getSn());
        vo.setStarterName(resolveStarterName(inst, starterNameMap));
        vo.setCurhandler(curhandler);
        vo.setStepName(inst.getCurrentStepName());
        vo.setUrgency(inst.getUrgency());
        vo.setBusinessType(inst.getBusinessType());
        vo.setStatus(inst.getStatus());
        vo.setHoldUpStatus(inst.getHoldUpStatus());
        vo.setTimeOutStatus(inst.getTimeOutStatus());
        vo.setStartTime(formatTime(resolveStartTime(inst)));
        vo.setEndTime(formatTime(endTime));
        vo.setTaskId(inst.getTaskid());
        vo.setFormId(inst.getFormId());
        // 20261027-chenweihua-补：前端点日历上的流程条要在新窗口打开流程详情，
        // 详情页 URL 的 definitionId 段用的就是流程键（与审批列表「查看详情」同口径）。
        vo.setProcKey(inst.getProcKey());
        return vo;
    }

    /** 发起人姓名：优先真实姓名，查不到时退回发起人ID（前端会显示成 ID，至少不空着） */
    private String resolveStarterName(InstInfo inst, Map<String, String> starterNameMap) {
        String starter = inst.getStarter();
        if (starter == null || starter.isBlank()) {
            return null;
        }
        String realName = starterNameMap == null ? null : starterNameMap.get(starter);
        return realName != null && !realName.isBlank() ? realName : starter;
    }

    private String formatTime(LocalDateTime time) {
        return time == null ? null : time.format(TIME_FORMATTER);
    }

    /**
     * 供其它场景复用的「实例ID → 最后办理时间」映射。
     *
     * <p>目前只有日历用，单独暴露是为了避免调用方直接依赖 domain 端口。
     */
    public Map<String, LocalDateTime> latestDealTimes(List<String> instIds) {
        Map<String, LocalDateTime> times = new LinkedHashMap<>(instStepQueryRepository.findLatestDealTimes(instIds));
        return times;
    }
}
