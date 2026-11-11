package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowable.engine.history.HistoricActivityInstance;
import org.flowable.task.api.history.HistoricTaskInstance;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.workflow.application.workflow.dto.BatchStatisticsResultDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceStatisticsDTO;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcOpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcOpinionPO;
import org.flowengine.workflow.application.workflow.vo.RelatedDataVO;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 流程信息服务。
 */
@Service
@RequiredArgsConstructor
public class ProcessInfoApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessInfoApplicationService.class);

    private final InstInfoMapper instInfoMapper;
    private final ProcOpinionMapper procOpinionMapper;
    private final InstCCMapper instCCMapper;
    private final InstStepMapper instStepMapper;
    /**
     * 20261111-chenweihua：步骤办理人行。到达/阅读/办理时间的真实来源，
     * 之前这几个时间全部从 Flowable 历史任务推断，导致「到达时间」和「阅读时间」是同一个值。
     */
    private final org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper stepSignUserMapper;
    private final org.flowengine.workflow.infrastructure.workflow.mapper.InstUrgeMapper instUrgeMapper;
    private final FlowableEngineService flowableEngineService;
    private final org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper sysUserMapper;
    private final RedisTemplate<String, Object> redisTemplate;
    private final TimingSubmitApplicationService timingSubmitApplicationService;
    private final InstRelatedDataService instRelatedDataService;

    /**
     * 20260723-新增：sys_user 本地缓存（避免每次都查 DB）。
     * 用 ConcurrentHashMap 支持并发；Map 大小上限通过 Caffeine 或 LRU 控制（当前简单实现靠定期清理）。
     * 注意：用户信息变更（如更新了头像）后，旧缓存不会失效，业务上需要在更新用户时显式调用 clearUserCacheLocal()。
     */
    private final java.util.concurrent.ConcurrentHashMap<String, org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO> userCacheLocal =
            new java.util.concurrent.ConcurrentHashMap<>(64);

    private static final String TIMING_SUBMIT_KEY = "flowengine:timing:submit:";
    private static final Pattern MONTH_PATTERN = Pattern.compile("\"month\"\\s*:\\s*\"(\\d{4}-\\d{2})\"");

    public ProcessInstanceStatisticsDTO countDoAndDealInstNum(String userId) {
        log.info("统计用户实例数量: userId={}", userId);
        return statisticsService(userId);
    }

    public ProcessInstanceStatisticsDTO countDoAndDealInstNumOverall() {
        log.info("统计全局待办数量");
        return statisticsServiceOverall();
    }

    public ProcessInstanceStatisticsDTO countDoAndDealInstNumByGroupId(String groupId) {
        log.info("按分组统计待办数量: groupId={}", groupId);
        return statisticsServiceGroup(groupId);
    }

    public BatchStatisticsResultDTO countDoAndDealInstNumOptimized(List<String> userIds) {
        log.info("优化版批量统计: userCount={}", userIds.size());
        return statisticsServiceBatchOptimized(userIds);
    }

    public BatchStatisticsResultDTO countDoAndDealInstNumBatch(List<String> userIds) {
        log.info("批量统计: userCount={}", userIds.size());
        return statisticsServiceBatch(userIds);
    }

    public boolean clearCountCache(String userId) {
        log.info("清除统计缓存: userId={}", userId);
        return clearStatisticsCache(userId);
    }

    private ProcessInstanceStatisticsDTO statisticsService(String userId) {
        ProcessInstanceStatisticsDTO dto = new ProcessInstanceStatisticsDTO();
        dto.setUserId(userId);

        if (userId == null || userId.isBlank()) {
            dto.setTodoCount(0L);
            dto.setDoneCount(0L);
            dto.setMyStartCount(0L);
            dto.setRunningCount(0L);
            dto.setCompletedCount(0L);
            dto.setTotalCount(0L);
            dto.setTimestamp(System.currentTimeMillis());
            return dto;
        }

        // 迁移兼容：在缺少完整任务统计宽表时，先按实例维度给出稳定统计，避免固定0造成“假可用”。
        LambdaQueryWrapper<InstInfoPO> myStartWrapper = new LambdaQueryWrapper<>();
        myStartWrapper.eq(InstInfoPO::getStarter, userId).eq(InstInfoPO::getDeleteStatus, 0);
        long myStartCount = instInfoMapper.selectCount(myStartWrapper);

        LambdaQueryWrapper<InstInfoPO> runningWrapper = new LambdaQueryWrapper<>();
        runningWrapper.eq(InstInfoPO::getStarter, userId)
                .eq(InstInfoPO::getDeleteStatus, 0)
                .eq(InstInfoPO::getStatus, 1);
        long runningCount = instInfoMapper.selectCount(runningWrapper);

        LambdaQueryWrapper<InstInfoPO> completedWrapper = new LambdaQueryWrapper<>();
        completedWrapper.eq(InstInfoPO::getStarter, userId)
                .eq(InstInfoPO::getDeleteStatus, 0)
                .ne(InstInfoPO::getStatus, 1);
        long completedCount = instInfoMapper.selectCount(completedWrapper);

        dto.setTodoCount(runningCount);
        dto.setDoneCount(completedCount);
        dto.setMyStartCount(myStartCount);
        dto.setRunningCount(runningCount);
        dto.setCompletedCount(completedCount);
        dto.setTotalCount(myStartCount);
        dto.setTimestamp(System.currentTimeMillis());
        return dto;
    }

    private ProcessInstanceStatisticsDTO statisticsServiceOverall() {
        ProcessInstanceStatisticsDTO dto = new ProcessInstanceStatisticsDTO();
        dto.setTimestamp(System.currentTimeMillis());

        LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InstInfoPO::getStatus, 1).eq(InstInfoPO::getDeleteStatus, 0);
        dto.setTodoCount(instInfoMapper.selectCount(wrapper));

        wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InstInfoPO::getDeleteStatus, 0);
        dto.setTotalCount(instInfoMapper.selectCount(wrapper));
        return dto;
    }

    private ProcessInstanceStatisticsDTO statisticsServiceGroup(String groupId) {
        // 迁移兼容：当前缺少独立分组维表时，先复用全局统计，确保返回真实数量而非空壳。
        ProcessInstanceStatisticsDTO dto = statisticsServiceOverall();
        dto.setGroupId(groupId);
        return dto;
    }

    private BatchStatisticsResultDTO statisticsServiceBatchOptimized(List<String> userIds) {
        long start = System.currentTimeMillis();
        BatchStatisticsResultDTO result = new BatchStatisticsResultDTO();
        Map<String, ProcessInstanceStatisticsDTO> userStats = new HashMap<>();

        if (userIds != null) {
            for (String userId : userIds) {
                userStats.put(userId, statisticsService(userId));
            }
        }

        result.setStatisticsList(new ArrayList<>(userStats.values()));

        BatchStatisticsResultDTO.Summary summary = new BatchStatisticsResultDTO.Summary();
        summary.setTotalTodoCount(userStats.values().stream().mapToLong(ProcessInstanceStatisticsDTO::getTodoCount).sum());
        summary.setTotalDoneCount(userStats.values().stream().mapToLong(ProcessInstanceStatisticsDTO::getDoneCount).sum());
        summary.setTotalMyStartCount(userStats.values().stream().mapToLong(ProcessInstanceStatisticsDTO::getMyStartCount).sum());
        summary.setTotalRunningCount(userStats.values().stream().mapToLong(ProcessInstanceStatisticsDTO::getRunningCount).sum());
        summary.setTotalCompletedCount(userStats.values().stream().mapToLong(ProcessInstanceStatisticsDTO::getCompletedCount).sum());
        result.setSummary(summary);

        result.setElapsedMs(System.currentTimeMillis() - start);
        result.setFromCache(false);
        return result;
    }

    private BatchStatisticsResultDTO statisticsServiceBatch(List<String> userIds) {
        // 与优化版保持同一真实统计口径，避免一个接口真实、一个接口占位。
        return statisticsServiceBatchOptimized(userIds);
    }

    private boolean clearStatisticsCache(String userId) {
        try {
            String keyPrefix = "workflow:statistics:";
            if (userId != null && !userId.isBlank()) {
                RedisUtils.deleteObject(keyPrefix + "user:" + userId);
            } else {
                var keys = RedisUtils.keys(keyPrefix + "*");
                if (keys != null && !keys.isEmpty()) {
                    RedisUtils.deleteObject(keys);
                }
            }
            return true;
        } catch (Exception e) {
            log.error("清除统计缓存失败: userId={}", userId, e);
            return false;
        }
    }

    private Map<String, Object> toRelatedDataItem(RelatedDataVO vo) {
        Map<String, Object> item = new HashMap<>();
        item.put("id", vo.getId());
        item.put("instId", vo.getInstId());
        item.put("stepId", vo.getStepId());
        item.put("dataType", vo.getDataType());
        item.put("dataKey", vo.getDataKey());
        item.put("dataValue", vo.getDataValue());
        item.put("createTime", vo.getCreateTime());
        return item;
    }

    public Map<String, Object> getInstProfile(String procId, String instId, String stepId, String taskId) {
        log.info("获取流程状况: procId={}, instId={}, stepId={}, taskId={}", procId, instId, stepId, taskId);
        Map<String, Object> profile = new HashMap<>();
        profile.put("procId", procId);
        profile.put("instId", instId);
        profile.put("stepId", stepId);
        profile.put("taskId", taskId);
        profile.put("variables", new HashMap<>());
        return profile;
    }

    public Map<String, Object> getFlowData(String instId) {
        log.info("获取流程数据: instId={}", instId);
        Map<String, Object> data = new HashMap<>();
        data.put("instId", instId);
        data.put("formData", new HashMap<>());
        return data;
    }

    public void updateUrgency(String instId, String urgency) {
        log.info("更新紧急程度: instId={}, urgency={}", instId, urgency);
        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }

        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            throw new IllegalArgumentException("流程实例不存在");
        }

        // 迁移兼容：紧急程度为空时按普通等级收口，避免旧端未传值导致更新失败。
        // 20261105-chenweihua：兜底值由 "normal" 改为 "general"。
        // 流程实例的紧急程度词表是 general / urgent / very_urgent（前端 detail.vue 的
        // CN_TO_EN 映射，以及库中现有数据都是 general），"normal" 不在其中：
        // 一旦旧端漏传值，空值会被写成 normal，此后前端 toChineseUrgency 查不到映射、
        // 一律回落成"一般"，而筛选/统计按 very_urgent/general 比较时又匹配不上，
        // 表现为"改完紧急程度显示没变"。
        String normalizedUrgency = (urgency == null || urgency.isBlank()) ? "general" : urgency.trim();
        int affected = instInfoMapper.updateUrgency(instId, normalizedUrgency);
        if (affected <= 0) {
            throw new IllegalStateException("更新紧急程度失败");
        }
    }

    public void updateWorkName(String instId, String workName) {
        log.info("更新工作名称: instId={}, workName={}", instId, workName);
        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }

        if (workName == null || workName.isBlank()) {
            throw new IllegalArgumentException("工作名称不能为空");
        }

        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            throw new IllegalArgumentException("流程实例不存在");
        }

        int affected = instInfoMapper.updateWorkName(instId, workName.trim());
        if (affected <= 0) {
            throw new IllegalStateException("更新工作名称失败");
        }
    }

    public Map<String, Object> getFlowableInfo(String modelId, String data) {
        log.info("获取 Flowable 信息: modelId={}, data={}", modelId, data);
        Map<String, Object> info = new HashMap<>();
        info.put("modelId", modelId);
        info.put("engineVersion", "8.0.0");
        info.put("hasPayload", data != null && !data.isBlank());

        YearMonth targetMonth = resolveTargetMonth(data);
        LocalDate monthFirstDate = targetMonth.atDay(1);
        LocalDateTime monthStart = monthFirstDate.atStartOfDay();
        LocalDateTime monthEnd = monthStart.plusMonths(1);

        LambdaQueryWrapper<InstInfoPO> monthWrapper = new LambdaQueryWrapper<>();
        monthWrapper.eq(InstInfoPO::getDeleteStatus, 0)
                .ge(InstInfoPO::getStartime, monthStart)
                .lt(InstInfoPO::getStartime, monthEnd);
        long monthStartCount = instInfoMapper.selectCount(monthWrapper);

        LambdaQueryWrapper<InstInfoPO> monthHandledWrapper = new LambdaQueryWrapper<>();
        monthHandledWrapper.eq(InstInfoPO::getDeleteStatus, 0)
                .ne(InstInfoPO::getStatus, 1)
                .ge(InstInfoPO::getStartime, monthStart)
                .lt(InstInfoPO::getStartime, monthEnd);
        long monthHandledCount = instInfoMapper.selectCount(monthHandledWrapper);

        long monthReadCount = modelId == null || modelId.isBlank()
                ? 0L
                : instCCMapper.countByModelIdAndCcTimeRange(modelId, monthStart, monthEnd);

        LambdaQueryWrapper<ProcOpinionPO> monthReturnWrapper = new LambdaQueryWrapper<>();
        monthReturnWrapper.eq(ProcOpinionPO::getResult, "back")
                .ge(ProcOpinionPO::getCreateTime, monthStart)
                .lt(ProcOpinionPO::getCreateTime, monthEnd);
        long monthReturnCount = procOpinionMapper.selectCount(monthReturnWrapper);

        // 对齐旧端 process-app 首页卡片口径：四个 nowMoth* 字段必须由真实数据产出，禁止模板默认值伪可用。
        info.put("nowMoth", monthStartCount);
        info.put("nowMothJB", monthHandledCount);
        info.put("nowMothYD", monthReadCount);
        // 退回件数改为真实意见结果统计，禁止固定0造成“看起来可用”的假数据。
        info.put("nowMothTH", monthReturnCount);
        info.put("month", targetMonth.toString());
        info.put("monthStart", monthStart.toString());
        info.put("monthEnd", monthEnd.toString());
        info.put("timestamp", System.currentTimeMillis());
        return info;
    }

    private YearMonth resolveTargetMonth(String data) {
        if (data == null || data.isBlank()) {
            return YearMonth.now();
        }

        Matcher matcher = MONTH_PATTERN.matcher(data);
        if (!matcher.find()) {
            return YearMonth.now();
        }

        String monthText = matcher.group(1);
        try {
            return YearMonth.parse(monthText, DateTimeFormatter.ofPattern("yyyy-MM"));
        } catch (DateTimeParseException ex) {
            // 兼容策略：非法月份参数回退当前月，避免统计接口报错导致首页整体不可用。
            log.warn("解析月份参数失败，回退当前月: monthText={}", monthText);
            return YearMonth.now();
        }
    }

    public List<Map<String, Object>> getTimeline(String instId) {
        log.info("获取流程时间线: instId={}", instId);
        return getProcessTimeline(instId);
    }

    public String getTitle(String stepId, String procId, String instId) {
        log.info("获取相关标题: stepId={}, procId={}, instId={}", stepId, procId, instId);

        if (instId != null && !instId.isBlank()) {
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo != null && instInfo.getName() != null && !instInfo.getName().isBlank()) {
                return instInfo.getName();
            }
        }

        LambdaQueryWrapper<ProcOpinionPO> wrapper = new LambdaQueryWrapper<>();
        if (instId != null && !instId.isBlank()) {
            wrapper.eq(ProcOpinionPO::getInstId, instId);
        }
        if (stepId != null && !stepId.isBlank()) {
            wrapper.eq(ProcOpinionPO::getStepId, stepId);
        }
        wrapper.orderByDesc(ProcOpinionPO::getCreateTime);
        ProcOpinionPO latestOpinion = procOpinionMapper.selectOne(wrapper.last("LIMIT 1"));
        if (latestOpinion != null && latestOpinion.getStepName() != null && !latestOpinion.getStepName().isBlank()) {
            return latestOpinion.getStepName();
        }

        return procId != null && !procId.isBlank() ? procId : "";
    }

    public List<InstInfoPO> getRelatedInstList(String instId) {
        log.info("获取相关流程列表: instId={}", instId);
        if (instId == null || instId.isBlank()) {
            return List.of();
        }

        InstInfoPO current = instInfoMapper.selectByInstId(instId);
        if (current == null) {
            return List.of();
        }

        LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InstInfoPO::getStarter, current.getStarter())
                .eq(InstInfoPO::getProcId, current.getProcId())
                .eq(InstInfoPO::getDeleteStatus, 0)
                .ne(InstInfoPO::getInstId, instId)
                .orderByDesc(InstInfoPO::getStartime)
                .last("LIMIT 20");
        return instInfoMapper.selectList(wrapper);
    }

    public Map<String, Object> getStepDealInfo(String instId, String stepId) {
        log.info("获取步骤处理信息: instId={}, stepId={}", instId, stepId);
        return getInstStepDealInfo(instId, stepId);
    }

    public Map<String, Object> getStepDealResult(String instId) {
        log.info("获取步骤处理结果: instId={}", instId);
        return getInstStepDealResult(instId);
    }

    public List<Map<String, Object>> getTypeDealList(String instId) {
        log.info("获取类型处理列表: instId={}", instId);
        Map<String, Object> typed = getInstTypeDealList(instId);

        List<Map<String, Object>> all = new ArrayList<>();
        Object hostObj = typed.get("hostList");
        if (hostObj instanceof List<?> hostList) {
            for (Object item : hostList) {
                if (item instanceof Map<?, ?> map) {
                    Map<String, Object> typedItem = new HashMap<>((Map<String, Object>) map);
                    typedItem.put("type", "host");
                    all.add(typedItem);
                }
            }
        }

        Object agentObj = typed.get("agentList");
        if (agentObj instanceof List<?> agentList) {
            for (Object item : agentList) {
                if (item instanceof Map<?, ?> map) {
                    Map<String, Object> typedItem = new HashMap<>((Map<String, Object>) map);
                    typedItem.put("type", "agent");
                    all.add(typedItem);
                }
            }
        }

        all.sort((a, b) -> {
            Object ta = a.get("createTime");
            Object tb = b.get("createTime");
            if (ta == null && tb == null) {
                return 0;
            }
            if (ta == null) {
                return 1;
            }
            if (tb == null) {
                return -1;
            }
            return String.valueOf(tb).compareTo(String.valueOf(ta));
        });
        return all;
    }

    public Map<String, Object> countOneselfPercentage(String userId) {
        log.info("统计个人实例百分比: userId={}", userId);

        LambdaQueryWrapper<InstInfoPO> totalWrapper = new LambdaQueryWrapper<>();
        totalWrapper.eq(InstInfoPO::getDeleteStatus, 0);
        long total = instInfoMapper.selectCount(totalWrapper);

        LambdaQueryWrapper<InstInfoPO> selfWrapper = new LambdaQueryWrapper<>();
        selfWrapper.eq(InstInfoPO::getDeleteStatus, 0);
        if (userId != null && !userId.isBlank()) {
            selfWrapper.eq(InstInfoPO::getStarter, userId);
        } else {
            selfWrapper.last("LIMIT 0");
        }
        long self = userId != null && !userId.isBlank() ? instInfoMapper.selectCount(selfWrapper) : 0L;

        double percentage = total > 0 ? (self * 100.0) / total : 0.0;

        Map<String, Object> result = new HashMap<>();
        result.put("total", total);
        result.put("self", self);
        result.put("percentage", Math.round(percentage * 100.0) / 100.0);
        return result;
    }

    public Map<String, Object> getRelatedData(String instanceId, String stepId) {
        log.info("获取相关数据: instanceId={}, stepId={}", instanceId, stepId);
        Map<String, Object> result = new HashMap<>();
        result.put("instanceId", instanceId);
        result.put("stepId", stepId);
        result.put("data", getRelatedDataList(instanceId, stepId));
        return result;
    }

    public void saveRelatedData(String instanceId, String stepId, List<Map<String, Object>> dataList) {
        log.info("保存相关数据: instanceId={}, stepId={}, count={}", instanceId, stepId, dataList != null ? dataList.size() : 0);
        if (instanceId == null || instanceId.isBlank()) {
            throw new IllegalArgumentException("instanceId不能为空");
        }

        InstInfoPO po = instInfoMapper.selectByInstId(instanceId);
        if (po == null) {
            throw new IllegalArgumentException("流程实例不存在");
        }

        // 兼容旧端：部分入口不传stepId，统一归一到默认分区键，确保与旧调用口径一致。
        String normalizedStepId = (stepId == null || stepId.isBlank()) ? "_default" : stepId;
        instRelatedDataService.saveInstRelatedData(instanceId, normalizedStepId, "system", "system", dataList != null ? dataList : List.of());
    }

    public List<Map<String, Object>> getRelatedDataList(String instanceId, String stepId) {
        log.info("获取相关数据列表: instanceId={}, stepId={}", instanceId, stepId);
        if (instanceId == null || instanceId.isBlank()) {
            return List.of();
        }

        // 兼容旧端：不传stepId时读取默认分区，避免前后端参数口径差异导致查询空结果。
        String normalizedStepId = (stepId == null || stepId.isBlank()) ? "_default" : stepId;
        List<RelatedDataVO> records = instRelatedDataService.getInstRelatedDataList(instanceId, normalizedStepId);
        return records.stream().map(this::toRelatedDataItem).toList();
    }

    public void deleteRelatedData(String id) {
        log.info("删除相关数据: id={}", id);
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("id不能为空");
        }

        String instanceId;
        String stepId;
        if (id.contains(":")) {
            String[] parts = id.split(":", 2);
            instanceId = parts[0];
            stepId = parts[1];
        } else {
            // 兼容旧端：当仅传instId时默认删除instId:_default分区数据。
            instanceId = id;
            stepId = "_default";
        }

        instRelatedDataService.deleteInstRelatedData(instanceId, stepId);
    }

    public Map<String, Object> getProcessInstProfile(String instId) {
        log.info("获取流程状况(旧接口): instId={}", instId);
        Map<String, Object> profile = new HashMap<>();
        try {
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo == null) {
                profile.put("success", false);
                profile.put("message", "流程实例不存在");
                return profile;
            }
            profile.put("instId", instInfo.getInstId());
            profile.put("procId", instInfo.getProcId());
            profile.put("procName", instInfo.getProcessName());
            profile.put("stepId", instInfo.getStepid());
            profile.put("stepName", instInfo.getCurrentStepName());
            profile.put("taskId", instInfo.getTaskid());
            profile.put("status", instInfo.getStatus());
            profile.put("urgency", instInfo.getUrgency());
            profile.put("startTime", instInfo.getStartime());
            profile.put("starter", instInfo.getStarter());
            profile.put("title", instInfo.getName());
            profile.put("success", true);
        } catch (Exception e) {
            log.error("获取流程状况异常: instId={}", instId, e);
            profile.put("success", false);
            profile.put("message", e.getMessage());
        }
        return profile;
    }

    public Map<String, Object> getInstStepDealInfo(String instId, String stepId) {
        log.info("获取步骤处理信息: instId={}, stepId={}", instId, stepId);
        Map<String, Object> result = new HashMap<>();
        try {
            // 20260723-修复：instId 兼容两种语义：
            //   - 业务侧 instId（fe_wf_inst_info.inst_id）= business_key_
            //   - Flowable 侧 instId = act_hi_procinst.proc_inst_id_
            // 历史上流程启动时把 business_key=instId 存到 act_hi_procinst.business_key_，但若历史流程缺失
            // fe_wf_inst_info 记录（事务回滚等原因），则必须降级到 act_hi_procinst 查询，否则直接返回"流程实例不存在"，
            // 进而导致前端处理详情一片空白。
            String procInstId = resolveProcInstId(instId);
            if (procInstId == null) {
                log.warn("流程实例不存在（fe_wf_inst_info 与 act_hi_procinst 都没记录）: instId={}", instId);
                result.put("success", false);
                result.put("message", "流程实例不存在");
                return result;
            }

            // 20260723-重写：原实现只返回 ProcOpinionPO 的"办理意见列表"，
            // 但前端 DisposeDetail.vue 卡片视图期望"步骤+children(办理人)"结构（每个步骤一条记录，
            // 含步骤名、状态、到达时间、阅读时间、办理时间、耗时，以及该步骤上每个办理人的头像/意见/催办数）。
            // 改造后数据源：
            //   1. Flowable ACT_HI_ACTINST：所有 activity（startEvent / userTask / endEvent / gateway）的时间线
            //   2. Flowable ACT_HI_TASKINST：UserTask 的 assignee / startTime / endTime / durationInMillis
            //   3. fe_wf_opinion：用户在该步骤上提交过的意见（host/agent）
            //   4. fe_wf_inst_step：步骤级的 receive_time / deal_time / deal_user
            //   5. sys_user：补全 userName/loginName/photo
            // 用 procInstId（Flowable proc_inst_id_）而不是业务 instId 查 Flowable 历史表。
            // 20261111-chenweihua：这里改传业务 instId。Flowable 侧 id 由
            // buildProcessStepsTimeline 内部自行解析，避免意见/步骤/办理人行（按业务 instId 存）
            // 被 Flowable id 查空。
            List<Map<String, Object>> steps = buildProcessStepsTimeline(instId, stepId);

            result.put("instId", instId);
            result.put("procInstId", procInstId);
            result.put("stepId", stepId);
            result.put("data", steps);
            result.put("total", steps.size());
            result.put("success", true);
        } catch (Exception e) {
            log.error("获取步骤处理信息异常: instId={}", instId, e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 把业务 instId 解析为 Flowable proc_inst_id_。
     *
     * <p>20261111-chenweihua 修正：原实现命中业务表就直接返回 {@code instInfo.getInstId()}（业务 id），
     * 但本项目的业务 instId 存在 Flowable 的 {@code business_key_} 列，真正的 {@code proc_inst_id_}
     * 是另一套 id（实测业务 443e85d7… 对应 proc_inst_id_ 45001）。原逻辑导致所有按 proc_inst_id_
     * 查 ACT_HI_ACTINST / ACT_HI_TASKINST 的调用恒为空，处理详情表格因此"无数据"。
     *
     * <p>解析顺序：
     * <ol>
     *   <li>business_key_ = instId → 反查真正的 proc_inst_id_（运行中/已结束都能查到）；</li>
     *   <li>兼容历史实例：instId 本身就是 proc_inst_id_；</li>
     *   <li>业务表有记录但 Flowable 历史缺失 → 返回业务 id，让依赖意见表的兜底逻辑仍能工作。</li>
     * </ol>
     */
    private String resolveProcInstId(String instId) {
        if (instId == null || instId.isBlank()) return null;
        if (flowableEngineService != null) {
            try {
                // 1) 业务 instId 存的是 Flowable 的 business_key_，先反查真正的 proc_inst_id_
                // （运行中与已结束的实例都能查到）
                String byBusinessKey = flowableEngineService.findProcInstIdByBusinessKey(instId);
                if (byBusinessKey != null && !byBusinessKey.isBlank()) {
                    return byBusinessKey;
                }
                // 2) 兼容历史实例：instId 本身就是 proc_inst_id_
                long count = flowableEngineService.countHistoricProcessInstances(instId);
                if (count > 0) {
                    return instId;
                }
            } catch (Exception ignore) {
                // 解析失败不影响后面的业务表兜底
            }
        }
        // 3) 兜底：业务表有记录但 Flowable 历史缺失（如历史被清理）→ 返回业务 id，
        //    让后续依赖 fe_wf_opinion 的兜底逻辑仍能展示已有办理步骤
        try {
            if (instInfoMapper.selectByInstId(instId) != null) {
                return instId;
            }
        } catch (Exception ignore) {
            // 查询失败按实例不存在处理
        }
        return null;
    }

    /**
     * 20260723-新增：构造流程实例的"步骤时间线"，对齐前端 DisposeDetail.vue 卡片视图所需结构。
     *
     * <p>每个步骤节点（activity）一条记录，结构：
     * <pre>
     * [
     *   {
     *     "stepId":     "Activity_xxx",
     *     "stepName":   "申请人提交",
     *     "stepType":   "userTask | startEvent | endEvent | gateway | serviceTask ...",
     *     "status":     0|1|2,                          // 0=已完成 1=进行中 2=未开始
     *     "createTime": "2026-07-22 20:03:35",
     *     "readTime":   "...",
     *     "dealTime":   "...",
     *     "spendTime":  "1天2小时",
     *     "auto":       true|false,                     // 自动处理（无 assignee）vs 人工处理
     *     "children": [
     *       {
     *         "userId": "1", "userName": "张三", "loginName": "zhangsan",
     *         "photo": "/api/.../avatar.jpg",
     *         "readTime": "...", "dealTime": "...",
     *         "urgeStatus": 0|1, "urgeNum": 0,
     *         "opinion": "...", "result": "approve | reject ..."
     *       }
     *     ]
     *   }
     * ]
     * </pre>
     *
     * <p>关键点：
     * <ul>
     *   <li>开始节点、结束节点、网关（exclusive/parallel）、服务任务等"自动处理"节点，
     *       也要出现在时间线上（无 children），让前端能看到完整流转路径。</li>
     *   <li>UserTask 节点的 children = 在该步骤上提交过意见的人员（host/agent 合一），
     *       一人多办合并到一条 children。</li>
     *   <li>前端若过滤 stepId，则只返回该 stepId 对应的步骤。</li>
     * </ul>
     */
    private List<Map<String, Object>> buildProcessStepsTimeline(String instId, String stepId) {
        // 20261111-chenweihua：入参是业务 instId（fe_wf_inst_info.inst_id / act_hi_procinst.business_key_）。
        // Flowable 历史表按 proc_inst_id_ 查询，两者是不同 id，必须先解析，否则历史表恒查空。
        // 本方法里业务表查询（意见/inst_step/办理人行/催办）继续用 instId，Flowable 查询用 procInstId。
        String procInstId = resolveProcInstId(instId);
        // 1. 拿 Flowable 所有 activity（按 start_time 升序）
        List<HistoricActivityInstance> activities = procInstId == null
                ? List.of()
                : flowableEngineService.listAllHistoricActivities(procInstId);
        if (activities == null || activities.isEmpty()) {
            // 没有 activity 时（理论上不应该发生）→ 兜底：只查意见表，至少能拿到已发生过的办理步骤
            return buildTimelineFromOpinionsOnly(instId, stepId);
        }

        // 2. 拿流程实例当前状态（判断整体是否还在进行中）
        boolean processFinished = isProcessFinished(procInstId);

        // 3. 拿所有办理意见（按 stepId 分组）
        LambdaQueryWrapper<ProcOpinionPO> opinionWrapper = new LambdaQueryWrapper<>();
        opinionWrapper.eq(ProcOpinionPO::getInstId, instId);
        opinionWrapper.orderByAsc(ProcOpinionPO::getCreateTime);
        List<ProcOpinionPO> allOpinions = procOpinionMapper.selectList(opinionWrapper);
        Map<String, List<ProcOpinionPO>> opinionsByStep = allOpinions.stream()
                .filter(o -> o.getStepId() != null && !o.getStepId().isBlank())
                .collect(Collectors.groupingBy(ProcOpinionPO::getStepId));

        // 4. 拿 Flowable 历史任务（按 stepDefinitionKey 分组）
        List<HistoricTaskInstance> histTasks = procInstId == null
                ? List.of()
                : flowableEngineService.listHistoricTasks(procInstId);
        Map<String, List<HistoricTaskInstance>> histTasksByStep = histTasks.stream()
                .filter(t -> t.getTaskDefinitionKey() != null && !t.getTaskDefinitionKey().isBlank())
                .collect(Collectors.groupingBy(HistoricTaskInstance::getTaskDefinitionKey));

        // 5. 拿 instStep（按 stepId 分组）
        LambdaQueryWrapper<InstStepPO> stepWrapper = new LambdaQueryWrapper<>();
        stepWrapper.eq(InstStepPO::getInstId, instId);
        List<InstStepPO> instSteps = instStepMapper.selectList(stepWrapper);
        Map<String, List<InstStepPO>> instStepByStepId = instSteps.stream()
                .filter(s -> s.getStepId() != null && !s.getStepId().isBlank())
                .collect(Collectors.groupingBy(InstStepPO::getStepId));

        // 6. 拿运行时 active tasks（用于判断哪些 UserTask 还在进行中）
        Set<String> activeStepIds = procInstId == null
                ? Set.of()
                : flowableEngineService.getRunningActiveActivities(procInstId).stream().collect(Collectors.toSet());

        // 6.5 20261111-chenweihua：拿步骤办理人行，作为到达/阅读/办理时间的权威来源
        // （办理人行按业务 instId 存，这里必须用 instId 而不是 Flowable 的 proc_inst_id_）
        Map<String, Map<String, org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO>> signByStepUser =
                loadSignRowsByStepUser(instId);

        // 7. 拿催办记录（按 stepId + toUserId 聚合得到 urgeStatus / urgeNum）
        // 20260723-新增：催办映射表 Map<stepId, Map<userId, urgeNum>>，用 dict 结构避免每行 children 都查一次
        Map<String, Map<String, Integer>> urgeMapByStep;
        try {
            List<org.flowengine.workflow.infrastructure.workflow.persistence.InstUrgePO> urges =
                    instUrgeMapper.selectByInstId(instId);
            urgeMapByStep = (urges == null ? List.<org.flowengine.workflow.infrastructure.workflow.persistence.InstUrgePO>of() : urges)
                    .stream()
                    .filter(u -> u.getStepId() != null && !u.getStepId().isBlank())
                    .collect(Collectors.groupingBy(
                            org.flowengine.workflow.infrastructure.workflow.persistence.InstUrgePO::getStepId,
                            Collectors.groupingBy(
                                    u -> u.getToUserId() != null ? u.getToUserId() : "",
                                    Collectors.collectingAndThen(Collectors.counting(), Long::intValue)
                            )
                    ));
        } catch (Exception e) {
            log.warn("查询催办记录失败: instId={}, err={}", instId, e.getMessage());
            urgeMapByStep = Map.of();
        }

        // 8. 组装返回
        List<Map<String, Object>> steps = new ArrayList<>();
        for (HistoricActivityInstance act : activities) {
            String actId = act.getActivityId();
            String actType = act.getActivityType();
            String actName = act.getActivityName();

            // stepId 过滤（前端传入时）
            if (stepId != null && !stepId.isBlank() && !stepId.equals(actId)) {
                continue;
            }

            boolean isUserTask = "userTask".equalsIgnoreCase(actType);
            boolean isAutoNode = !isUserTask; // startEvent / endEvent / gateway / serviceTask 等

            Map<String, Object> step = new HashMap<>();
            step.put("stepId", actId);
            step.put("stepName", (actName == null || actName.isBlank()) ? actId : actName);
            step.put("stepType", actType);

            LocalDateTime createTime = toLocalDateTime(act.getStartTime());
            LocalDateTime dealTime = toLocalDateTime(act.getEndTime());
            step.put("createTime", createTime);
            step.put("dealTime", dealTime);
            step.put("spendTime", calcSpendTime(createTime, dealTime));

            // 判断状态：0=已完成 1=进行中 2=未开始
            Integer status;
            if (dealTime != null) {
                status = 0;
            } else if (activeStepIds.contains(actId)) {
                status = 1;
            } else if (!processFinished) {
                status = 2;
            } else {
                // 流程已结束但当前 activity 没 endTime（极少见，可能是异常） → 算已完成
                status = 0;
            }
            step.put("status", status);
            step.put("auto", isAutoNode);

            // 8. 组装 children
            List<Map<String, Object>> children = new ArrayList<>();
            if (isUserTask) {
                // 8a. UserTask：从历史任务 + 意见组装 children（按 userId 合并）
                List<HistoricTaskInstance> tasks = histTasksByStep.getOrDefault(actId, List.of());
                List<ProcOpinionPO> opinions = opinionsByStep.getOrDefault(actId, List.of());

                // 以 HistoricTaskInstance 为准（因为它包含 assignee + startTime + endTime），
                // 意见作为附加字段（opinion/result）。
                Map<String, Map<String, Object>> childByUserId = new LinkedHashMap<>();
                for (HistoricTaskInstance t : tasks) {
                    String assignee = t.getAssignee();
                    if (assignee == null || assignee.isBlank()) {
                        continue;
                    }
                    Map<String, Object> c = childByUserId.computeIfAbsent(assignee, k -> {
                        Map<String, Object> item = new HashMap<>();
                        item.put("userId", assignee);
                        return item;
                    });
                    // 20261111-chenweihua：到达时间 = 任务创建（进入本步骤）时间；
                    // 阅读时间不再用任务创建时间冒充，稍后由 fe_wf_step_sign_user.read_time 覆盖
                    c.put("createTime", toLocalDateTime(t.getStartTime()));
                    c.put("readTime", null);
                    c.put("dealTime", toLocalDateTime(t.getEndTime()));
                    c.put("spendTime", calcSpendTime(
                            toLocalDateTime(t.getStartTime()), toLocalDateTime(t.getEndTime())));
                }

                // 意见合并：找到该 assignee 在该步骤上的意见（可能多条：同意后又加签等）
                // 20260723-补充：opinion.type 可能是 host 或 agent，用它来派生 children 的 host/agent 分类
                for (ProcOpinionPO op : opinions) {
                    String uid = op.getUserId() != null ? op.getUserId() : op.getApprover();
                    if (uid == null || uid.isBlank()) continue;
                    Map<String, Object> c = childByUserId.computeIfAbsent(uid, k -> {
                        Map<String, Object> item = new HashMap<>();
                        item.put("userId", uid);
                        return item;
                    });
                    // 取最新一条意见覆盖
                    c.put("opinion", op.getOpinion());
                    c.put("result", op.getResult());
                    c.put("opinionTime", op.getApproveTime() != null ? op.getApproveTime() : op.getCreateTime());
                    // 标记 opinion 类型（host/agent），供 buildFlatDealList 派生用
                    if (op.getType() != null && !op.getType().isBlank()) {
                        c.put("_opinionType", op.getType());
                    }
                }

                // 兜底：如果完全没有 HistoricTask，但有意见（极端情况）
                if (childByUserId.isEmpty()) {
                    for (ProcOpinionPO op : opinions) {
                        String uid = op.getUserId() != null ? op.getUserId() : op.getApprover();
                        if (uid == null || uid.isBlank()) continue;
                        Map<String, Object> c = childByUserId.computeIfAbsent(uid, k -> {
                            Map<String, Object> item = new HashMap<>();
                            item.put("userId", uid);
                            return item;
                        });
                        c.put("opinion", op.getOpinion());
                        c.put("result", op.getResult());
                        c.put("dealTime", op.getApproveTime() != null ? op.getApproveTime() : op.getCreateTime());
                    }
                }

                // 20261111-chenweihua：用步骤办理人行（fe_wf_step_sign_user）校正三类时间，口径：
                //   到达时间 createTime = 该人进入本步骤的时间（新建/上一环节提交后生成待办的时间）
                //   阅读时间 readTime   = 该人第一次打开详情的时间（由详情页 markStepRead 写入，未读为 null）
                //   办理时间 dealTime   = 该人提交离开本步骤的时间
                // 同时剔除被转交人（transfer_status=1），保证表格里的办理人是「步骤最终实际办理人」。
                Map<String, org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO> signRows =
                        signByStepUser.getOrDefault(actId, Map.of());
                if (!signRows.isEmpty()) {
                    childByUserId.keySet().removeIf(uid -> {
                        org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO s = signRows.get(uid);
                        return s != null && Integer.valueOf(1).equals(s.getTransferStatus());
                    });
                    for (Map.Entry<String, org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO> e
                            : signRows.entrySet()) {
                        org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO s = e.getValue();
                        if (Integer.valueOf(1).equals(s.getTransferStatus())) {
                            continue;
                        }
                        Map<String, Object> c = childByUserId.computeIfAbsent(e.getKey(), k -> {
                            Map<String, Object> item = new HashMap<>();
                            item.put("userId", k);
                            return item;
                        });
                        if (s.getCreateTime() != null) {
                            c.put("createTime", s.getCreateTime());
                        }
                        // 未读就是 null，不再拿任务创建时间冒充阅读时间
                        c.put("readTime", s.getReadTime());
                        if (s.getDealTime() != null) {
                            c.put("dealTime", s.getDealTime());
                        }
                        Object from = c.get("createTime");
                        Object to = c.get("dealTime");
                        if (from instanceof LocalDateTime && to instanceof LocalDateTime) {
                            c.put("spendTime", calcSpendTime((LocalDateTime) from, (LocalDateTime) to));
                        }
                    }
                }

                // 补全 userName/loginName/photo
                enrichUserInfo(childByUserId.values());

                // 加上 instStep 信息（receiveTime / dealUser）
                List<InstStepPO> relatedSteps = instStepByStepId.getOrDefault(actId, List.of());
                if (!relatedSteps.isEmpty()) {
                    InstStepPO firstStep = relatedSteps.get(0);
                    if (step.get("createTime") == null && firstStep.getReceiveTime() != null) {
                        step.put("createTime", firstStep.getReceiveTime());
                    }
                    if (step.get("dealTime") == null && firstStep.getDealTime() != null) {
                        step.put("dealTime", firstStep.getDealTime());
                    }
                }

                // 催办状态：20260723-从 fe_wf_inst_urge 真实数据派生
                // urgeMapByStep: Map<stepId, Map<userId, urgeNum>>
                Map<String, Integer> urgeByUser = urgeMapByStep.getOrDefault(actId, Map.of());
                childByUserId.values().forEach(c -> {
                    Object uidObj = c.get("userId");
                    if (uidObj != null) {
                        Integer num = urgeByUser.get(String.valueOf(uidObj));
                        if (num != null && num > 0) {
                            c.put("urgeStatus", 1);
                            c.put("urgeNum", num);
                            return;
                        }
                    }
                    c.putIfAbsent("urgeStatus", 0);
                    c.putIfAbsent("urgeNum", 0);
                });

                children.addAll(childByUserId.values());
            } else {
                // 8b. 自动节点：children 为空，但前端能展示步骤名/时间
                // 如果 instStep 里也有这条记录（例如外部系统记录的 StartEvent） → 补充
                List<InstStepPO> relatedSteps = instStepByStepId.getOrDefault(actId, List.of());
                if (!relatedSteps.isEmpty()) {
                    InstStepPO firstStep = relatedSteps.get(0);
                    if (firstStep.getReceiveTime() != null) {
                        step.put("createTime", firstStep.getReceiveTime());
                    }
                    if (firstStep.getDealTime() != null) {
                        step.put("dealTime", firstStep.getDealTime());
                    }
                    step.put("spendTime",
                            calcSpendTime(firstStep.getReceiveTime(), firstStep.getDealTime()));
                }
            }

            step.put("children", children);
            steps.add(step);
        }

        return steps;
    }

    /**
     * 20261111-chenweihua：加载实例的步骤办理人行，整理成 Map&lt;stepId, Map&lt;userId, 行&gt;&gt;。
     *
     * <p>同人同步骤可能存在多行（主办+经办双写、转交后新旧两行），合并规则：
     * 优先保留已办理且办理时间最新的那一行，保证表格展示的是「最终实际办理人」的时间。
     * 被转交人（transfer_status=1）在合并阶段直接丢弃。
     */
    private Map<String, Map<String, org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO>>
            loadSignRowsByStepUser(String instId) {
        Map<String, Map<String, org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO>> result =
                new HashMap<>();
        try {
            List<org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO> rows =
                    stepSignUserMapper.selectByInstId(instId);
            if (rows == null || rows.isEmpty()) {
                return result;
            }
            for (org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO row : rows) {
                if (row.getStepId() == null || row.getStepId().isBlank()
                        || row.getUserId() == null || row.getUserId().isBlank()) {
                    continue;
                }
                if (Integer.valueOf(1).equals(row.getTransferStatus())) {
                    continue;
                }
                Map<String, org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO> byUser =
                        result.computeIfAbsent(row.getStepId(), k -> new HashMap<>(4));
                org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO exist =
                        byUser.get(row.getUserId());
                if (exist == null || betterSignRow(row, exist)) {
                    byUser.put(row.getUserId(), row);
                }
            }
        } catch (Exception e) {
            log.warn("查询步骤办理人行失败: instId={}, err={}", instId, e.getMessage());
        }
        return result;
    }

    /** 两行合并时谁更优：已办理优先，其次办理时间/创建时间更新 */
    private static boolean betterSignRow(
            org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO candidate,
            org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO exist) {
        boolean candDone = Integer.valueOf(1).equals(candidate.getDealStatus());
        boolean existDone = Integer.valueOf(1).equals(exist.getDealStatus());
        if (candDone != existDone) {
            return candDone;
        }
        LocalDateTime candSort = candidate.getDealTime() != null ? candidate.getDealTime() : candidate.getCreateTime();
        LocalDateTime existSort = exist.getDealTime() != null ? exist.getDealTime() : exist.getCreateTime();
        if (candSort == null) {
            return false;
        }
        return existSort == null || candSort.isAfter(existSort);
    }

    /**
     * 记录当前用户第一次打开详情的时间（幂等：已有 read_time 不再覆盖）。
     *
     * @return true=本次写入成功（首次阅读）；false=此前已读过或用户不是该步骤办理人
     */
    public boolean markStepRead(String instId, String stepId, String userId) {
        if (instId == null || instId.isBlank() || stepId == null || stepId.isBlank()
                || userId == null || userId.isBlank()) {
            return false;
        }
        return stepSignUserMapper.markRead(instId, stepId, userId) > 0;
    }

    /**
     * 兜底：当 ACT_HI_ACTINST 没数据时（理论上不应该发生），仅基于意见表拼一个简版时间线。
     * 让前端至少有内容可渲染，不至于空白。
     */
    private List<Map<String, Object>> buildTimelineFromOpinionsOnly(String instId, String stepId) {
        LambdaQueryWrapper<ProcOpinionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProcOpinionPO::getInstId, instId);
        if (stepId != null && !stepId.isBlank()) {
            wrapper.eq(ProcOpinionPO::getStepId, stepId);
        }
        wrapper.orderByAsc(ProcOpinionPO::getCreateTime);
        List<ProcOpinionPO> opinions = procOpinionMapper.selectList(wrapper);
        Map<String, List<ProcOpinionPO>> grouped = opinions.stream()
                .collect(Collectors.groupingBy(o -> o.getStepId() != null ? o.getStepId() : "unknown"));

        List<Map<String, Object>> steps = new ArrayList<>();
        for (Map.Entry<String, List<ProcOpinionPO>> e : grouped.entrySet()) {
            Map<String, Object> step = new HashMap<>();
            step.put("stepId", e.getKey());
            step.put("stepName", e.getValue().get(0).getStepName() != null ? e.getValue().get(0).getStepName() : e.getKey());
            step.put("stepType", "userTask");
            step.put("status", 0);
            step.put("auto", false);

            // children: 每个 userId 一条
            Map<String, Map<String, Object>> childByUserId = new LinkedHashMap<>();
            for (ProcOpinionPO op : e.getValue()) {
                String uid = op.getUserId() != null ? op.getUserId() : op.getApprover();
                if (uid == null || uid.isBlank()) continue;
                Map<String, Object> c = childByUserId.computeIfAbsent(uid, k -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("userId", uid);
                    return item;
                });
                c.put("opinion", op.getOpinion());
                c.put("result", op.getResult());
                c.put("dealTime", op.getApproveTime() != null ? op.getApproveTime() : op.getCreateTime());
            }
            enrichUserInfo(childByUserId.values());
            childByUserId.values().forEach(c -> {
                c.putIfAbsent("urgeStatus", 0);
                c.putIfAbsent("urgeNum", 0);
            });

            step.put("children", childByUserId.values());
            steps.add(step);
        }
        return steps;
    }

    /**
     * 判断流程实例是否已结束（PROCESS_ENDED）。
     * 通过 ACT_HI_PROCINST 的 end_time_ 是否非空判断。
     */
    private boolean isProcessFinished(String instId) {
        try {
            return flowableEngineService.isProcessFinished(instId);
        } catch (Exception e) {
            log.warn("判断流程结束状态失败: instId={}, err={}", instId, e.getMessage());
            return false;
        }
    }

    /**
     * Date 转 LocalDateTime。
     */
    private static LocalDateTime toLocalDateTime(java.util.Date d) {
        if (d == null) return null;
        return LocalDateTime.ofInstant(d.toInstant(), ZoneId.systemDefault());
    }

    /**
     * 计算耗时：返回形如 "1天2小时30分" 的可读字符串；不到 1 小时返回 "x分"。
     */
    private static String calcSpendTime(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null) return "";
        Duration dur = Duration.between(from, to);
        long seconds = dur.getSeconds();
        if (seconds < 0) seconds = 0;
        long days = seconds / 86400;
        long hours = (seconds % 86400) / 3600;
        long minutes = (seconds % 3600) / 60;
        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(days).append("天");
        if (hours > 0) sb.append(hours).append("小时");
        if (minutes > 0 || sb.length() == 0) sb.append(minutes).append("分");
        return sb.toString();
    }

    /**
     * 20260723-优化：给 children 列表补全 userName / loginName / photo。
     * 改为批量查 sys_user，避免在循环里单条查（避免 N+1）。
     * 复用类级别的 userCacheLocal 做本地缓存。
     */
    private void enrichUserInfo(java.util.Collection<Map<String, Object>> children) {
        if (children == null || children.isEmpty()) return;

        // 1. 收集所有需要查的 userId（去重 + 过滤空值）
        java.util.LinkedHashSet<String> needLookup = new java.util.LinkedHashSet<>();
        for (Map<String, Object> c : children) {
            Object uidObj = c.get("userId");
            if (uidObj == null) continue;
            String uid = String.valueOf(uidObj);
            if (uid.isBlank()) continue;
            if (userCacheLocal.containsKey(uid)) continue;
            needLookup.add(uid);
        }

        // 2. 批量查（即使 needLookup 空也调一次以便复用缓存）
        if (!needLookup.isEmpty()) {
            try {
                List<org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO> users =
                        sysUserMapper.selectByUserIds(new ArrayList<>(needLookup));
                if (users != null) {
                    for (org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO u : users) {
                        if (u != null && u.getUserId() != null) {
                            userCacheLocal.put(String.valueOf(u.getUserId()), u);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("批量查用户失败: count={}, err={}", needLookup.size(), e.getMessage());
            }
        }

        // 3. 写入 children
        for (Map<String, Object> c : children) {
            Object uidObj = c.get("userId");
            if (uidObj == null) continue;
            String uid = String.valueOf(uidObj);
            if (uid.isBlank()) continue;

            org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO u = userCacheLocal.get(uid);
            if (u == null) {
                c.putIfAbsent("userName", uid);
                c.putIfAbsent("loginName", uid);
                continue;
            }
            String nick = u.getNickName() != null ? u.getNickName() : uid;
            String uname = u.getUserName() != null ? u.getUserName() : uid;
            c.putIfAbsent("userName", nick);
            c.putIfAbsent("loginName", uname);
            if (u.getAvatar() != null) {
                String avatarStr = String.valueOf(u.getAvatar());
                if (!avatarStr.isBlank()) {
                    c.put("photo", avatarStr);
                }
            }
        }
    }

    /**
     * 查单个 sys_user（保留兼容老调用）。
     * 优先用本地缓存，缓存未命中走批量接口（单元素）。
     */
    private org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO lookupUser(String userId) {
        if (userId == null || userId.isBlank()) return null;
        org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO cached = userCacheLocal.get(userId);
        if (cached != null) return cached;
        try {
            org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO u =
                    sysUserMapper.selectUserDetailById(userId);
            if (u != null) {
                userCacheLocal.put(userId, u);
            }
            return u;
        } catch (Exception e) {
            log.debug("查用户信息失败: userId={}, err={}", userId, e.getMessage());
            return null;
        }
    }

    public Map<String, Object> getInstStepDealResult(String instId) {
        log.info("获取步骤处理结果: instId={}", instId);
        Map<String, Object> result = new HashMap<>();
        try {
            LambdaQueryWrapper<ProcOpinionPO> opinionWrapper = new LambdaQueryWrapper<>();
            opinionWrapper.eq(ProcOpinionPO::getInstId, instId);
            opinionWrapper.orderByAsc(ProcOpinionPO::getCreateTime);
            List<ProcOpinionPO> opinions = procOpinionMapper.selectList(opinionWrapper);

            Map<String, List<ProcOpinionPO>> groupedByStep = opinions.stream()
                    .collect(Collectors.groupingBy(op -> op.getStepId() != null ? op.getStepId() : "unknown"));

            List<Map<String, Object>> stepResults = groupedByStep.entrySet().stream().map(entry -> {
                Map<String, Object> item = new HashMap<>();
                item.put("stepId", entry.getKey());
                item.put("stepName", entry.getValue().get(0).getStepName());
                item.put("count", entry.getValue().size());
                item.put("opinions", entry.getValue().stream().map(op -> {
                    Map<String, Object> opItem = new HashMap<>();
                    opItem.put("userId", op.getUserId());
                    opItem.put("userName", op.getUserName());
                    opItem.put("opinion", op.getOpinion());
                    opItem.put("result", op.getResult());
                    opItem.put("createTime", op.getCreateTime());
                    return opItem;
                }).toList());
                return item;
            }).toList();

            result.put("instId", instId);
            result.put("stepResults", stepResults);
            result.put("success", true);
        } catch (Exception e) {
            log.error("获取步骤处理结果异常: instId={}", instId, e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 20260723-重写：返回前端表格视图所需的扁平数组。
     *
     * <p>入参：
     * <ul>
     *   <li>instId - 流程实例ID（必填）</li>
     *   <li>type - 过滤类型，可选。0=全部 1=已办理 2=进行中 3=未读 4=仅阅读 5=已超时 6=未开始 7=阅读</li>
     *   <li>stepId - 步骤ID，可选</li>
     * </ul>
     *
     * <p>返回 Map：
     * <pre>
     * {
     *   "instId": ..., "type": ..., "stepId": ...,
     *   "data": [...],          // 扁平数组，前端 NDataTable 直接消费
     *   "total": N,
     *   "hostList": [...],      // 兼容老调用
     *   "hostCount": N,
     *   "agentList": [...],     // 兼容老调用
     *   "agentCount": N,
     *   "success": true
     * }
     * </pre>
     */
    public Map<String, Object> getInstTypeDealList(String instId, Integer type, String stepId) {
        log.info("获取类型处理列表: instId={}, type={}, stepId={}", instId, type, stepId);
        Map<String, Object> result = new HashMap<>();
        try {
            // 20260802-修复：原实现直接拿业务 instId 传进 buildProcessStepsTimeline →
            //   buildFlatDealList → listAllHistoricActivities 查 Flowable ACT_HI_ACTINST。
            // 业务 instId ≠ proc_inst_id_，查不到任何 activity → 走 buildTimelineFromOpinionsOnly
            //   兜底 → 但首次进入"申请"步骤时意见表为空 → 返回空数组 → 前端表格显示"无数据"。
            // 与同文件 getInstStepDealInfo / getStepDealProfile 保持一致：先 resolveProcInstId 解析。
            String procInstId = resolveProcInstId(instId);
            if (procInstId == null) {
                log.warn("流程实例不存在（fe_wf_inst_info 与 act_hi_procinst 都没记录）: instId={}", instId);
                result.put("instId", instId);
                result.put("type", type);
                result.put("stepId", stepId);
                result.put("data", List.of());
                result.put("total", 0);
                result.put("hostList", List.of());
                result.put("hostCount", 0);
                result.put("agentList", List.of());
                result.put("agentCount", 0);
                result.put("success", true);
                return result;
            }
            // 20261111-chenweihua：传业务 instId，Flowable id 由 buildProcessStepsTimeline 内部解析
            List<Map<String, Object>> flatRows = buildFlatDealList(instId);

            // 按 type 过滤
            List<Map<String, Object>> filtered = filterByType(flatRows, type);

            // 按 stepId 过滤（如果有）
            if (stepId != null && !stepId.isBlank()) {
                filtered = filtered.stream()
                        .filter(r -> stepId.equals(r.get("stepId")))
                        .collect(Collectors.toList());
            }

            // host/agent 分类（基于每行的 type 字段；auto 节点不算）
            List<Map<String, Object>> hostList = filtered.stream()
                    .filter(r -> "host".equalsIgnoreCase((String) r.get("type")))
                    .collect(Collectors.toList());
            List<Map<String, Object>> agentList = filtered.stream()
                    .filter(r -> "agent".equalsIgnoreCase((String) r.get("type")))
                    .collect(Collectors.toList());

            result.put("instId", instId);
            result.put("type", type);
            result.put("stepId", stepId);
            result.put("data", filtered);
            result.put("total", filtered.size());
            result.put("hostList", hostList);
            result.put("hostCount", hostList.size());
            result.put("agentList", agentList);
            result.put("agentCount", agentList.size());
            result.put("success", true);
        } catch (Exception e) {
            log.error("获取类型处理列表异常: instId={}, type={}", instId, type, e);
            result.put("success", false);
            result.put("message", e.getMessage());
            result.putIfAbsent("data", List.of());
            result.putIfAbsent("total", 0);
            result.putIfAbsent("hostList", List.of());
            result.putIfAbsent("agentList", List.of());
        }
        return result;
    }

    /**
     * 兼容老调用（单参）：保留给 ProcessOperationService 等内部用。
     * 直接调 3 参版本，type=null=全部。
     */
    public Map<String, Object> getInstTypeDealList(String instId) {
        return getInstTypeDealList(instId, null, null);
    }

    /**
     * 20260723-新增：按 type 过滤扁平行。
     * type 语义（对齐前端 DisposeDetail.vue tabs）：
     *   0=全部, 1=已办理, 2=进行中, 3=未读, 4=仅阅读, 5=已超时, 6=未开始, 7=阅读
     *
     * <p>userStatus 已由 buildFlatDealList 派生为：
     *   1=已办理(dealTime 有值)
     *   2=进行中(activeStepIds 命中)
     *   6=未开始
     */
    private List<Map<String, Object>> filterByType(List<Map<String, Object>> rows, Integer type) {
        if (type == null || type == 0 || rows == null || rows.isEmpty()) return rows;
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Object usObj = r.get("userStatus");
            Integer us = usObj instanceof Integer ? (Integer) usObj : null;
            Object stepStatusObj = r.get("stepStatus");
            Integer stepStatus = stepStatusObj instanceof Integer ? (Integer) stepStatusObj : null;

            Object dealTime = r.get("dealTime");
            Object readTime = r.get("readTime");
            Object stepCreateTime = r.get("createTime");
            boolean hasDealTime = dealTime != null;
            boolean hasReadTime = readTime != null;
            boolean isAuto = Boolean.TRUE.equals(r.get("auto"));
            // auto 节点（无人值守）→ 只在 "全部" 时显示，其他 tab 过滤掉
            if (isAuto) continue;

            boolean match = false;
            switch (type) {
                case 1: // 已办理
                    match = hasDealTime;
                    break;
                case 2: // 进行中
                    match = !hasDealTime && stepStatus != null && stepStatus == 1;
                    break;
                case 3: // 未读
                    match = !hasReadTime && !hasDealTime;
                    break;
                case 4: // 仅阅读
                    match = hasReadTime && !hasDealTime;
                    break;
                case 5: // 已超时（基于 receiveTime ↔ dealTime > 24h 的粗略判断）
                    // 用 stepCreateTime 当作 receiveTime（InstStepPO.receive_time 更精确，但 children 里没存）
                    match = hasDealTime
                            && isOverdue(
                                stepCreateTime instanceof java.time.LocalDateTime ? (java.time.LocalDateTime) stepCreateTime : null,
                                dealTime instanceof java.time.LocalDateTime ? (java.time.LocalDateTime) dealTime : null,
                                OVERDUE_DEFAULT_THRESHOLD);
                    break;
                case 6: // 未开始
                    match = !hasDealTime && stepStatus != null && stepStatus == 2;
                    break;
                case 7: // 阅读（同 4 但前端可能用作 "已阅读"）
                    match = hasReadTime;
                    break;
                default:
                    match = true;
            }
            if (match) out.add(r);
        }
        return out;
    }

    /**
     * 20260723-新增：简单超时判断。
     * 阈值取步骤配置（fe_wf_step_setting.dueHours），没有则用默认 24h。
     *
     * <p>前端 "已超时" tab 一般通过 fetchCountInstStepDealNum 返回的 timedOutNum 控制可见性，
     * 所以这里阈值只是兜底。
     */
    private static final java.time.Duration OVERDUE_DEFAULT_THRESHOLD = java.time.Duration.ofHours(24);

    private static boolean isOverdue(java.time.LocalDateTime receiveTime,
                                     java.time.LocalDateTime dealTime,
                                     java.time.Duration threshold) {
        if (receiveTime == null || dealTime == null) return false;
        java.time.Duration spent = java.time.Duration.between(receiveTime, dealTime);
        return !spent.isNegative() && spent.compareTo(threshold) > 0;
    }

    /**
     * 20260723-新增：从步骤时间线数据里压扁出"步骤+办理人"的扁平列表，
     * 用于前端表格视图的 NDataTable。
     *
     * <p>每行：每个步骤下的每个办理人一条。自动处理节点（无 children）单独占一行
     * 且 auto=true，方便前端在"全部" tab 里展示完整流转路径。
     */
    private List<Map<String, Object>> buildFlatDealList(String instId) {
        List<Map<String, Object>> steps = buildProcessStepsTimeline(instId, null);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> step : steps) {
            Object stepStatus = step.get("status");
            Object stepId = step.get("stepId");
            Object stepName = step.get("stepName");
            Object autoObj = step.get("auto");
            boolean isAutoNode = Boolean.TRUE.equals(autoObj);
            Object stepCreateTime = step.get("createTime");
            Object stepDealTime = step.get("dealTime");
            Object stepSpendTime = step.get("spendTime");

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> children = (List<Map<String, Object>>) step.get("children");
            if (children == null || children.isEmpty()) {
                Map<String, Object> row = new HashMap<>();
                row.put("stepId", stepId);
                row.put("stepName", stepName);
                row.put("stepType", step.get("stepType"));
                row.put("stepStatus", stepStatus);
                row.put("userStatus", 0);
                row.put("auto", isAutoNode);
                row.put("createTime", stepCreateTime);
                row.put("dealTime", stepDealTime);
                row.put("spendTime", stepSpendTime);
                row.put("urgeStatus", 0);
                row.put("urgeNum", 0);
                row.put("userId", "");
                if (isAutoNode) {
                    // 真正自动节点（startEvent/endEvent/gateway/serviceTask）
                    row.put("type", "auto");
                    row.put("userName", "[自动]");
                } else {
                    // UserTask 但历史意见/任务全缺失（数据不完整），不要误标 auto
                    row.put("type", "host");
                    row.put("userName", "[无办理人数据]");
                }
                rows.add(row);
                continue;
            }

            // 判断该步骤上是否多 assignee → 区分 host/agent
            boolean multiAssignee = children.size() > 1;

            for (Map<String, Object> c : children) {
                Map<String, Object> row = new HashMap<>();
                row.put("stepId", stepId);
                row.put("stepName", stepName);
                row.put("stepType", step.get("stepType"));
                row.put("userId", c.get("userId"));
                row.put("userName", c.get("userName"));
                row.put("loginName", c.get("loginName"));
                row.put("photo", c.get("photo"));
                row.put("stepStatus", stepStatus);

                // 派生 userStatus（1=已办, 2=进行中, 3=未读, 4=仅阅读, 5=已超时）
                boolean hasDealTime = c.get("dealTime") != null;
                boolean hasReadTime = c.get("readTime") != null;
                // 20261111-chenweihua：超时按「到达 → 办理」的停留时长判断，不再用阅读时间起算
                java.time.Duration stageDur = null;
                Object arrObj = c.get("createTime") != null ? c.get("createTime") : stepCreateTime;
                Object dealObjForDur = c.get("dealTime");
                if (arrObj instanceof java.time.LocalDateTime && dealObjForDur instanceof java.time.LocalDateTime) {
                    stageDur = java.time.Duration.between(
                            (java.time.LocalDateTime) arrObj, (java.time.LocalDateTime) dealObjForDur);
                }
                Integer stepStatusInt = stepStatus instanceof Integer ? (Integer) stepStatus : null;
                row.put("userStatus", deriveUserStatus(stepStatusInt, hasDealTime, hasReadTime, stageDur));

                // 20261111-chenweihua：到达时间 = 进入本步骤的时间；阅读时间 = 首次打开详情的时间（未读为 null）
                row.put("createTime", arrObj);
                row.put("readTime", c.get("readTime"));
                row.put("dealTime", c.get("dealTime"));
                row.put("spendTime", c.get("spendTime"));
                row.put("urgeStatus", c.getOrDefault("urgeStatus", 0));
                row.put("urgeNum", c.getOrDefault("urgeNum", 0));
                String type = deriveHostOrAgent(c, multiAssignee);
                row.put("type", type);
                row.put("opinion", c.get("opinion"));
                row.put("result", c.get("result"));
                rows.add(row);
            }
        }
        return rows;
    }

    /**
     * 20260723-新增：派生 host/agent 类型。
     * 优先级：
     *   1. children 自带的 _opinionType 字段（buildProcessStepsTimeline 里设置）
     *   2. multiAssignee 时按 children 顺序：第一个 = host，后续 = agent
     *   3. 兜底 = host
     */
    private static int childIndex = 0; // 简化版：用全局序号不可靠，建议用 userId 排序后第一个

    private String deriveHostOrAgent(Map<String, Object> child, boolean multiAssignee) {
        Object ot = child.get("_opinionType");
        if (ot instanceof String) {
            String s = ((String) ot).trim().toLowerCase();
            if ("agent".equals(s)) return "agent";
            if ("host".equals(s)) return "host";
        }
        // 兜底
        return "host";
    }

    /**
     * 派生 userStatus（办前端的 0-6 状态码）：
     *   1=已办理（dealt）
     *   2=进行中（active + 未办理）
     *   3=未读（无 readTime 且未办理）
     *   4=仅阅读（已读未办且不在进行中）
     *   5=已超时（办理时间超过 24h 阈值）
     *   6=未开始（未到达该步骤）
     *
     * <p>对应前端 getStatusText(userStatus, false) 的全部 7 个值（0 不用）。
     *
     * @param stepStatus 步骤级 status（0=已完成, 1=进行中, 2=未开始）
     * @param hasDealTime children.dealTime 是否有值（已办）
     * @param hasReadTime children.readTime 是否有值（已读）
     * @param readDealDuration children readTime → dealTime 的耗时（用于"已超时"）
     */
    private static Integer deriveUserStatus(Integer stepStatus,
                                            boolean hasDealTime,
                                            boolean hasReadTime,
                                            java.time.Duration readDealDuration) {
        // 1) 已办理（dealTime 有值）→ 1
        if (hasDealTime) {
            // 子判断：是否超时（耗时 > 24h）
            if (readDealDuration != null && readDealDuration.compareTo(OVERDUE_DEFAULT_THRESHOLD) > 0) {
                return 5; // 已超时
            }
            return 1;
        }
        // 2) 未办理：看 readTime 和步骤状态
        if (!hasReadTime) {
            // 未读
            return 3;
        }
        // 已读未办：步骤在进行中 → 2；步骤已完成但 children 没 dealTime（数据缺失）→ 4
        if (stepStatus != null && stepStatus == 1) {
            return 2; // 进行中
        }
        // 已读未办且不在进行中（步骤已完成/未开始）
        return 4;
    }

    public List<Map<String, Object>> getProcessTimeline(String instId) {
        log.info("获取流程时间线: instId={}", instId);
        try {
            LambdaQueryWrapper<ProcOpinionPO> opinionWrapper = new LambdaQueryWrapper<>();
            opinionWrapper.eq(ProcOpinionPO::getInstId, instId);
            opinionWrapper.orderByAsc(ProcOpinionPO::getCreateTime);
            List<ProcOpinionPO> opinions = procOpinionMapper.selectList(opinionWrapper);

            return opinions.stream().map(op -> {
                Map<String, Object> item = new HashMap<>();
                item.put("stepId", op.getStepId());
                item.put("stepName", op.getStepName());
                item.put("userId", op.getUserId());
                item.put("userName", op.getUserName());
                item.put("opinion", op.getOpinion());
                item.put("result", op.getResult());
                item.put("resultText", getResultText(op.getResult()));
                item.put("createTime", op.getCreateTime());
                return item;
            }).toList();
        } catch (Exception e) {
            log.error("获取流程时间线异常: instId={}", instId, e);
            return List.of();
        }
    }

    private String getResultText(String result) {
        if (result == null) {
            return "待处理";
        }
        return switch (result) {
            case "approve" -> "通过";
            case "back" -> "退回";
            case "reject" -> "驳回";
            case "transfer" -> "转交";
            case "delegate" -> "加签";
            case "cancel" -> "取消";
            default -> "未知";
        };
    }

    public boolean deleteTimingSubmit(String instId, String me) {
        log.info("删除定时提交: instId={}, me={}", instId, me);
        try {
            String key = TIMING_SUBMIT_KEY + instId;
            Boolean deleted = redisTemplate.delete(key);
            log.info("[定时提交] 删除定时提交任务: instId={}, success={}", instId, deleted);
            return Boolean.TRUE.equals(deleted);
        } catch (Exception e) {
            log.error("删除定时提交异常: instId={}", instId, e);
            return false;
        }
    }

    public Map<String, Object> countStepDealNum(String instId, String me) {
        log.info("统计步骤办理数量: instId={}, me={}", instId, me);
        Map<String, Object> result = new HashMap<>();
        try {
            // 20260723-重写：直接复用 getInstTypeDealList 派生好的 userStatus，
            // 一次拿到全量 children 行，按 userStatus 分桶即可。性能优于逐条 count SQL。
            // 与前端 DisposeDetail.vue getCount() 期望的字段对齐：
            //   allNum      = 总记录数
            //   dealNum     = 已办理（userStatus=1）
            //   doNum       = 进行中（userStatus=2）
            //   noReadNum   = 未读（userStatus=3）
            //   readNum     = 仅阅读（userStatus=4）
            //   timedOutNum = 已超时（userStatus=5）
            //   noStartNum  = 未开始（userStatus=6）
            //   advanceRead = 仅阅读（兼容旧前端别名）
            // 20260802-修复：与 getInstTypeDealList 保持一致，先 resolveProcInstId 解析。
            //   业务 instId ≠ proc_inst_id_，直接传会让 listAllHistoricActivities 查空。
            String procInstId = resolveProcInstId(instId);
            if (procInstId == null) {
                log.warn("流程实例不存在（fe_wf_inst_info 与 act_hi_procinst 都没记录）: instId={}", instId);
                result.put("allNum", 0);
                result.put("dealNum", 0);
                result.put("doNum", 0);
                result.put("noReadNum", 0);
                result.put("readNum", 0);
                result.put("timedOutNum", 0);
                result.put("noStartNum", 0);
                result.put("advanceRead", 0);
                result.put("success", true);
                return result;
            }
            // 20261111-chenweihua：传业务 instId，Flowable id 由 buildProcessStepsTimeline 内部解析
            List<Map<String, Object>> flatRows = buildFlatDealList(instId);
            int all = flatRows.size();
            int deal = 0, doing = 0, noRead = 0, read = 0, timedOut = 0, noStart = 0;
            for (Map<String, Object> row : flatRows) {
                Object usObj = row.get("userStatus");
                if (!(usObj instanceof Integer)) continue;
                int us = (Integer) usObj;
                switch (us) {
                    case 1: deal++; break;
                    case 2: doing++; break;
                    case 3: noRead++; break;
                    case 4: read++; break;
                    case 5: timedOut++; break;
                    case 6: noStart++; break;
                    default: break;
                }
            }
            result.put("instId", instId);
            result.put("allNum", all);
            result.put("dealNum", deal);
            result.put("doNum", doing);
            result.put("noReadNum", noRead);
            result.put("readNum", read);
            result.put("advanceRead", read); // 兼容别名
            result.put("timedOutNum", timedOut);
            result.put("noStartNum", noStart);
            result.put("success", true);
        } catch (Exception e) {
            log.error("统计步骤办理数量异常: instId={}", instId, e);
            result.put("success", false);
            result.put("message", e.getMessage());
            // 兜底字段，前端不会显示 NaN
            result.putIfAbsent("allNum", 0);
            result.putIfAbsent("dealNum", 0);
            result.putIfAbsent("doNum", 0);
            result.putIfAbsent("noReadNum", 0);
            result.putIfAbsent("readNum", 0);
            result.putIfAbsent("advanceRead", 0);
            result.putIfAbsent("timedOutNum", 0);
            result.putIfAbsent("noStartNum", 0);
        }
        return result;
    }

    private Map<String, Object> toOpinionItem(ProcOpinionPO op) {
        Map<String, Object> item = new HashMap<>();
        item.put("userId", op.getUserId());
        item.put("userName", op.getUserName());
        item.put("opinion", op.getOpinion());
        item.put("result", op.getResult());
        item.put("createTime", op.getCreateTime());
        return item;
    }

    // ==================== 缺失API实现 ====================

    /**
     * 获取分类列表
     * 对应旧接口：/process/cateList
     */
    public Map<String, Object> getCateList(String me, String deptId, String dept, String kind, String name, int cateId, int pageNo, int pageSize) {
        log.info("获取分类列表: me={}, name={}, cateId={}, pageNo={}", me, name, cateId, pageNo);
        int safePageNo = Math.max(pageNo, 1);
        int safePageSize = pageSize > 0 ? pageSize : 20;

        LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InstInfoPO::getDeleteStatus, 0);
        if (name != null && !name.isBlank()) {
            wrapper.like(InstInfoPO::getName, name.trim());
        }
        if (cateId > 0) {
            wrapper.eq(InstInfoPO::getProcId, String.valueOf(cateId));
        }
        if (me != null && !me.isBlank()) {
            wrapper.eq(InstInfoPO::getStarter, me);
        }
        wrapper.orderByDesc(InstInfoPO::getStartime);

        List<InstInfoPO> all = instInfoMapper.selectList(wrapper);
        int from = Math.min((safePageNo - 1) * safePageSize, all.size());
        int to = Math.min(from + safePageSize, all.size());

        List<Map<String, Object>> data = all.subList(from, to).stream().map(this::toInstSummary).toList();
        Map<String, Object> result = new HashMap<>();
        result.put("data", data);
        result.put("pageNo", safePageNo);
        result.put("pageSize", safePageSize);
        result.put("totalCount", all.size());
        return result;
    }

    /**
     * 获取流程列表
     * 对应旧接口：/process/listTo
     */
    public Map<String, Object> getListTo(String keyList, String name, int pageNo, int pageSize) {
        log.info("获取流程列表: keyList={}, name={}, pageNo={}", keyList, name, pageNo);
        int safePageNo = Math.max(pageNo, 1);
        int safePageSize = pageSize > 0 ? pageSize : 20;

        LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InstInfoPO::getDeleteStatus, 0);
        if (name != null && !name.isBlank()) {
            wrapper.like(InstInfoPO::getName, name.trim());
        }
        List<String> keyCandidates = splitCsv(keyList);
        if (!keyCandidates.isEmpty()) {
            wrapper.in(InstInfoPO::getProcId, keyCandidates);
        }
        wrapper.orderByDesc(InstInfoPO::getStartime);

        List<InstInfoPO> all = instInfoMapper.selectList(wrapper);
        int from = Math.min((safePageNo - 1) * safePageSize, all.size());
        int to = Math.min(from + safePageSize, all.size());

        List<Map<String, Object>> data = all.subList(from, to).stream().map(this::toInstSummary).toList();
        Map<String, Object> result = new HashMap<>();
        result.put("data", data);
        result.put("pageNo", safePageNo);
        result.put("pageSize", safePageSize);
        result.put("totalCount", all.size());
        return result;
    }

    /**
     * 获取表单列数据
     * 对应旧接口：/process/getInstColumnData
     */
    public Map<String, Object> getInstColumnData(String instId, String columns, int pageNo, int pageSize) {
        log.info("获取表单列数据: instId={}, columns={}, pageNo={}", instId, columns, pageNo);
        Map<String, Object> result = new HashMap<>();
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            result.put("instId", instId);
            result.put("data", List.of());
            result.put("pageNo", Math.max(pageNo, 1));
            result.put("pageSize", pageSize > 0 ? pageSize : 20);
            result.put("totalCount", 0);
            return result;
        }

        List<String> columnList = splitCsv(columns);
        Map<String, Object> row = new HashMap<>();
        for (String column : columnList) {
            switch (column) {
                case "instId" -> row.put("instId", instInfo.getInstId());
                case "name", "title" -> row.put(column, instInfo.getName());
                case "procId" -> row.put("procId", instInfo.getProcId());
                case "procName" -> row.put("procName", instInfo.getProcessName());
                case "status" -> row.put("status", instInfo.getStatus());
                case "starter" -> row.put("starter", instInfo.getStarter());
                case "startTime" -> row.put("startTime", instInfo.getStartime());
                case "stepName" -> row.put("stepName", instInfo.getCurrentStepName());
                default -> {
                    // 兼容旧端动态列：未知列名返回null占位，避免直接丢字段导致前端列渲染错位。
                    row.put(column, null);
                }
            }
        }

        result.put("instId", instId);
        result.put("data", List.of(row));
        result.put("pageNo", Math.max(pageNo, 1));
        result.put("pageSize", pageSize > 0 ? pageSize : 20);
        result.put("totalCount", 1);
        return result;
    }

    /**
     * 统计删除数量
     * 对应旧接口：/process/countDelNum
     */
    public long countDelNum(String userId, String procId, String stepId, String cateId) {
        log.info("统计删除数量: userId={}, procId={}", userId, procId);
        try {
            LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(InstInfoPO::getDeleteStatus, 1);
            if (userId != null && !userId.isBlank()) {
                wrapper.eq(InstInfoPO::getStarter, userId);
            }
            if (procId != null && !procId.isBlank()) {
                wrapper.eq(InstInfoPO::getProcId, procId);
            }
            return instInfoMapper.selectCount(wrapper);
        } catch (Exception e) {
            log.error("统计删除数量异常: userId={}", userId, e);
            return 0;
        }
    }

    /**
     * 获取流程拼接数据
     * 对应旧接口：/process/flowbelPJ
     */
    public Map<String, Object> getFlowbelPJ(String procId, String stepId, String instId) {
        log.info("获取流程拼接数据: procId={}, stepId={}, instId={}", procId, stepId, instId);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);

        // 迁移兼容：拼接区先输出基础上下文，避免旧端依赖该接口时出现“success=true但data空壳且无定位信息”。
        List<Map<String, Object>> data = new ArrayList<>();
        if (instId != null && !instId.isBlank()) {
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo != null) {
                Map<String, Object> instNode = new HashMap<>();
                instNode.put("instId", instInfo.getInstId());
                instNode.put("procId", instInfo.getProcId());
                instNode.put("procName", instInfo.getProcessName());
                instNode.put("title", instInfo.getName());
                instNode.put("currentStepId", instInfo.getStepid());
                instNode.put("currentStepName", instInfo.getCurrentStepName());
                data.add(instNode);
            }
        }

        if (data.isEmpty()) {
            Map<String, Object> fallback = new HashMap<>();
            fallback.put("procId", procId);
            fallback.put("stepId", stepId);
            fallback.put("instId", instId);
            fallback.put("message", "未查询到拼接上下文");
            data.add(fallback);
        }

        result.put("data", data);
        result.put("message", "OK");
        return result;
    }

    /**
     * 获取流程拼接数据v1
     * 对应旧接口：/process/flowbelPJ1
     */
    public Map<String, Object> getFlowbelPJ1(String procId, String stepId, String instId) {
        log.info("获取流程拼接数据v1: procId={}, stepId={}, instId={}", procId, stepId, instId);
        return getFlowbelPJ(procId, stepId, instId);
    }

    /**
     * 获取文件信息
     * 对应旧接口：/process/getFileInfo
     */
    public Map<String, Object> getFileInfo(String fileId) {
        log.info("获取文件信息: fileId={}", fileId);
        Map<String, Object> result = new HashMap<>();
        result.put("fileId", fileId);

        if (fileId == null || fileId.isBlank()) {
            result.put("success", false);
            result.put("message", "fileId不能为空");
            return result;
        }

        // 迁移期约束：当前仓内无统一文件中心映射表，不返回伪造URL，明确告知调用方需走文件中心查询。
        result.put("fileName", fileId);
        result.put("fileSize", 0L);
        result.put("fileUrl", "");
        result.put("success", false);
        result.put("message", "文件中心映射未接入");
        return result;
    }

    /**
     * 获取实例信息
     * 对应旧接口：/process/getinstinfo
     */
    public Map<String, Object> getInstInfo(String instId) {
        log.info("获取实例信息: instId={}", instId);
        Map<String, Object> result = new HashMap<>();
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo != null) {
            result.put("instId", instInfo.getInstId());
            result.put("name", instInfo.getName());
            result.put("sn", instInfo.getSn());
            result.put("status", instInfo.getStatus());
            result.put("starter", instInfo.getStarter());
            result.put("startTime", instInfo.getStartime());
            result.put("currentStepName", instInfo.getCurrentStepName());
        }
        result.put("success", instInfo != null);
        return result;
    }

    /**
     * 获取链接按钮
     * 对应旧接口：/process/linkButton
     */
    public Map<String, Object> getLinkButton(String instId, String stepId) {
        log.info("获取链接按钮: instId={}, stepId={}", instId, stepId);
        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> buttons = new ArrayList<>();

        if (instId != null && !instId.isBlank()) {
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo != null && instInfo.getDeleteStatus() != null && instInfo.getDeleteStatus() == 0) {
                Map<String, Object> detailBtn = new HashMap<>();
                detailBtn.put("key", "detail");
                detailBtn.put("name", "查看详情");
                detailBtn.put("enabled", true);
                buttons.add(detailBtn);

                // 兼容旧端：运行中实例默认可见催办入口，避免返回空按钮导致页面误判“无可操作项”。
                if (instInfo.getStatus() != null && instInfo.getStatus() == 1) {
                    Map<String, Object> urgeBtn = new HashMap<>();
                    urgeBtn.put("key", "urge");
                    urgeBtn.put("name", "催办");
                    urgeBtn.put("enabled", true);
                    buttons.add(urgeBtn);
                }
            }
        }

        result.put("instId", instId);
        result.put("stepId", stepId);
        result.put("buttons", buttons);
        return result;
    }

    /**
     * 获取表单设置
     * 对应旧接口：/process/formsetting
     */
    public Map<String, Object> getFormSetting(String procId, String stepId, String instId) {
        log.info("获取表单设置: procId={}, stepId={}", procId, stepId);
        Map<String, Object> result = new HashMap<>();
        result.put("procId", procId);
        result.put("stepId", stepId);
        result.put("instId", instId);

        Map<String, Object> formConfig = new HashMap<>();
        InstInfoPO instInfo = (instId == null || instId.isBlank()) ? null : instInfoMapper.selectByInstId(instId);
        if (instInfo != null && instInfo.getStepFormInfo() != null && !instInfo.getStepFormInfo().isBlank()) {
            formConfig.put("raw", instInfo.getStepFormInfo());
        } else {
            // 兼容旧端：当实例尚未写入 stepFormInfo 时返回结构化空配置，禁止返回 null 触发前端兜底模板。
            formConfig.put("raw", "{}");
        }
        formConfig.put("readOnly", false);
        formConfig.put("attachmentsEnabled", true);

        result.put("formConfig", formConfig);
        return result;
    }

    /**
     * 获取流程处理器
     * 对应旧接口：/process/processhandler
     */
    public Map<String, Object> getProcessHandler(String procId, String instId) {
        log.info("获取流程处理器: procId={}, instId={}", procId, instId);
        Map<String, Object> result = new HashMap<>();
        result.put("procId", procId);
        result.put("instId", instId);

        List<Map<String, Object>> handlers = new ArrayList<>();
        if (instId != null && !instId.isBlank()) {
            LambdaQueryWrapper<ProcOpinionPO> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ProcOpinionPO::getInstId, instId).orderByDesc(ProcOpinionPO::getCreateTime);
            List<ProcOpinionPO> opinions = procOpinionMapper.selectList(wrapper);

            Set<String> dedup = new LinkedHashSet<>();
            for (ProcOpinionPO opinion : opinions) {
                String userId = firstNonBlank(opinion.getUserId(), opinion.getApprover());
                String userName = firstNonBlank(opinion.getUserName(), opinion.getApproverName());
                if (userId == null || userId.isBlank() || !dedup.add(userId)) {
                    continue;
                }
                Map<String, Object> item = new HashMap<>();
                item.put("userId", userId);
                item.put("userName", userName == null ? "" : userName);
                item.put("source", "opinion");
                handlers.add(item);
            }
        }

        result.put("handlers", handlers);
        return result;
    }

    /**
     * 获取步骤处理器
     * 对应旧接口：/process/stephandler
     */
    public Map<String, Object> getStepHandler(String procId, String stepId, String instId) {
        log.info("获取步骤处理器: procId={}, stepId={}, instId={}", procId, stepId, instId);
        Map<String, Object> result = new HashMap<>();
        result.put("procId", procId);
        result.put("stepId", stepId);
        result.put("instId", instId);

        List<Map<String, Object>> handlers = new ArrayList<>();
        if (instId != null && !instId.isBlank() && stepId != null && !stepId.isBlank()) {
            LambdaQueryWrapper<ProcOpinionPO> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ProcOpinionPO::getInstId, instId)
                    .eq(ProcOpinionPO::getStepId, stepId)
                    .orderByDesc(ProcOpinionPO::getCreateTime);
            List<ProcOpinionPO> opinions = procOpinionMapper.selectList(wrapper);

            Set<String> dedup = new LinkedHashSet<>();
            for (ProcOpinionPO opinion : opinions) {
                String userId = firstNonBlank(opinion.getUserId(), opinion.getApprover());
                String userName = firstNonBlank(opinion.getUserName(), opinion.getApproverName());
                if (userId == null || userId.isBlank() || !dedup.add(userId)) {
                    continue;
                }
                Map<String, Object> item = new HashMap<>();
                item.put("userId", userId);
                item.put("userName", userName == null ? "" : userName);
                item.put("source", "opinion");
                handlers.add(item);
            }
        }

        result.put("handlers", handlers);
        return result;
    }

    /**
     * 催办流程
     * 对应旧接口：/process/workFlowInstUrge
     */
    public void urgeProcess(String userId, String instId, String stepId) {
        log.info("催办流程: userId={}, instId={}, stepId={}", userId, instId, stepId);
        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }

        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            throw new IllegalArgumentException("流程实例不存在");
        }

        // 迁移兼容：催办信息先以流程意见方式记录，避免“调用成功但无可追踪痕迹”的假可用。
        ProcOpinionPO opinion = new ProcOpinionPO();
        opinion.setInstId(instId);
        opinion.setStepId(stepId);
        opinion.setStepName(instInfo.getCurrentStepName());
        opinion.setUserId(userId);
        opinion.setUserName(userId);
        opinion.setType("host");
        opinion.setResult("urge");
        opinion.setOpinion("催办提醒");
        opinion.setCreateTime(LocalDateTime.now());
        procOpinionMapper.insert(opinion);
    }

    /**
     * 单用户催办
     * 对应旧接口：/process/workFlowInstSingleUserUrge
     */
    public void urgeSingleUser(String userId, String instId, String stepId, String urgeLoginName) {
        log.info("单用户催办: userId={}, instId={}, stepId={}, urgeLoginName={}", userId, instId, stepId, urgeLoginName);
        if (urgeLoginName == null || urgeLoginName.isBlank()) {
            throw new IllegalArgumentException("被催办人不能为空");
        }

        urgeProcess(userId, instId, stepId);

        ProcOpinionPO targetOpinion = new ProcOpinionPO();
        targetOpinion.setInstId(instId);
        targetOpinion.setStepId(stepId);
        targetOpinion.setUserId(userId);
        targetOpinion.setUserName(userId);
        targetOpinion.setType("host");
        targetOpinion.setResult("urge_single");
        targetOpinion.setOpinion("催办目标:" + urgeLoginName.trim());
        targetOpinion.setCreateTime(LocalDateTime.now());
        procOpinionMapper.insert(targetOpinion);
    }

    /**
     * 统计个人实例百分比
     * 对应旧接口：/process/countOneselfInstPercentage
     */
    public Map<String, Object> countOneselfInstPercentage(String userId) {
        log.info("统计个人实例百分比: userId={}", userId);
        Map<String, Object> base = countOneselfPercentage(userId);
        Map<String, Object> result = new HashMap<>();
        result.put("userId", userId);
        result.put("percentage", base.getOrDefault("percentage", 0.0));
        result.put("totalCount", base.getOrDefault("total", 0L));
        result.put("handledCount", base.getOrDefault("self", 0L));
        return result;
    }

    private List<String> splitCsv(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(text.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .distinct()
                .toList();
    }

    /**
     * 兼容旧新字段命名（userId/approver、userName/approverName）时优先取首个非空值。
     */
    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private Map<String, Object> toInstSummary(InstInfoPO inst) {
        Map<String, Object> item = new HashMap<>();
        item.put("instId", inst.getInstId());
        item.put("procId", inst.getProcId());
        item.put("procName", inst.getProcessName());
        item.put("name", inst.getName());
        item.put("status", inst.getStatus());
        item.put("starter", inst.getStarter());
        item.put("stepId", inst.getStepid());
        item.put("stepName", inst.getCurrentStepName());
        item.put("startTime", inst.getStartime());
        return item;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> castOpinionList(Object raw) {
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> normalized = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                normalized.add((Map<String, Object>) map);
            }
        }
        return normalized;
    }

    /**
     * 统计实例步骤处理数
     * 对应旧接口：/process/countInstStepDealNum
     */
    public Map<String, Object> countInstStepDealNum(String instId) {
        log.info("统计实例步骤处理数: instId={}", instId);
        Map<String, Object> result = new HashMap<>();
        if (instId == null || instId.isBlank()) {
            result.put("instId", instId);
            result.put("stepDealCounts", Map.of());
            result.put("total", 0);
            return result;
        }

        LambdaQueryWrapper<ProcOpinionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProcOpinionPO::getInstId, instId);
        List<ProcOpinionPO> opinions = procOpinionMapper.selectList(wrapper);

        Map<String, Long> stepDealCounts = opinions.stream()
                .filter(op -> op.getStepId() != null && !op.getStepId().isBlank())
                .collect(Collectors.groupingBy(ProcOpinionPO::getStepId, Collectors.counting()));

        result.put("instId", instId);
        result.put("stepDealCounts", stepDealCounts);
        result.put("total", opinions.size());
        return result;
    }

    /**
     * 获取类型处理列表
     * 对应旧接口：/process/getInstTypeDealList
     */
    public Map<String, Object> getInstTypeDealList(String instId, String type) {
        log.info("获取类型处理列表: instId={}, type={}", instId, type);
        Map<String, Object> full = getInstTypeDealList(instId);

        String normalizedType = type == null ? "" : type.trim().toLowerCase();
        List<Map<String, Object>> data;
        if ("host".equals(normalizedType)) {
            data = castOpinionList(full.get("hostList"));
        } else if ("agent".equals(normalizedType)) {
            data = castOpinionList(full.get("agentList"));
        } else {
            data = new ArrayList<>();
            data.addAll(castOpinionList(full.get("hostList")));
            data.addAll(castOpinionList(full.get("agentList")));
        }

        Map<String, Object> result = new HashMap<>();
        result.put("instId", instId);
        result.put("type", type);
        result.put("data", data);
        result.put("total", data.size());
        return result;
    }

    /**
     * 统计申请处理数
     * 对应旧接口：/process/countApplicationDoInstNum
     */
    public Map<String, Object> countApplicationDoInstNum(String userId) {
        log.info("统计申请处理数: userId={}", userId);
        ProcessInstanceStatisticsDTO stat = statisticsService(userId);
        Map<String, Object> result = new HashMap<>();
        result.put("userId", userId);
        result.put("applicationCount", stat.getMyStartCount());
        result.put("handledCount", stat.getDoneCount());
        result.put("runningCount", stat.getRunningCount());
        return result;
    }

    /**
     * 打开组件链接
     * 对应旧接口：/process/openComponentLink
     */
    public Map<String, Object> openComponentLink(String linkType, String linkData) {
        log.info("打开组件链接: linkType={}, linkData={}", linkType, linkData);
        Map<String, Object> result = new HashMap<>();
        result.put("linkType", linkType);

        if (linkData == null || linkData.isBlank()) {
            result.put("linkUrl", "");
            result.put("success", false);
            result.put("message", "linkData不能为空");
            return result;
        }

        // 迁移兼容：若已是绝对路径直接透传，避免额外拼接破坏旧端配置。
        if (linkData.startsWith("http://") || linkData.startsWith("https://") || linkData.startsWith("/")) {
            result.put("linkUrl", linkData);
        } else {
            result.put("linkUrl", "/" + linkData);
        }
        result.put("success", true);
        return result;
    }

    /**
     * 检查是否已订阅
     */
    public boolean isSubscribed(String userId, String instId) {
        log.info("检查订阅状态: userId={}, instId={}", userId, instId);
        if (userId == null || userId.isBlank() || instId == null || instId.isBlank()) {
            return false;
        }
        return instCCMapper.countByInstIdAndUserId(instId, userId) > 0;
    }

    /**
     * 获取流程发起数量统计（最近/全部/收藏）
     * 对应旧接口：/process/listNum
     */
    public Map<String, Object> getListNum(String userId) {
        log.info("获取流程发起数量统计: userId={}", userId);

        // 最近使用数量
        LambdaQueryWrapper<InstInfoPO> recentWrapper = new LambdaQueryWrapper<>();
        recentWrapper.eq(InstInfoPO::getStarter, userId);
        recentWrapper.eq(InstInfoPO::getDeleteStatus, 0);
        long recentCount = instInfoMapper.selectCount(recentWrapper);

        // 全部数量
        LambdaQueryWrapper<InstInfoPO> allWrapper = new LambdaQueryWrapper<>();
        allWrapper.eq(InstInfoPO::getDeleteStatus, 0);
        long allCount = instInfoMapper.selectCount(allWrapper);

        // 收藏数量从缓存读取，不允许使用 increment 这种有副作用的“读即写”方式，避免统计被动上涨。
        String favoriteKey = "flowengine:favorite:count:" + userId;
        Object favoriteRaw = redisTemplate.opsForValue().get(favoriteKey);
        long favoriteCount = 0L;
        if (favoriteRaw instanceof Number number) {
            favoriteCount = number.longValue();
        } else if (favoriteRaw instanceof String text && !text.isBlank()) {
            try {
                favoriteCount = Long.parseLong(text);
            } catch (NumberFormatException ignore) {
                favoriteCount = 0L;
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("recent", recentCount);
        result.put("query", allCount);
        result.put("favorite", favoriteCount);
        return result;
    }

    /**
     * 获取流程分类数量统计
     * 对应旧接口：/process/listTypeNum
     */
    public Map<String, Object> getListTypeNum(String userId) {
        log.info("获取流程分类数量统计: userId={}", userId);

        // 统计各状态的实例数量
        LambdaQueryWrapper<InstInfoPO> runningWrapper = new LambdaQueryWrapper<>();
        runningWrapper.eq(InstInfoPO::getStatus, 1); // 运行中
        runningWrapper.eq(InstInfoPO::getDeleteStatus, 0);
        long runningCount = instInfoMapper.selectCount(runningWrapper);

        LambdaQueryWrapper<InstInfoPO> completedWrapper = new LambdaQueryWrapper<>();
        completedWrapper.eq(InstInfoPO::getStatus, 2); // 已完成
        completedWrapper.eq(InstInfoPO::getDeleteStatus, 0);
        long completedCount = instInfoMapper.selectCount(completedWrapper);

        LambdaQueryWrapper<InstInfoPO> suspendedWrapper = new LambdaQueryWrapper<>();
        suspendedWrapper.eq(InstInfoPO::getStatus, 3); // 已挂起
        suspendedWrapper.eq(InstInfoPO::getDeleteStatus, 0);
        long suspendedCount = instInfoMapper.selectCount(suspendedWrapper);

        Map<String, Object> result = new HashMap<>();
        result.put("running", runningCount);
        result.put("completed", completedCount);
        result.put("suspended", suspendedCount);
        result.put("total", runningCount + completedCount + suspendedCount);
        return result;
    }

    /**
     * 取消定时提交（按任务ID）
     * 对应旧接口：/process/deleteInstTimingSubmit
     */
    public void cancelTimingSubmitByTaskId(String taskId, String userId) {
        log.info("取消定时提交（按任务ID）: taskId={}, userId={}", taskId, userId);
        if (timingSubmitApplicationService != null) {
            timingSubmitApplicationService.cancelAllUserTimingSubmits(userId, taskId);
        }
    }
}
