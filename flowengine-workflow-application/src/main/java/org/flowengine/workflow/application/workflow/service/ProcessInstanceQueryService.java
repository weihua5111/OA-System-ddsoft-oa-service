package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.workflow.dto.MyRelatedInstanceVO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceQueryDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceSelectorDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceSelectorVO;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.model.definition.ProcessDefinition;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstInfoQueryCriteria;
import org.flowengine.workflow.domain.model.instance.InstStepBrief;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.ProcessDefinitionRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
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
 * 说明：此服务使用 CQRS 模式，包含跨表查询（用户信息、当前步骤），
 *       标记 @CQRSQueryService 注解以在架构测试中获得豁免。
 *       2 第 6 批：按已确认「现行生效的 R4 规则无豁免」，
 *       InstInfoMapper / SysUserMapper / InstStepMapper 全部切端口
 *       （InstInfoRepository / SysUserRepository / InstStepQueryRepository），
 *       Flowable 引擎调用改走 FlowableEngineGateway，本类不再出现任何
 *       infrastructure 依赖；注解保留仅作历史标记，不依赖它获取豁免。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含跨表查询（用户信息、当前步骤），不适合简单的Repository端口抽象")
public class ProcessInstanceQueryService {

    /** 单页条数上限，防止调用方传超大 pageSize */
    private static final int MAX_PAGE_SIZE = 500;

    /**
     * 分页下推时单次最多向前取的行数。
     * 超过这个值说明是深分页请求：与其把整表拉进 JVM，不如截断并返回不满一页的结果。
     */
    private static final int MAX_LOOK_AHEAD_ROWS = 5000;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final InstInfoRepository instInfoRepository;
    private final SysUserRepository sysUserRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final FlowableEngineGateway flowableEngineGateway;
    /** 20261203-chenweihua：监控分类过滤需要展开分类子树（fe_wf_category） */
    private final CategoryRepository categoryRepository;
    /** 20261203-chenweihua：分类过滤需要查分类下的流程定义 key（fe_wf_model.model_key） */
    private final ProcessDefinitionRepository processDefinitionRepository;

    /**
     * 分页查询流程实例
     * 
     * @param query 查询条件
     * @return 流程实例列表
     */
    public List<InstInfoVO> queryPage(ProcessInstanceQueryDTO query) {
        log.debug("分页查询流程实例: procKey={}, starter={}, status={}", 
                query.getProcKey(), query.getStarter(), query.getStatus());

        InstInfoQueryCriteria criteria = buildQueryCriteria(query);
        criteria.setOrderByStartimeDesc(true);
        criteria.setOffset((query.getPageNum() - 1) * query.getPageSize());
        criteria.setLimit(query.getPageSize());

        List<InstInfo> domainList = instInfoRepository.findByCriteria(criteria);

        List<InstInfoVO> voList = domainList.stream()
                .map(this::toInstInfoVO)
                .collect(Collectors.toList());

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
        InstInfoQueryCriteria criteria = buildQueryCriteria(query);
        return instInfoRepository.countByCriteria(criteria);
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
        
        InstInfoQueryCriteria criteria = new InstInfoQueryCriteria();
        criteria.setDelFlag(0);
        
        if (cateId != null && !cateId.isBlank()) {
            // 20261203-chenweihua：分类过滤不能直接当 proc_id 用——原实现 criteria.setProcId(cateId)
            // 用分类数字 ID（fe_wf_category.id，如 "1"）去等值匹配实例的 proc_id（流程定义 key，
            // 如 "model_xxx"），永远匹配不到，监控页选中任何分类都是空列表。
            // 正确链路：分类 ID → 展开子树 → 各分类下的流程定义 key 集合 → 按 proc_id IN 过滤
            List<String> categoryIds = expandCategorySubtree(cateId);
            LinkedHashSet<String> procKeys = new LinkedHashSet<>();
            for (String categoryId : categoryIds) {
                try {
                    List<ProcessDefinition> defs =
                            processDefinitionRepository.findByCategory(Long.valueOf(categoryId));
                    for (ProcessDefinition def : defs) {
                        if (def.getKey() != null && !def.getKey().isBlank()) {
                            procKeys.add(def.getKey());
                        }
                    }
                } catch (NumberFormatException e) {
                    log.warn("监控分类过滤：分类 ID 非数字，跳过: {}", categoryId);
                }
            }
            if (procKeys.isEmpty()) {
                // 分类下没有任何流程定义 → 直接返回空页，不再查实例表
                return emptyMonitorPage(pageNum, pageSize);
            }
            // 实例表 proc_id 是「key:版本:部署ID」形态，按「key:」前缀匹配（见 criteria 注释）
            criteria.setProcIdPrefixes(new ArrayList<>(procKeys));
        }
        if (name != null && !name.isBlank()) {
            criteria.setName(name);
        }
        if (sn != null && !sn.isBlank()) {
            criteria.setSn(sn);
        }
        if (status != null && !status.isBlank()) {
            try {
                criteria.setStatus(Integer.parseInt(status));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("状态参数格式错误");
            }
        }
        if (fromdate != null && !fromdate.isBlank()) {
            criteria.setStartimeFrom(fromdate + " 00:00:00");
        }
        if (todate != null && !todate.isBlank()) {
            criteria.setStartimeTo(todate + " 23:59:59");
        }
        criteria.setOrderByStartimeDesc(true);
        criteria.setOffset((pageNum - 1) * pageSize);
        criteria.setLimit(pageSize);

        List<InstInfo> records = instInfoRepository.findByCriteria(criteria);
        long total = instInfoRepository.countByCriteria(criteria);

        List<String> instIds = records.stream()
                .map(InstInfo::getInstId)
                .filter(Objects::nonNull)
                .toList();

        // 批量查询当前步骤和办理人
        Map<String, String> curhandlerMap = new HashMap<>();
        Map<String, String> curstepMap = new HashMap<>();
        if (!instIds.isEmpty()) {
            try {
                List<InstStepBrief> currentSteps =
                        instStepQueryRepository.findCurrentStepsByInstIds(instIds);
                for (InstStepBrief step : currentSteps) {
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
        List<Map<String, Object>> rows = records.stream().map(po -> {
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
        result.put("totalCount", total);
        result.put("total", total);
        result.put("pageNo", pageNum);
        result.put("pageNum", pageNum);
        result.put("page", pageNum);
        result.put("pageSize", pageSize);
        
        return result;
    }

    /**
     * 展开分类子树：返回自身与全部子孙分类的 ID（数字主键文本）。
     * <p>20261203-chenweihua：监控分类树是层级结构，选中父分类应包含子分类下的实例。
     * fe_wf_category.parent_id 存的是数字主键文本，按它逐层下钻。</p>
     */
    private List<String> expandCategorySubtree(String rootId) {
        List<Category> all = categoryRepository.findAllActive();
        if (all == null || all.isEmpty()) {
            return List.of(rootId);
        }
        // parentId → 直接子分类 ID 列表
        Map<String, List<String>> childrenMap = new HashMap<>();
        for (Category c : all) {
            String parentId = c.getParentId();
            if (parentId != null && !parentId.isBlank() && !"0".equals(parentId)) {
                childrenMap.computeIfAbsent(parentId, k -> new ArrayList<>())
                        .add(String.valueOf(c.getId()));
            }
        }
        List<String> result = new ArrayList<>();
        Deque<String> stack = new ArrayDeque<>();
        Set<String> visited = new HashSet<>();
        stack.push(rootId);
        while (!stack.isEmpty()) {
            String id = stack.pop();
            if (!visited.add(id)) {
                // 环路或重复入栈的防御，正常数据不会走到这里
                continue;
            }
            result.add(id);
            List<String> children = childrenMap.get(id);
            if (children != null) {
                stack.addAll(children);
            }
        }
        return result;
    }

    /**
     * 构建空分页结果（结构与 {@link #queryMonitorPage} 的返回一致）。
     * <p>20261203-chenweihua：分类下没有流程定义时直接返回空页，省一次实例表查询。</p>
     */
    private Map<String, Object> emptyMonitorPage(Integer pageNum, Integer pageSize) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", List.of());
        result.put("list", List.of());
        result.put("totalCount", 0L);
        result.put("total", 0L);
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

        InstInfoQueryCriteria criteria = new InstInfoQueryCriteria();

        if (dto.getProcId() != null && !dto.getProcId().isBlank()) {
            criteria.setProcId(dto.getProcId());
        }
        if (dto.getInstId() != null && !dto.getInstId().isBlank()) {
            criteria.setInstId(dto.getInstId());
        }
        if (dto.getStarter() != null && !dto.getStarter().isBlank()) {
            criteria.setStarter(dto.getStarter());
        }
        if (dto.getStatus() != null) {
            criteria.setStatus(dto.getStatus());
        }
        if (dto.getKeyword() != null && !dto.getKeyword().isBlank()) {
            criteria.setKeyword(dto.getKeyword());
        }

        criteria.setDeleteStatus(0);
        criteria.setOrderByStartimeDesc(true);
        criteria.setOffset((dto.getPageNum() - 1) * dto.getPageSize());
        criteria.setLimit(dto.getPageSize());

        List<InstInfo> list = instInfoRepository.findByCriteria(criteria);

        return list.stream()
                .map(this::toSelectorVO)
                .collect(Collectors.toList());
    }

    /**
     * 构建查询条件（原 buildQueryWrapper 的条件逐条平移为 InstInfoQueryCriteria）
     * 
     * @param query 查询条件
     * @return 查询条件对象
     */
    private InstInfoQueryCriteria buildQueryCriteria(ProcessInstanceQueryDTO query) {
        InstInfoQueryCriteria criteria = new InstInfoQueryCriteria();

        if (query.getInstId() != null && !query.getInstId().isBlank()) {
            criteria.setInstId(query.getInstId());
        }
        if (query.getProcKey() != null && !query.getProcKey().isBlank()) {
            criteria.setProcKey(query.getProcKey());
        }
        if (query.getCategoryId() != null && !query.getCategoryId().isBlank()) {
            criteria.setProcId(query.getCategoryId());
        }
        if (query.getName() != null && !query.getName().isBlank()) {
            criteria.setName(query.getName());
        }
        if (query.getSn() != null && !query.getSn().isBlank()) {
            criteria.setSn(query.getSn());
        }
        if (query.getStarter() != null && !query.getStarter().isBlank()) {
            criteria.setStarter(query.getStarter());
        }
        if (query.getStatus() != null) {
            criteria.setStatus(query.getStatus());
        }
        if (query.getUrgency() != null && !query.getUrgency().isBlank()) {
            criteria.setUrgency(query.getUrgency());
        }
        if (query.getBusinessKey() != null && !query.getBusinessKey().isBlank()) {
            criteria.setBusinessKey(query.getBusinessKey());
        }
        if (query.getBusinessType() != null && !query.getBusinessType().isBlank()) {
            criteria.setBusinessType(query.getBusinessType());
        }

        criteria.setDeleteStatus(0);
        return criteria;
    }

    /**
     * 领域模型转 VO（字段集与迁移前 PO→VO 的 MapStruct 自动映射逐字对齐）
     * 
     * @param info 流程实例领域模型
     * @return 流程实例 VO
     */
    private InstInfoVO toInstInfoVO(InstInfo info) {
        if (info == null) {
            return null;
        }
        InstInfoVO vo = new InstInfoVO();
        vo.setId(info.getId());
        vo.setInstId(info.getInstId());
        vo.setName(info.getName());
        vo.setSn(info.getSn());
        vo.setStartime(info.getStartime());
        vo.setStarter(info.getStarter());
        vo.setUrgency(info.getUrgency());
        vo.setNum(info.getNum());
        vo.setWorkNameExpression(info.getWorkNameExpression());
        vo.setStepFormInfo(info.getStepFormInfo());
        vo.setProcessName(info.getProcessName());
        vo.setStatus(info.getStatus());
        vo.setHoldUpStatus(info.getHoldUpStatus());
        vo.setTimeOutStatus(info.getTimeOutStatus());
        vo.setDeleteStatus(info.getDeleteStatus());
        vo.setExcelTotalAddress(info.getExcelTotalAddress());
        vo.setExcelMonthAddress(info.getExcelMonthAddress());
        vo.setProcId(info.getProcId());
        vo.setProcKey(info.getProcKey());
        vo.setModelid(info.getModelid());
        vo.setCurrentStepId(info.getCurrentStepId());
        vo.setCurrentStepName(info.getCurrentStepName());
        vo.setTaskid(info.getTaskid());
        vo.setStepid(info.getStepid());
        vo.setBusinessKey(info.getBusinessKey());
        vo.setBusinessType(info.getBusinessType());
        vo.setFormId(info.getFormId());
        vo.setFrmVer(info.getFrmVer());
        vo.setTenantId(info.getTenantId());
        vo.setCreateTime(info.getCreateTime());
        vo.setUpdateTime(info.getUpdateTime());
        vo.setDelFlag(info.getDelFlag());
        // userId / userName / deptName / curhandler 由后置填充（fillStarterInfo / fillCurrentHandler）设置
        return vo;
    }

    /**
     * 填充发起人信息（批量查询避免 N+1）
     * 开发时间：2026-09-05
     * 作者：chenweihua
     * 优化：使用批量查询接口 selectByUserIds 替代循环查询，彻底解决 N+1 问题
     * 2 第 6 批：SysUserMapper.selectByUserIds 直连改走 SysUserRepository 端口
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
        
        Map<String, SysUser> userMap = new HashMap<>();
        try {
            // 彻底优化：使用批量查询接口替代循环查询
            List<String> userIdList = new ArrayList<>(starterSet);
            List<SysUser> users = sysUserRepository.findByUserIds(userIdList);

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
            SysUser user = userMap.get(starter);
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
     * 2 第 6 批：InstStepMapper.selectCurrentStepsByInstIds 直连改走
     * InstStepQueryRepository 端口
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
            List<InstStepBrief> steps = instStepQueryRepository.findCurrentStepsByInstIds(instIds);
            if (steps != null) {
                for (InstStepBrief step : steps) {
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
     * @param po 流程实例领域模型
     * @return 选择器 VO
     */
    private ProcessInstanceSelectorVO toSelectorVO(InstInfo po) {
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
    public List<MyRelatedInstanceVO> getMyRelateInstList(
            String userId, String keyword, String relateType, int pageNum, int pageSize) {
        log.info("获取我的相关实例: userId={}, keyword={}, relateType={}, pageNum={}, pageSize={}",
                userId, keyword, relateType, pageNum, pageSize);

        // 原实现对 pageNum/pageSize 不做兜底：pageNum=0 会让 start 为负，subList 直接抛异常
        int safePageNum = Math.max(pageNum, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        int start = (safePageNum - 1) * safePageSize;

        // 把分页下推到数据库，不再全量加载后内存 subList。
        // 原来一个发起过 5000 条流程的用户查第 1 页（20 条），会把 5000 条完整实体（含表单 JSON 等大字段）
        // 全部拉进堆内存再丢弃 4980 条，单次请求就可能吃掉几百 MB。
        // 做法：每一路都按同一个排序键（startime desc）在 DB 侧各取前 fetchSize 条，合并后再裁剪。
        // 为什么这样是对的：全局前 N 条中的任一元素，必然位于它所属那一路的前 N 条之内，
        // 因此两路各取前 N 条再合并排序，得到的就是正确的全局前 N 条。
        int fetchSize = Math.min(start + safePageSize, MAX_LOOK_AHEAD_ROWS);
        if (fetchSize < start + safePageSize) {
            // 超过上限说明是深分页请求：这里宁可返回不满一页，也不把整表拉进 JVM
            log.warn("我的相关实例查询深度过大，已截断取数: userId={}, start={}, fetchSize={}",
                    userId, start, fetchSize);
        }

        List<InstInfo> instances = new ArrayList<>();

        boolean includeLaunch = relateType == null || relateType.isBlank() || "launch".equalsIgnoreCase(relateType);
        boolean includeHandle = relateType == null || relateType.isBlank() || "handle".equalsIgnoreCase(relateType);

        // 根据关联类型查询
        if (includeLaunch) {
            // 我发起的：过滤与排序全部下推到 SQL
            InstInfoQueryCriteria criteria = new InstInfoQueryCriteria();
            criteria.setStarter(userId);
            criteria.setDeleteStatus(0);
            if (keyword != null && !keyword.isBlank()) {
                criteria.setKeyword(keyword);
            }
            criteria.setOrderByStartimeDesc(true);
            criteria.setOffset(0);
            criteria.setLimit(fetchSize);
            instances.addAll(instInfoRepository.findByCriteria(criteria));
        }

        if (includeHandle) {
            // 我办理的（需要查询Flowable任务）
            try {
                List<String> handledInstIds = flowableEngineGateway.getHandledInstanceIds(userId);
                if (handledInstIds != null && !handledInstIds.isEmpty()) {
                    InstInfoQueryCriteria criteria = new InstInfoQueryCriteria();
                    criteria.setInstIds(handledInstIds);
                    criteria.setDeleteStatus(0);
                    // 关键字过滤下推到 SQL（等价替换原来的 Java 侧 name/sn contains 判断）
                    if (keyword != null && !keyword.isBlank()) {
                        criteria.setKeyword(keyword);
                    }
                    criteria.setOrderByStartimeDesc(true);
                    criteria.setOffset(0);
                    criteria.setLimit(fetchSize);
                    List<InstInfo> handledInstances = instInfoRepository.findByCriteria(criteria);

                    // 使用 Set 来去重，避免领域对象 equals 方法未正确实现的问题
                    Set<String> existingInstIds = instances.stream()
                            .map(InstInfo::getInstId)
                            .filter(Objects::nonNull)
                            .collect(Collectors.toSet());

                    for (InstInfo po : handledInstances) {
                        if (po.getInstId() != null && !existingInstIds.contains(po.getInstId())) {
                            instances.add(po);
                            existingInstIds.add(po.getInstId());
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("获取办理实例失败: userId={}", userId, e);
            }
        }

        // 两路合并后必须重新按同一排序键排序，否则分页错乱（原来根本没有排序，直接对拼接结果切片）
        instances.sort(Comparator.comparing(
                InstInfo::getStartime,
                Comparator.nullsLast(Comparator.reverseOrder())));

        if (start >= instances.size()) {
            return List.of();
        }
        int end = Math.min(start + safePageSize, instances.size());
        List<InstInfo> pagedList = instances.subList(start, end);

        return pagedList.stream()
                .map(po -> new MyRelatedInstanceVO(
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
     * @param po 流程实例领域模型
     * @param userId 用户ID
     * @return 关联类型
     */
    private String determineRelateType(InstInfo po, String userId) {
        if (po.getStarter() != null && userId.equals(po.getStarter())) {
            return "launch";
        }
        // 后续可通过查询任务历史判断是handle还是cc
        return "handle";
    }
}
