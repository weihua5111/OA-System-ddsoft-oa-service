package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.AuthorityMatrixDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessAuthorityDTO;
import org.flowengine.workflow.domain.model.definition.ProcessAuthority;
import org.flowengine.workflow.domain.repository.ProcessAuthorityRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.service.WorkflowErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 流程权限服务 - 对应 flowsvc 的 ProcessAuthorityController
 * 
 * 对齐说明：
 * 1. 权限类型映射：1-发起权限(start), 2-查看权限(view), 3-删除权限(delete), 4-超级管理员(super)
 * 2. 保存逻辑：先删除指定类型的所有权限，再逐个检查去重后插入（对齐jiusyssaveProcessUserAuthority）
 * 3. 去重检查：插入前检查是否已存在相同的flowId+userId+authorityType或flowId+deptId+authorityType
 * 4. 事务处理：所有写操作使用@Transactional确保数据一致性
 * 5. 异常处理：使用FormDesignResponseInfoUtils统一错误码体系
 * 
 * @author 陈伟华
 * @date 2026-05-22
 */
@Service
@RequiredArgsConstructor
public class ProcessAuthorityService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessAuthorityService.class);

    private final ProcessAuthorityRepository processAuthorityRepository;

    /**
     * 获取流程的所有权限
     */
    public List<ProcessAuthorityDTO> getAuthorityByFlowId(String flowId) {
        log.info("获取流程权限: flowId={}", flowId);
        List<ProcessAuthority> list = processAuthorityRepository.findByFlowId(flowId);
        return list.stream().map(this::convertToDTO).toList();
    }

    /**
     * 根据权限类型获取流程权限
     */
    public List<ProcessAuthorityDTO> getAuthorityByType(String flowId, Integer authorityType) {
        log.info("获取流程权限: flowId={}, type={}", flowId, authorityType);
        List<ProcessAuthority> list = processAuthorityRepository.findByFlowIdAndType(flowId, authorityType);
        return list.stream().map(this::convertToDTO).toList();
    }

    /**
     * 一次性查询当前 Tab 下的人员/部门/岗位/角色权限（四类分别过滤，不互相污染）
     */
    public AuthorityMatrixDTO getAuthorityMatrix(String flowId, Integer authorityType) {
        log.info("查询权限矩阵: flowId={}, type={}", flowId, authorityType);
        List<ProcessAuthority> userAuthorities = processAuthorityRepository.findUserByFlowIdAndType(flowId, authorityType);
        List<ProcessAuthority> deptAuthorities = processAuthorityRepository.findDeptByFlowIdAndType(flowId, authorityType);
        List<ProcessAuthority> postAuthorities = processAuthorityRepository.findPostByFlowIdAndType(flowId, authorityType);
        List<ProcessAuthority> roleAuthorities = processAuthorityRepository.findRoleByFlowIdAndType(flowId, authorityType);

        AuthorityMatrixDTO matrix = new AuthorityMatrixDTO();
        matrix.setUserList(userAuthorities.stream().map(this::convertToDTO).toList());
        matrix.setDeptList(deptAuthorities.stream().map(this::convertToDTO).toList());
        matrix.setPostList(postAuthorities.stream().map(this::convertToDTO).toList());
        matrix.setRoleList(roleAuthorities.stream().map(this::convertToDTO).toList());
        return matrix;
    }

    /**
     * 保存流程权限（细粒度删：只删本次提交涉及的类别，保留其他类别）
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveAuthority(String flowId, List<ProcessAuthorityDTO> authorities) {
        log.info("保存流程权限: flowId={}, count={}", flowId, authorities == null ? 0 : authorities.size());
        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }
        if (authorities == null || authorities.isEmpty()) {
            return;
        }
        // 按 authorityType 分组（按 Tab 分组）
        Map<Integer, List<ProcessAuthorityDTO>> byType = authorities.stream()
                .collect(Collectors.groupingBy(
                        r -> r.getAuthorityType() == null ? 0 : r.getAuthorityType()));
        for (Map.Entry<Integer, List<ProcessAuthorityDTO>> entry : byType.entrySet()) {
            Integer authType = entry.getKey();
            List<ProcessAuthorityDTO> typeRules = entry.getValue();
            // 细粒度删除：只删本次提交涉及的类别（用户/部门/岗位/角色），保留其他类别
            boolean hasUser = typeRules.stream().anyMatch(r -> r.getUserId() != null && !r.getUserId().isBlank());
            boolean hasDept = typeRules.stream().anyMatch(r -> r.getDeptId() != null && !r.getDeptId().isBlank());
            boolean hasPost = typeRules.stream().anyMatch(r -> r.getPostId() != null && !r.getPostId().isBlank());
            boolean hasRole = typeRules.stream().anyMatch(r -> r.getRoleId() != null && !r.getRoleId().isBlank());
            if (hasUser) processAuthorityRepository.deleteUserByFlowIdAndType(flowId, authType);
            if (hasDept) processAuthorityRepository.deleteDeptByFlowIdAndType(flowId, authType);
            if (hasPost) processAuthorityRepository.deletePostByFlowIdAndType(flowId, authType);
            if (hasRole) processAuthorityRepository.deleteRoleByFlowIdAndType(flowId, authType);
            // 插入新数据（toDomain 已预生成 id，避免 MyBatis Plus IdentifierGenerator 在批量插入时为 null）
            List<ProcessAuthority> authorityList = typeRules.stream()
                    .map(dto -> toDomain(flowId, dto))
                    .toList();
            if (!authorityList.isEmpty()) {
                processAuthorityRepository.batchInsert(authorityList);
            }
        }
        log.info("流程权限保存成功: flowId={}", flowId);
    }

    /**
     * 按类型保存流程权限（只删该类型，避免跨 Tab 覆盖）
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveAuthority(String flowId, Integer authorityType, List<ProcessAuthorityDTO> authorities) {
        log.info("按类型保存流程权限: flowId={}, authorityType={}, count={}", flowId, authorityType, authorities == null ? 0 : authorities.size());
        if (authorities == null || authorities.isEmpty()) {
            return;
        }
        List<ProcessAuthority> authorityList = authorities.stream()
                .map(dto -> toDomain(flowId, dto))
                .toList();
        if (!authorityList.isEmpty()) {
            // toDomain 已预生成 id，避免 MyBatis Plus IdentifierGenerator 在批量插入时为 null
            processAuthorityRepository.batchInsert(authorityList);
        }
        log.info("按类型保存流程权限成功: flowId={}, authorityType={}", flowId, authorityType);
    }

    /**
     * 按类型删除流程权限（粗暴删法，会把人员/部门/岗位/角色全清掉）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByFlowIdAndType(String flowId, Integer authorityType) {
        log.info("按类型删除流程权限: flowId={}, authorityType={}", flowId, authorityType);
        processAuthorityRepository.deleteByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 按类型细粒度删除：只删人员（user_id 非空）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteUserByFlowIdAndType(String flowId, Integer authorityType) {
        log.info("细粒度删除人员权限: flowId={}, authorityType={}", flowId, authorityType);
        processAuthorityRepository.deleteUserByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 按类型细粒度删除：只删部门（dept_id 非空）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteDeptByFlowIdAndType(String flowId, Integer authorityType) {
        log.info("细粒度删除部门权限: flowId={}, authorityType={}", flowId, authorityType);
        processAuthorityRepository.deleteDeptByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 按类型细粒度删除：只删岗位（post_id 非空）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deletePostByFlowIdAndType(String flowId, Integer authorityType) {
        log.info("细粒度删除岗位权限: flowId={}, authorityType={}", flowId, authorityType);
        processAuthorityRepository.deletePostByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 按类型细粒度删除：只删角色（role_id 非空）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoleByFlowIdAndType(String flowId, Integer authorityType) {
        log.info("细粒度删除角色权限: flowId={}, authorityType={}", flowId, authorityType);
        processAuthorityRepository.deleteRoleByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 保存用户权限（对齐jiusyssaveProcessUserAuthority）
     * 逻辑步骤：
     * 1. 参数校验：flowId不能为空
     * 2. 删除该流程该类型的所有用户权限
     * 3. 逐个插入新权限，插入前检查去重
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveProcessUserAuthority(String flowId, Integer authorityType, List<Map<String, String>> dataList) {
        log.info("【权限保存-service.saveProcessUserAuthority】开始执行, flowId={}, authorityType={}, dataList size={}",
                flowId, authorityType, dataList == null ? 0 : dataList.size());

        if (flowId == null || flowId.isBlank()) {
            log.warn("【权限保存-service.saveProcessUserAuthority】flowId 为空, 抛异常");
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        log.info("【权限保存-service.saveProcessUserAuthority】步骤1: 删除该 flowId+authorityType 的旧 user 数据");
        int deletedRows = processAuthorityRepository.deleteUserByFlowIdAndType(flowId, authorityType);
        log.info("【权限保存-service.saveProcessUserAuthority】步骤1 结果: 删除了 {} 行", deletedRows);

        if (dataList == null || dataList.isEmpty()) {
            log.info("【权限保存-service.saveProcessUserAuthority】dataList 为空, 直接返回");
            return;
        }

        // 旧数据删除后一次取回存量主键，替代循环内逐条 COUNT（原本 N 次查询）。
        // 循环里新插入的主键要回写集合：事务内的新记录在 COUNT 版本里能被下一次迭代查到，
        // 要保证「dataList 内的重复项只插一条」这一行为不变。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        Set<String> existedIds = toIdSet(processAuthorityRepository.findUserIdsByFlowIdAndType(flowId, authorityType));

        int insertedCount = 0;
        for (Map<String, String> map : dataList) {
            String userId = map.get("id");
            String userName = map.get("name");
            String userLoginName = map.get("loginName");
            log.info("【权限保存-service.saveProcessUserAuthority】步骤2: 处理 userId={}, userName={}, loginName={}", userId, userName, userLoginName);

            if (!existedIds.contains(userId)) {
                ProcessAuthority authority = new ProcessAuthority();
                authority.setAuthorityId(UUID.randomUUID().toString());
                authority.setFlowId(flowId);
                authority.setAuthorityType(authorityType);
                authority.setUserId(userId);
                authority.setUserName(userName);
                authority.setUserLoginName(userLoginName);
                authority.setCreateTime(LocalDateTime.now());
                authority.setDelFlag(0);
                int inserted = processAuthorityRepository.insert(authority);
                log.info("【权限保存-service.saveProcessUserAuthority】步骤3: insert 结果 rows={}, generated flowId={}, authorityId={}",
                        inserted, authority.getFlowId(), authority.getAuthorityId());
                insertedCount += inserted;
                addToSetIfNotNull(existedIds, userId);
            } else {
                log.info("【权限保存-service.saveProcessUserAuthority】步骤3: 已存在, 跳过 insert");
            }
        }

        log.info("【权限保存-service.saveProcessUserAuthority】完成: 共插入 {} 条", insertedCount);
        log.info("【权限保存-service.saveProcessUserAuthority】完成: flowId={}, authorityType={}", flowId, authorityType);
    }

    /**
     * 删除用户权限（对齐jiusysdeleteProcessUserAuthority）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteProcessUserAuthority(String flowId, String userId, Integer authorityType) {
        log.info("删除用户权限: flowId={}, userId={}, authorityType={}", flowId, userId, authorityType);
        
        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        processAuthorityRepository.deleteByFlowIdAndUserIdAndType(flowId, userId, authorityType);
    }

    /**
     * 删除所有用户权限（对齐jiusysdeleteAllProcessUserAuthority）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAllProcessUserAuthority(String flowId, Integer authorityType) {
        log.info("删除所有用户权限: flowId={}, authorityType={}", flowId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        processAuthorityRepository.deleteUserByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 查询用户权限列表（对齐jiusysfindProcessUserAuthorityList）
     */
    public List<ProcessAuthorityDTO> findProcessUserAuthorityList(String flowId, Integer authorityType) {
        log.info("【权限查询-service.findProcessUserAuthorityList】开始执行, flowId={}, authorityType={}", flowId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            log.warn("【权限查询-service.findProcessUserAuthorityList】flowId 为空, 抛异常");
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        List<ProcessAuthority> list = processAuthorityRepository.findUserByFlowIdAndType(flowId, authorityType);
        log.info("【权限查询-service.findProcessUserAuthorityList】仓储返回 {} 条, flowId={}, authorityType={}",
                list == null ? 0 : list.size(), flowId, authorityType);

        if (list != null && !list.isEmpty()) {
            for (int i = 0; i < Math.min(list.size(), 5); i++) {
                ProcessAuthority authority = list.get(i);
                log.info("【权限查询-service.findProcessUserAuthorityList】记录[{}]: id={}, authorityId={}, flowId={}, userId={}, userName={}, delFlag={}",
                        i, authority.getId(), authority.getAuthorityId(), authority.getFlowId(), authority.getUserId(), authority.getUserName(), authority.getDelFlag());
            }
        } else {
            log.warn("【权限查询-service.findProcessUserAuthorityList】记录列表为空！flowId={}, authorityType={} - 数据库里查不到数据",
                    flowId, authorityType);
        }

        return list.stream().map(this::convertToDTO).toList();
    }

    /**
     * 保存部门权限（对齐jiusyssaveProcessDeptAuthority）
     * 逻辑步骤：
     * 1. 参数校验：flowId不能为空
     * 2. 删除该流程该类型的所有部门权限
     * 3. 逐个插入新权限，插入前检查去重
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveProcessDeptAuthority(String flowId, Integer authorityType, List<Map<String, String>> dataList) {
        log.info("保存部门权限: flowId={}, authorityType={}, count={}", flowId, authorityType, dataList != null ? dataList.size() : 0);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        processAuthorityRepository.deleteDeptByFlowIdAndType(flowId, authorityType);

        if (dataList == null || dataList.isEmpty()) {
            return;
        }

        // 同批量判重：删完旧数据后一次取回存量部门，避免循环内逐条 COUNT。详见 saveProcessUserAuthority 的说明。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        Set<String> existedIds = toIdSet(processAuthorityRepository.findDeptIdsByFlowIdAndType(flowId, authorityType));

        for (Map<String, String> map : dataList) {
            String deptId = map.get("id");
            String deptName = map.get("name");

            if (!existedIds.contains(deptId)) {
                ProcessAuthority authority = new ProcessAuthority();
                authority.setAuthorityId(UUID.randomUUID().toString());
                authority.setFlowId(flowId);
                authority.setAuthorityType(authorityType);
                authority.setDeptId(deptId);
                authority.setDeptName(deptName);
                authority.setCreateTime(LocalDateTime.now());
                authority.setDelFlag(0);
                processAuthorityRepository.insert(authority);
                addToSetIfNotNull(existedIds, deptId);
            }
        }

        log.info("部门权限保存成功: flowId={}, authorityType={}", flowId, authorityType);
    }

    /**
     * 删除部门权限（对齐jiusysdeleteProcessDeptAuthority）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteProcessDeptAuthority(String flowId, String deptId, Integer authorityType) {
        log.info("删除部门权限: flowId={}, deptId={}, authorityType={}", flowId, deptId, authorityType);
        
        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        processAuthorityRepository.deleteByFlowIdAndDeptIdAndType(flowId, deptId, authorityType);
    }

    /**
     * 删除所有部门权限（对齐jiusysdeleteAllProcessDeptAuthority）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAllProcessDeptAuthority(String flowId, Integer authorityType) {
        log.info("删除所有部门权限: flowId={}, authorityType={}", flowId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        processAuthorityRepository.deleteDeptByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 查询部门权限列表（对齐jiusysfindProcessDeptAuthorityList）
     */
    public List<ProcessAuthorityDTO> findProcessDeptAuthorityList(String flowId, Integer authorityType) {
        log.info("【权限查询-service.findProcessDeptAuthorityList】flowId={}, authorityType={}", flowId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        List<ProcessAuthority> list = processAuthorityRepository.findDeptByFlowIdAndType(flowId, authorityType);
        log.info("【权限查询-service.findProcessDeptAuthorityList】仓储返回 {} 条", list == null ? 0 : list.size());
        return list.stream().map(this::convertToDTO).toList();
    }

    // ==================== 岗位权限 ====================

    /**
     * 保存岗位权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveProcessPostAuthority(String flowId, Integer authorityType, List<Map<String, String>> dataList) {
        log.info("保存岗位权限: flowId={}, authorityType={}, count={}", flowId, authorityType, dataList != null ? dataList.size() : 0);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        processAuthorityRepository.deletePostByFlowIdAndType(flowId, authorityType);

        if (dataList == null || dataList.isEmpty()) {
            return;
        }

        // 同批量判重：删完旧数据后一次取回存量岗位，避免循环内逐条 COUNT。详见 saveProcessUserAuthority 的说明。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        Set<String> existedIds = toIdSet(processAuthorityRepository.findPostIdsByFlowIdAndType(flowId, authorityType));

        for (Map<String, String> map : dataList) {
            String postId = map.get("id");
            String postName = map.get("name");

            if (!existedIds.contains(postId)) {
                ProcessAuthority authority = new ProcessAuthority();
                authority.setAuthorityId(UUID.randomUUID().toString());
                authority.setFlowId(flowId);
                authority.setAuthorityType(authorityType);
                authority.setPostId(postId);
                authority.setPostName(postName);
                authority.setCreateTime(LocalDateTime.now());
                authority.setDelFlag(0);
                processAuthorityRepository.insert(authority);
                addToSetIfNotNull(existedIds, postId);
            }
        }

        log.info("岗位权限保存成功: flowId={}, authorityType={}", flowId, authorityType);
    }

    /**
     * 删除岗位权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteProcessPostAuthority(String flowId, String postId, Integer authorityType) {
        log.info("删除岗位权限: flowId={}, postId={}, authorityType={}", flowId, postId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        processAuthorityRepository.deleteByFlowIdAndPostIdAndType(flowId, postId, authorityType);
    }

    /**
     * 删除所有岗位权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAllProcessPostAuthority(String flowId, Integer authorityType) {
        log.info("删除所有岗位权限: flowId={}, authorityType={}", flowId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        processAuthorityRepository.deletePostByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 查询岗位权限列表
     */
    public List<ProcessAuthorityDTO> findProcessPostAuthorityList(String flowId, Integer authorityType) {
        log.info("【权限查询-service.findProcessPostAuthorityList】flowId={}, authorityType={}", flowId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        List<ProcessAuthority> list = processAuthorityRepository.findPostByFlowIdAndType(flowId, authorityType);
        log.info("【权限查询-service.findProcessPostAuthorityList】仓储返回 {} 条", list == null ? 0 : list.size());
        return list.stream().map(this::convertToDTO).toList();
    }

    // ==================== 角色权限 ====================

    /**
     * 保存角色权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveProcessRoleAuthority(String flowId, Integer authorityType, List<Map<String, String>> dataList) {
        log.info("保存角色权限: flowId={}, authorityType={}, count={}", flowId, authorityType, dataList != null ? dataList.size() : 0);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        processAuthorityRepository.deleteRoleByFlowIdAndType(flowId, authorityType);

        if (dataList == null || dataList.isEmpty()) {
            return;
        }

        // 同批量判重：删完旧数据后一次取回存量角色，避免循环内逐条 COUNT。详见 saveProcessUserAuthority 的说明。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        Set<String> existedIds = toIdSet(processAuthorityRepository.findRoleIdsByFlowIdAndType(flowId, authorityType));

        for (Map<String, String> map : dataList) {
            String roleId = map.get("id");
            String roleName = map.get("name");

            if (!existedIds.contains(roleId)) {
                ProcessAuthority authority = new ProcessAuthority();
                authority.setAuthorityId(UUID.randomUUID().toString());
                authority.setFlowId(flowId);
                authority.setAuthorityType(authorityType);
                authority.setRoleId(roleId);
                authority.setRoleName(roleName);
                authority.setCreateTime(LocalDateTime.now());
                authority.setDelFlag(0);
                processAuthorityRepository.insert(authority);
                addToSetIfNotNull(existedIds, roleId);
            }
        }

        log.info("角色权限保存成功: flowId={}, authorityType={}", flowId, authorityType);
    }

    /**
     * 删除角色权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteProcessRoleAuthority(String flowId, String roleId, Integer authorityType) {
        log.info("删除角色权限: flowId={}, roleId={}, authorityType={}", flowId, roleId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        processAuthorityRepository.deleteByFlowIdAndRoleIdAndType(flowId, roleId, authorityType);
    }

    /**
     * 删除所有角色权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAllProcessRoleAuthority(String flowId, Integer authorityType) {
        log.info("删除所有角色权限: flowId={}, authorityType={}", flowId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        processAuthorityRepository.deleteRoleByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 查询角色权限列表
     */
    public List<ProcessAuthorityDTO> findProcessRoleAuthorityList(String flowId, Integer authorityType) {
        log.info("【权限查询-service.findProcessRoleAuthorityList】flowId={}, authorityType={}", flowId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        List<ProcessAuthority> list = processAuthorityRepository.findRoleByFlowIdAndType(flowId, authorityType);
        log.info("【权限查询-service.findProcessRoleAuthorityList】仓储返回 {} 条", list == null ? 0 : list.size());
        return list.stream().map(this::convertToDTO).toList();
    }

    /**
     * 验证权限（对齐jiusysgetProcessAuthority）
     */
    public List<Map<String, Long>> getProcessAuthority(String flowId, String loginName, String deptId, Integer authorityType) {
        return processAuthorityRepository.countAuthorityByLoginNameAndDeptId(flowId, loginName, deptId, authorityType);
    }

    /**
     * 验证超级管理员权限（对齐jiusysgetProcessAdminAuthority）
     */
    public List<Map<String, Long>> getProcessAdminAuthority(String flowId, String loginName, String deptId) {
        return processAuthorityRepository.countAdminAuthorityByLoginNameAndDeptId(flowId, loginName, deptId);
    }

    private ProcessAuthority toDomain(String flowId, ProcessAuthorityDTO dto) {
        ProcessAuthority authority = new ProcessAuthority();
        authority.setAuthorityId(dto.getAuthorityId() != null && !dto.getAuthorityId().isBlank() ? dto.getAuthorityId() : UUID.randomUUID().toString());
        authority.setFlowId(flowId);
        authority.setStepId(dto.getStepId());
        authority.setAuthorityType(dto.getAuthorityType());
        authority.setUserId(dto.getUserId());
        authority.setUserName(dto.getUserName());
        authority.setUserLoginName(dto.getUserLoginName());
        authority.setDeptId(dto.getDeptId());
        authority.setDeptName(dto.getDeptName());
        authority.setPostId(dto.getPostId());
        authority.setPostName(dto.getPostName());
        authority.setRoleId(dto.getRoleId());
        authority.setRoleName(dto.getRoleName());
        authority.setExpression(dto.getExpression());
        authority.setCreateTime(LocalDateTime.now());
        authority.setDelFlag(0);
        return authority;
    }

    /**
     * 删除权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAuthority(String authorityId) {
        log.info("删除权限: authorityId={}", authorityId);
        processAuthorityRepository.deleteByAuthorityId(authorityId);
    }

    /**
     * 批量删除权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchDeleteAuthority(List<String> authorityIds) {
        if (authorityIds == null || authorityIds.size() > 1000) {
            throw new WorkflowBusinessException("批量删除权限数量超限");
        }
        log.info("批量删除权限: count={}", authorityIds.size());
        for (String authorityId : authorityIds) {
            processAuthorityRepository.deleteByAuthorityId(authorityId);
        }
    }

    /**
     * 删除指定流程的所有用户权限
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteAllProcessUserAuthority(String flowId) {
        log.info("删除流程所有用户权限: flowId={}", flowId);
        return processAuthorityRepository.deleteByFlowIdAndUserNotNull(flowId);
    }

    /**
     * 删除指定流程的所有部门权限
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteAllProcessDeptAuthority(String flowId) {
        log.info("删除流程所有部门权限: flowId={}", flowId);
        return processAuthorityRepository.deleteByFlowIdAndDeptNotNull(flowId);
    }

    /**
     * 检查用户是否有发起权限
     */
    public boolean hasStartAuthority(String flowId, String userId) {
        List<ProcessAuthority> list = processAuthorityRepository.findByFlowIdAndType(flowId, 1);
        return list.stream().anyMatch(p -> userId.equals(p.getUserId()));
    }

    /**
     * 检查用户是否有办理权限
     */
    public boolean hasHandleAuthority(String stepId, String userId) {
        // authority_type=2 表示办理权限，按 stepId + type 精确过滤
        List<ProcessAuthority> list = processAuthorityRepository.findByStepIdAndType(stepId, 2);
        return list.stream().anyMatch(p -> userId.equals(p.getUserId()));
    }

    private ProcessAuthorityDTO convertToDTO(ProcessAuthority authority) {
        if (authority == null) return null;
        ProcessAuthorityDTO dto = new ProcessAuthorityDTO();
        dto.setAuthorityId(authority.getAuthorityId());
        dto.setFlowId(authority.getFlowId());
        dto.setStepId(authority.getStepId());
        dto.setAuthorityType(authority.getAuthorityType());
        dto.setUserId(authority.getUserId());
        dto.setUserName(authority.getUserName());
        dto.setDeptId(authority.getDeptId());
        dto.setDeptName(authority.getDeptName());
        dto.setPostId(authority.getPostId());
        dto.setPostName(authority.getPostName());
        dto.setRoleId(authority.getRoleId());
        dto.setRoleName(authority.getRoleName());
        dto.setExpression(authority.getExpression());
        return dto;
    }

    /**
     * 把批量查回的业务主键转成内存判重集合。
     *
     * @param rows 仓储查回的主键，理论上不为 null，这里兜一层避免个别场景返回 null 时 NPE
     * @return 可直接 contains 的集合
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private Set<String> toIdSet(List<String> rows) {
        return rows == null ? new HashSet<>() : new HashSet<>(rows);
    }

    /**
     * 插入成功后回写判重集合。
     * 空主键不入集合：原逻辑里 COUNT 的条件是「字段 = #{id}」，id 为 NULL 时恒不匹配，
     * 重复空值会被继续插入，改写后必须保留这一行为。
     *
     * @param existed 判重集合
     * @param id      刚插入的业务主键
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private void addToSetIfNotNull(Set<String> existed, String id) {
        if (id != null) {
            existed.add(id);
        }
    }
}
