package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceQueryDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceSelectorDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceSelectorVO;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程实例查询服务
 * 负责流程实例的各种查询操作
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 说明：此服务使用 CQRS 模式，包含跨表查询（workflowSysUserMapper、instStepMapper），
 *       标记 @CQRSQueryService 注解以在架构测试中获得豁免
 */
@Slf4j
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含跨表查询（workflowSysUserMapper、instStepMapper），不适合简单的Repository端口抽象")
public class ProcessInstanceQueryService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    private final InstInfoMapper instInfoMapper;
    private final InstInfoRepository instInfoRepository;
    private final org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper workflowSysUserMapper;
    private final org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper instStepMapper;
    private final ProcessInstanceLifecycleService lifecycleService;

    /**
     * 分页查询流程实例
     * 
     * @param query 查询条件
     * @return 流程实例列表
     */
    public List<InstInfoVO> queryPage(ProcessInstanceQueryDTO query) {
        log.debug("分页查询流程实例: procKey={}, starter={}, status={}", 
                query.getProcKey(), query.getStarter(), query.getStatus());

        var wrapper = buildQueryWrapper(query);
        wrapper.orderByDesc(InstInfoPO::getStartime);

        int offset = (query.getPageNum() - 1) * query.getPageSize();
        List<InstInfoPO> poList = instInfoMapper.selectPage(
                new Page<>(offset / query.getPageSize() + 1, query.getPageSize()),
                wrapper
        ).getRecords();
        
        List<InstInfoVO> voList = WorkflowPOConverter.INSTANCE.toInstInfoVOList(poList);
        
        // 后置填充：发起人姓名/部门
        fillStarterInfo(voList);
        // 后置填充：当前办理人
        fillCurrentHandler(voList);
        
        return voList;
    }

    /**
     * 统计流程实例总数
     * 
     * @param query 查询条件
     * @return 总数
     */
    public long countByQuery(ProcessInstanceQueryDTO query) {
        var wrapper = buildQueryWrapper(query);
        return instInfoMapper.selectCount(wrapper);
    }

    /**
     * 监控列表查询（对齐 jiusys 接口）
     * 
     * @param cateId 分类ID
     * @param name 工作名称
     * @param sn 流水号
     * @param status 状态
     * @param fromdate 开始日期
     * @param todate 结束日期
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 监控列表数据
     */
    public Map<String, Object> queryMonitorPage(String cateId, String name, String sn, 
                                               String status, String fromdate, String todate, 
                                               Integer pageNum, Integer pageSize) {
        log.debug("监控列表查询: cateId={}, name={}, status={}", cateId, name, status);
        
        if (pageNum == null || pageNum < 1) {
            throw new IllegalArgumentException("页码参数错误");
        }
        if (pageSize == null || pageSize < 1) {
            throw new IllegalArgumentException("每页数量参数错误");
        }
        
        var wrapper = new LambdaQueryWrapper<InstInfoPO>();
        wrapper.eq(InstInfoPO::getDelFlag, 0);
        
        if (cateId != null && !cateId.isBlank()) {
            wrapper.eq(InstInfoPO::getProcId, cateId);
        }
        if (name != null && !name.isBlank()) {
            wrapper.like(InstInfoPO::getName, name);
        }
        if (sn != null && !sn.isBlank()) {
            wrapper.like(InstInfoPO::getSn, sn);
        }
        if (status != null && !status.isBlank()) {
            try {
                wrapper.eq(InstInfoPO::getStatus, Integer.parseInt(status));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("状态参数格式错误");
            }
        }
        if (fromdate != null && !fromdate.isBlank()) {
            wrapper.ge(InstInfoPO::getStartime, fromdate + " 00:00:00");
        }
        if (todate != null && !todate.isBlank()) {
            wrapper.le(InstInfoPO::getStartime, todate + " 23:59:59");
        }
        wrapper.orderByDesc(InstInfoPO::getStartime);

        Page<InstInfoPO> page = instInfoMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        
        List<String> instIds = page.getRecords().stream()
                .map(InstInfoPO::getInstId)
                .filter(Objects::nonNull)
                .toList();
        
        // 批量查询当前步骤和办理人
        Map<String, String> curhandlerMap = new HashMap<>();
        Map<String, String> curstepMap = new HashMap<>();
        if (!instIds.isEmpty()) {
            try {
                List<org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO> currentSteps =
                        instStepMapper.selectCurrentStepsByInstIds(instIds);
                for (var step : currentSteps) {
                    if (step.getInstId() != null) {
                        if (step.getStepName() != null && !step.getStepName().isBlank()) {
                            curstepMap.putIfAbsent(step.getInstId(), step.getStepName());
                        }
                        if (step.getCurhandler() != null && !step.getCurhandler().isBlank()) {
                            curhandlerMap.putIfAbsent(step.getInstId(), step.getCurhandler());
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("批量查询当前步骤失败: {}", e.getMessage());
            }
        }
        
        // 构建返回数据
        List<Map<String, Object>> rows = page.getRecords().stream().map(po -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", po.getId());
            row.put("instid", po.getInstId());
            row.put("instId", po.getInstId());
            row.put("procid", po.getProcId());
            row.put("procId", po.getProcId());
            row.put("stepid", po.getStepid() != null ? po.getStepid() : po.getCurrentStepId());
            row.put("stepId", po.getStepid() != null ? po.getStepid() : po.getCurrentStepId());
            row.put("formid", po.getFormId());
            row.put("formId", po.getFormId());
            row.put("frmver", po.getFrmVer());
            row.put("frmVer", po.getFrmVer());
            row.put("taskid", po.getTaskid());
            row.put("taskId", po.getTaskid());
            row.put("sn", po.getSn());
            row.put("name", po.getName());
            row.put("startuser", po.getStarter());
            row.put("startdate", po.getStartime() != null ? DATE_FORMATTER.format(po.getStartime()) : null);
            row.put("urgency", po.getUrgency());
            row.put("curstep", curstepMap.get(po.getInstId()));
            row.put("curhandler", curhandlerMap.get(po.getInstId()));
            row.put("status", po.getStatus());
            row.put("deleteStatus", po.getDeleteStatus());
            row.put("holdUpStatus", po.getHoldUpStatus());
            return row;
        }).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", rows);
        result.put("list", rows);
        result.put("totalCount", page.getTotal());
        result.put("total", page.getTotal());
        result.put("pageNo", pageNum);
        result.put("pageNum", pageNum);
        result.put("page", pageNum);
        result.put("pageSize", pageSize);
        
        return result;
    }

    /**
     * 获取实例选择器数据
     * 
     * @param dto 查询条件
     * @return 选择器数据列表
     */
    public List<ProcessInstanceSelectorVO> getSelectorDataInstList(ProcessInstanceSelectorDTO dto) {
        log.debug("获取实例选择器数据: procId={}, starter={}, keyword={}", 
                dto.getProcId(), dto.getStarter(), dto.getKeyword());

        var wrapper = new LambdaQueryWrapper<InstInfoPO>();

        if (dto.getProcId() != null && !dto.getProcId().isBlank()) {
            wrapper.eq(InstInfoPO::getProcId, dto.getProcId());
        }
        if (dto.getInstId() != null && !dto.getInstId().isBlank()) {
            wrapper.eq(InstInfoPO::getInstId, dto.getInstId());
        }
        if (dto.getStarter() != null && !dto.getStarter().isBlank()) {
            wrapper.eq(InstInfoPO::getStarter, dto.getStarter());
        }
        if (dto.getStatus() != null) {
            wrapper.eq(InstInfoPO::getStatus, dto.getStatus());
        }
        if (dto.getKeyword() != null && !dto.getKeyword().isBlank()) {
            wrapper.and(w -> w.like(InstInfoPO::getName, dto.getKeyword())
                    .or().like(InstInfoPO::getSn, dto.getKeyword()));
        }

        wrapper.eq(InstInfoPO::getDeleteStatus, 0)
                .orderByDesc(InstInfoPO::getStartime);

        Page<InstInfoPO> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        List<InstInfoPO> list = instInfoMapper.selectPage(page, wrapper).getRecords();

        return list.stream()
                .map(this::toSelectorVO)
                .collect(Collectors.toList());
    }

    /**
     * 构建查询条件
     * 
     * @param query 查询条件
     * @return 查询包装器
     */
    private LambdaQueryWrapper<InstInfoPO> buildQueryWrapper(ProcessInstanceQueryDTO query) {
        var wrapper = new LambdaQueryWrapper<InstInfoPO>();

        if (query.getInstId() != null && !query.getInstId().isBlank()) {
            wrapper.eq(InstInfoPO::getInstId, query.getInstId());
        }
        if (query.getProcKey() != null && !query.getProcKey().isBlank()) {
            wrapper.eq(InstInfoPO::getProcKey, query.getProcKey());
        }
        if (query.getCategoryId() != null && !query.getCategoryId().isBlank()) {
            wrapper.eq(InstInfoPO::getProcId, query.getCategoryId());
        }
        if (query.getName() != null && !query.getName().isBlank()) {
            wrapper.like(InstInfoPO::getName, query.getName());
        }
        if (query.getSn() != null && !query.getSn().isBlank()) {
            wrapper.like(InstInfoPO::getSn, query.getSn());
        }
        if (query.getStarter() != null && !query.getStarter().isBlank()) {
            wrapper.eq(InstInfoPO::getStarter, query.getStarter());
        }
        if (query.getStatus() != null) {
            wrapper.eq(InstInfoPO::getStatus, query.getStatus());
        }
        if (query.getUrgency() != null && !query.getUrgency().isBlank()) {
            wrapper.eq(InstInfoPO::getUrgency, query.getUrgency());
        }
        if (query.getBusinessKey() != null && !query.getBusinessKey().isBlank()) {
            wrapper.eq(InstInfoPO::getBusinessKey, query.getBusinessKey());
        }
        if (query.getBusinessType() != null && !query.getBusinessType().isBlank()) {
            wrapper.eq(InstInfoPO::getBusinessType, query.getBusinessType());
        }

        wrapper.eq(InstInfoPO::getDeleteStatus, 0);
        return wrapper;
    }

    /**
     * 填充发起人信息（批量查询避免 N+1）
     * 开发时间：2026-09-05
     * 作者：chenweihua
     * 优化：使用批量查询接口 selectByUserIds 替代循环查询，彻底解决 N+1 问题
     * @param list 流程实例列表
     */
    private void fillStarterInfo(List<InstInfoVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        
        Set<String> starterSet = list.stream()
                .map(InstInfoVO::getStarter)
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.toSet());
        
        if (starterSet.isEmpty()) {
            return;
        }
        
        Map<String, org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO> userMap = new HashMap<>();
        try {
            // 彻底优化：使用批量查询接口替代循环查询
            List<String> userIdList = new ArrayList<>(starterSet);
            List<org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO> users = 
                    workflowSysUserMapper.selectByUserIds(userIdList);
            
            if (users != null) {
                userMap = users.stream().collect(Collectors.toMap(
                        user -> String.valueOf(user.getUserId()),
                        user -> user,
                        (v1, v2) -> v1 // 保留第一个值，处理重复key
                ));
            }
        } catch (Exception e) {
            log.warn("批量查询用户信息失败: {}", e.getMessage());
        }
        
        for (InstInfoVO vo : list) {
            String starter = vo.getStarter();
            if (starter == null || starter.isBlank()) {
                continue;
            }
            org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO user = userMap.get(starter);
            if (user != null) {
                String realName = user.getNickName();
                if (realName == null || realName.isBlank()) {
                    realName = user.getUserName();
                }
                vo.setUserId(user.getUserId());
                vo.setUserName(realName);
                vo.setDeptName(user.getDepartmentName());
            }
        }
    }

    /**
     * 填充当前办理人（批量查询）
     * 
     * @param list 流程实例列表
     */
    private void fillCurrentHandler(List<InstInfoVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        
        List<String> instIds = list.stream()
                .map(InstInfoVO::getInstId)
                .filter(s -> s != null && !s.isBlank())
                .toList();
        
        if (instIds.isEmpty()) {
            return;
        }
        
        Map<String, String> handlerMap = new HashMap<>();
        try {
            List<org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO> steps =
                    instStepMapper.selectCurrentStepsByInstIds(instIds);
            if (steps != null) {
                for (var step : steps) {
                    if (step.getInstId() != null && step.getCurhandler() != null && !step.getCurhandler().isBlank()) {
                        handlerMap.put(step.getInstId(), step.getCurhandler());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("批量查询当前办理人失败: {}", e.getMessage());
        }
        
        for (InstInfoVO vo : list) {
            vo.setCurhandler(handlerMap.get(vo.getInstId()));
        }
    }

    /**
     * 转换为选择器 VO
     * 
     * @param po 流程实例 PO
     * @return 选择器 VO
     */
    private ProcessInstanceSelectorVO toSelectorVO(InstInfoPO po) {
        return new ProcessInstanceSelectorVO(
                po.getInstId(),
                po.getName(),
                po.getSn(),
                po.getStarter(),
                null, // starterName 需要通过用户服务获取
                po.getProcId(),
                null, // procName 需要通过流程定义服务获取
                po.getCurrentStepName(),
                po.getStatus(),
                getStatusText(po.getStatus()),
                po.getStartime() != null ? po.getStartime().format(DATE_FORMATTER) : null,
                po.getUrgency(),
                getUrgencyText(po.getUrgency())
        );
    }

    /**
     * 获取状态文本
     * 
     * @param status 状态值
     * @return 状态文本
     */
    private String getStatusText(Integer status) {
        if (status == null) return null;
        return switch (status) {
            case -1 -> "草稿";
            case 0 -> "已取消";
            case 1 -> "进行中";
            case 2 -> "已完成";
            case 9 -> "已终止";
            default -> "未知";
        };
    }

    /**
     * 获取紧急程度文本
     * 
     * @param urgency 紧急程度
     * @return 紧急程度文本
     */
    private String getUrgencyText(String urgency) {
        if (urgency == null || urgency.isBlank()) return "普通";
        return switch (urgency) {
            case "urgent", "紧急" -> "紧急";
            case "very_urgent", "非常紧急", "加急" -> "非常紧急";
            default -> "普通";
        };
    }

    /**
     * 获取我的相关实例列表
     * 
     * @param userId 用户ID
     * @param keyword 关键字搜索
     * @param relateType 关联类型
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 相关实例列表
     */
    public List<org.flowengine.workflow.application.workflow.dto.MyRelatedInstanceVO> getMyRelateInstList(
            String userId, String keyword, String relateType, int pageNum, int pageSize) {
        log.info("获取我的相关实例: userId={}, keyword={}, relateType={}, pageNum={}, pageSize={}",
                userId, keyword, relateType, pageNum, pageSize);

        List<InstInfoPO> instances = new ArrayList<>();

        // 根据关联类型查询
        if (relateType == null || relateType.isBlank() || "launch".equalsIgnoreCase(relateType)) {
            // 我发起的
            var wrapper = new LambdaQueryWrapper<InstInfoPO>();
            wrapper.eq(InstInfoPO::getStarter, userId)
                    .eq(InstInfoPO::getDeleteStatus, 0);
            if (keyword != null && !keyword.isBlank()) {
                wrapper.and(w -> w.like(InstInfoPO::getName, keyword)
                        .or().like(InstInfoPO::getSn, keyword));
            }
            wrapper.orderByDesc(InstInfoPO::getStartime);
            instances.addAll(instInfoMapper.selectList(wrapper));
        }

        if (relateType == null || relateType.isBlank() || "handle".equalsIgnoreCase(relateType)) {
            // 我办理的（需要查询Flowable任务）
            try {
                List<String> handledInstIds = lifecycleService.getFlowableEngineService().getHandledInstanceIds(userId);
                if (handledInstIds != null && !handledInstIds.isEmpty()) {
                    // 批量查询避免 N+1 问题
                    var wrapper = new LambdaQueryWrapper<InstInfoPO>();
                    wrapper.in(InstInfoPO::getInstId, handledInstIds)
                            .eq(InstInfoPO::getDeleteStatus, 0);
                    List<InstInfoPO> handledInstances = instInfoMapper.selectList(wrapper);
                    
                    // 使用 Set 来去重，避免 PO 对象 equals 方法未正确实现的问题
                    Set<String> existingInstIds = instances.stream()
                            .map(InstInfoPO::getInstId)
                            .filter(Objects::nonNull)
                            .collect(Collectors.toSet());
                    
                    for (InstInfoPO po : handledInstances) {
                        if (keyword == null || keyword.isBlank()
                                || (po.getName() != null && po.getName().contains(keyword))
                                || (po.getSn() != null && po.getSn().contains(keyword))) {
                            if (po.getInstId() != null && !existingInstIds.contains(po.getInstId())) {
                                instances.add(po);
                                existingInstIds.add(po.getInstId());
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("获取办理实例失败: userId={}", userId, e);
            }
        }

        // 分页
        int start = (pageNum - 1) * pageSize;
        int end = Math.min(start + pageSize, instances.size());
        if (start >= instances.size()) {
            return List.of();
        }
        List<InstInfoPO> pagedList = instances.subList(start, end);

        return pagedList.stream()
                .map(po -> new org.flowengine.workflow.application.workflow.dto.MyRelatedInstanceVO(
                        po.getInstId(),
                        po.getName(),
                        po.getSn(),
                        po.getStarter(),
                        null, // starterName - 需要通过用户服务获取
                        po.getProcId(),
                        po.getProcessName(),
                        po.getCurrentStepName(),
                        po.getStatus(),
                        po.getStartime() != null ? po.getStartime().format(DATE_FORMATTER) : null,
                        po.getUpdateTime() != null ? po.getUpdateTime().format(DATE_FORMATTER) : null,
                        po.getUrgency(),
                        determineRelateType(po, userId),
                        po.getStartime() != null ? po.getStartime().format(DATE_FORMATTER) : null
                ))
                .collect(Collectors.toList());
    }

    /**
     * 判断关联类型
     * 
     * @param po 流程实例PO
     * @param userId 用户ID
     * @return 关联类型
     */
    private String determineRelateType(InstInfoPO po, String userId) {
        if (po.getStarter() != null && userId.equals(po.getStarter())) {
            return "launch";
        }
        // 后续可通过查询任务历史判断是handle还是cc
        return "handle";
    }
}
