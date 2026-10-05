package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.mybatis.utils.IdGeneratorUtil;
import org.flowengine.workflow.application.workflow.dto.AuthorityMatrixDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessAuthorityDTO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessAuthorityMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessAuthorityPO;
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

    private final ProcessAuthorityMapper processAuthorityMapper;

    /**
     * 获取流程的所有权限
     */
    public List<ProcessAuthorityDTO> getAuthorityByFlowId(String flowId) {
        log.info("获取流程权限: flowId={}", flowId);
        List<ProcessAuthorityPO> list = processAuthorityMapper.selectByFlowId(flowId);
        return list.stream().map(this::convertToDTO).toList();
    }

    /**
     * 根据权限类型获取流程权限
     */
    public List<ProcessAuthorityDTO> getAuthorityByType(String flowId, Integer authorityType) {
        log.info("获取流程权限: flowId={}, type={}", flowId, authorityType);
        List<ProcessAuthorityPO> list = processAuthorityMapper.selectByFlowIdAndType(flowId, authorityType);
        return list.stream().map(this::convertToDTO).toList();
    }

    /**
     * 一次性查询当前 Tab 下的人员/部门/岗位/角色权限（四类分别过滤，不互相污染）
     */
    public AuthorityMatrixDTO getAuthorityMatrix(String flowId, Integer authorityType) {
        log.info("查询权限矩阵: flowId={}, type={}", flowId, authorityType);
        List<ProcessAuthorityPO> userPO = processAuthorityMapper.selectUserByFlowIdAndType(flowId, authorityType);
        List<ProcessAuthorityPO> deptPO = processAuthorityMapper.selectDeptByFlowIdAndType(flowId, authorityType);
        List<ProcessAuthorityPO> postPO = processAuthorityMapper.selectPostByFlowIdAndType(flowId, authorityType);
        List<ProcessAuthorityPO> rolePO = processAuthorityMapper.selectRoleByFlowIdAndType(flowId, authorityType);

        AuthorityMatrixDTO matrix = new AuthorityMatrixDTO();
        matrix.setUserList(userPO.stream().map(this::convertToDTO).toList());
        matrix.setDeptList(deptPO.stream().map(this::convertToDTO).toList());
        matrix.setPostList(postPO.stream().map(this::convertToDTO).toList());
        matrix.setRoleList(rolePO.stream().map(this::convertToDTO).toList());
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
            if (hasUser) processAuthorityMapper.deleteUserByFlowIdAndType(flowId, authType);
            if (hasDept) processAuthorityMapper.deleteDeptByFlowIdAndType(flowId, authType);
            if (hasPost) processAuthorityMapper.deletePostByFlowIdAndType(flowId, authType);
            if (hasRole) processAuthorityMapper.deleteRoleByFlowIdAndType(flowId, authType);
            // 插入新数据（toPO 已预生成 id，避免 MyBatis Plus IdentifierGenerator 在批量插入时为 null）
            List<ProcessAuthorityPO> poList = typeRules.stream()
                    .map(dto -> toPO(flowId, dto))
                    .toList();
            if (!poList.isEmpty()) {
                processAuthorityMapper.batchInsert(poList);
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
        List<ProcessAuthorityPO> poList = authorities.stream()
                .map(dto -> toPO(flowId, dto))
                .toList();
        if (!poList.isEmpty()) {
            // toPO 已预生成 id，避免 MyBatis Plus IdentifierGenerator 在批量插入时为 null
            processAuthorityMapper.batchInsert(poList);
        }
        log.info("按类型保存流程权限成功: flowId={}, authorityType={}", flowId, authorityType);
    }

    /**
     * 按类型删除流程权限（粗暴删法，会把人员/部门/岗位/角色全清掉）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByFlowIdAndType(String flowId, Integer authorityType) {
        log.info("按类型删除流程权限: flowId={}, authorityType={}", flowId, authorityType);
        processAuthorityMapper.deleteByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 按类型细粒度删除：只删人员（user_id 非空）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteUserByFlowIdAndType(String flowId, Integer authorityType) {
        log.info("细粒度删除人员权限: flowId={}, authorityType={}", flowId, authorityType);
        processAuthorityMapper.deleteUserByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 按类型细粒度删除：只删部门（dept_id 非空）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteDeptByFlowIdAndType(String flowId, Integer authorityType) {
        log.info("细粒度删除部门权限: flowId={}, authorityType={}", flowId, authorityType);
        processAuthorityMapper.deleteDeptByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 按类型细粒度删除：只删岗位（post_id 非空）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deletePostByFlowIdAndType(String flowId, Integer authorityType) {
        log.info("细粒度删除岗位权限: flowId={}, authorityType={}", flowId, authorityType);
        processAuthorityMapper.deletePostByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 按类型细粒度删除：只删角色（role_id 非空）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoleByFlowIdAndType(String flowId, Integer authorityType) {
        log.info("细粒度删除角色权限: flowId={}, authorityType={}", flowId, authorityType);
        processAuthorityMapper.deleteRoleByFlowIdAndType(flowId, authorityType);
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
        int deletedRows = processAuthorityMapper.deleteUserByFlowIdAndType(flowId, authorityType);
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
        Set<String> existedIds = toIdSet(processAuthorityMapper.selectUserIdsByFlowIdAndType(flowId, authorityType));

        int insertedCount = 0;
        for (Map<String, String> map : dataList) {
            String userId = map.get("id");
            String userName = map.get("name");
            String userLoginName = map.get("loginName");
            log.info("【权限保存-service.saveProcessUserAuthority】步骤2: 处理 userId={}, userName={}, loginName={}", userId, userName, userLoginName);

            if (!existedIds.contains(userId)) {
                ProcessAuthorityPO po = new ProcessAuthorityPO();
                po.setAuthorityId(UUID.randomUUID().toString());
                po.setFlowId(flowId);
                po.setAuthorityType(authorityType);
                po.setUserId(userId);
                po.setUserName(userName);
                po.setUserLoginName(userLoginName);
                po.setCreateTime(LocalDateTime.now());
                po.setDelFlag(0);
                int inserted = processAuthorityMapper.insert(po);
                log.info("【权限保存-service.saveProcessUserAuthority】步骤3: insert 结果 rows={}, generated flowId={}, authorityId={}",
                        inserted, po.getFlowId(), po.getAuthorityId());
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

        processAuthorityMapper.deleteByFlowIdAndUserIdAndType(flowId, userId, authorityType);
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

        processAuthorityMapper.deleteUserByFlowIdAndType(flowId, authorityType);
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

        List<ProcessAuthorityPO> list = processAuthorityMapper.selectUserByFlowIdAndType(flowId, authorityType);
        log.info("【权限查询-service.findProcessUserAuthorityList】mapper 返回 {} 条, flowId={}, authorityType={}",
                list == null ? 0 : list.size(), flowId, authorityType);

        if (list != null && !list.isEmpty()) {
            for (int i = 0; i < Math.min(list.size(), 5); i++) {
                ProcessAuthorityPO po = list.get(i);
                log.info("【权限查询-service.findProcessUserAuthorityList】PO[{}]: id={}, authorityId={}, flowId={}, userId={}, userName={}, delFlag={}",
                        i, po.getId(), po.getAuthorityId(), po.getFlowId(), po.getUserId(), po.getUserName(), po.getDelFlag());
            }
        } else {
            log.warn("【权限查询-service.findProcessUserAuthorityList】PO 列表为空！flowId={}, authorityType={} - 数据库里查不到数据",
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

        processAuthorityMapper.deleteDeptByFlowIdAndType(flowId, authorityType);

        if (dataList == null || dataList.isEmpty()) {
            return;
        }

        // 同批量判重：删完旧数据后一次取回存量部门，避免循环内逐条 COUNT。详见 saveProcessUserAuthority 的说明。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        Set<String> existedIds = toIdSet(processAuthorityMapper.selectDeptIdsByFlowIdAndType(flowId, authorityType));

        for (Map<String, String> map : dataList) {
            String deptId = map.get("id");
            String deptName = map.get("name");

            if (!existedIds.contains(deptId)) {
                ProcessAuthorityPO po = new ProcessAuthorityPO();
                po.setAuthorityId(UUID.randomUUID().toString());
                po.setFlowId(flowId);
                po.setAuthorityType(authorityType);
                po.setDeptId(deptId);
                po.setDeptName(deptName);
                po.setCreateTime(LocalDateTime.now());
                po.setDelFlag(0);
                processAuthorityMapper.insert(po);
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

        processAuthorityMapper.deleteByFlowIdAndDeptIdAndType(flowId, deptId, authorityType);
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

        processAuthorityMapper.deleteDeptByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 查询部门权限列表（对齐jiusysfindProcessDeptAuthorityList）
     */
    public List<ProcessAuthorityDTO> findProcessDeptAuthorityList(String flowId, Integer authorityType) {
        log.info("【权限查询-service.findProcessDeptAuthorityList】flowId={}, authorityType={}", flowId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        List<ProcessAuthorityPO> list = processAuthorityMapper.selectDeptByFlowIdAndType(flowId, authorityType);
        log.info("【权限查询-service.findProcessDeptAuthorityList】mapper 返回 {} 条", list == null ? 0 : list.size());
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

        processAuthorityMapper.deletePostByFlowIdAndType(flowId, authorityType);

        if (dataList == null || dataList.isEmpty()) {
            return;
        }

        // 同批量判重：删完旧数据后一次取回存量岗位，避免循环内逐条 COUNT。详见 saveProcessUserAuthority 的说明。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        Set<String> existedIds = toIdSet(processAuthorityMapper.selectPostIdsByFlowIdAndType(flowId, authorityType));

        for (Map<String, String> map : dataList) {
            String postId = map.get("id");
            String postName = map.get("name");

            if (!existedIds.contains(postId)) {
                ProcessAuthorityPO po = new ProcessAuthorityPO();
                po.setAuthorityId(UUID.randomUUID().toString());
                po.setFlowId(flowId);
                po.setAuthorityType(authorityType);
                po.setPostId(postId);
                po.setPostName(postName);
                po.setCreateTime(LocalDateTime.now());
                po.setDelFlag(0);
                processAuthorityMapper.insert(po);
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

        processAuthorityMapper.deleteByFlowIdAndPostIdAndType(flowId, postId, authorityType);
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

        processAuthorityMapper.deletePostByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 查询岗位权限列表
     */
    public List<ProcessAuthorityDTO> findProcessPostAuthorityList(String flowId, Integer authorityType) {
        log.info("【权限查询-service.findProcessPostAuthorityList】flowId={}, authorityType={}", flowId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        List<ProcessAuthorityPO> list = processAuthorityMapper.selectPostByFlowIdAndType(flowId, authorityType);
        log.info("【权限查询-service.findProcessPostAuthorityList】mapper 返回 {} 条", list == null ? 0 : list.size());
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

        processAuthorityMapper.deleteRoleByFlowIdAndType(flowId, authorityType);

        if (dataList == null || dataList.isEmpty()) {
            return;
        }

        // 同批量判重：删完旧数据后一次取回存量角色，避免循环内逐条 COUNT。详见 saveProcessUserAuthority 的说明。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        Set<String> existedIds = toIdSet(processAuthorityMapper.selectRoleIdsByFlowIdAndType(flowId, authorityType));

        for (Map<String, String> map : dataList) {
            String roleId = map.get("id");
            String roleName = map.get("name");

            if (!existedIds.contains(roleId)) {
                ProcessAuthorityPO po = new ProcessAuthorityPO();
                po.setAuthorityId(UUID.randomUUID().toString());
                po.setFlowId(flowId);
                po.setAuthorityType(authorityType);
                po.setRoleId(roleId);
                po.setRoleName(roleName);
                po.setCreateTime(LocalDateTime.now());
                po.setDelFlag(0);
                processAuthorityMapper.insert(po);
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

        processAuthorityMapper.deleteByFlowIdAndRoleIdAndType(flowId, roleId, authorityType);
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

        processAuthorityMapper.deleteRoleByFlowIdAndType(flowId, authorityType);
    }

    /**
     * 查询角色权限列表
     */
    public List<ProcessAuthorityDTO> findProcessRoleAuthorityList(String flowId, Integer authorityType) {
        log.info("【权限查询-service.findProcessRoleAuthorityList】flowId={}, authorityType={}", flowId, authorityType);

        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL.getMessage());
        }

        List<ProcessAuthorityPO> list = processAuthorityMapper.selectRoleByFlowIdAndType(flowId, authorityType);
        log.info("【权限查询-service.findProcessRoleAuthorityList】mapper 返回 {} 条", list == null ? 0 : list.size());
        return list.stream().map(this::convertToDTO).toList();
    }

    /**
     * 验证权限（对齐jiusysgetProcessAuthority）
     */
    public List<Map<String, Long>> getProcessAuthority(String flowId, String loginName, String deptId, Integer authorityType) {
        return processAuthorityMapper.getProcessAuthority(flowId, loginName, deptId, authorityType);
    }

    /**
     * 验证超级管理员权限（对齐jiusysgetProcessAdminAuthority）
     */
    public List<Map<String, Long>> getProcessAdminAuthority(String flowId, String loginName, String deptId) {
        return processAuthorityMapper.getProcessAdminAuthority(flowId, loginName, deptId);
    }

    private ProcessAuthorityPO toPO(String flowId, ProcessAuthorityDTO dto) {
        ProcessAuthorityPO po = new ProcessAuthorityPO();
        po.setAuthorityId(dto.getAuthorityId() != null && !dto.getAuthorityId().isBlank() ? dto.getAuthorityId() : UUID.randomUUID().toString());
        po.setFlowId(flowId);
        po.setStepId(dto.getStepId());
        po.setAuthorityType(dto.getAuthorityType());
        po.setUserId(dto.getUserId());
        po.setUserName(dto.getUserName());
        po.setUserLoginName(dto.getUserLoginName());
        po.setDeptId(dto.getDeptId());
        po.setDeptName(dto.getDeptName());
        po.setPostId(dto.getPostId());
        po.setPostName(dto.getPostName());
        po.setRoleId(dto.getRoleId());
        po.setRoleName(dto.getRoleName());
        po.setExpression(dto.getExpression());
        po.setCreateTime(LocalDateTime.now());
        po.setDelFlag(0);
        return po;
    }

    /**
     * 删除权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAuthority(String authorityId) {
        log.info("删除权限: authorityId={}", authorityId);
        processAuthorityMapper.deleteByAuthorityId(authorityId);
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
            processAuthorityMapper.deleteByAuthorityId(authorityId);
        }
    }

    /**
     * 删除指定流程的所有用户权限
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteAllProcessUserAuthority(String flowId) {
        log.info("删除流程所有用户权限: flowId={}", flowId);
        return processAuthorityMapper.deleteByFlowIdAndUserNotNull(flowId);
    }

    /**
     * 删除指定流程的所有部门权限
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteAllProcessDeptAuthority(String flowId) {
        log.info("删除流程所有部门权限: flowId={}", flowId);
        return processAuthorityMapper.deleteByFlowIdAndDeptNotNull(flowId);
    }

    /**
     * 检查用户是否有发起权限
     */
    public boolean hasStartAuthority(String flowId, String userId) {
        List<ProcessAuthorityPO> list = processAuthorityMapper.selectByFlowIdAndType(flowId, 1);
        return list.stream().anyMatch(p -> userId.equals(p.getUserId()));
    }

    /**
     * 检查用户是否有办理权限
     */
    public boolean hasHandleAuthority(String stepId, String userId) {
        // authority_type=2 表示办理权限，按 stepId + type 精确过滤
        List<ProcessAuthorityPO> list = processAuthorityMapper.selectByStepIdAndType(stepId, 2);
        return list.stream().anyMatch(p -> userId.equals(p.getUserId()));
    }

    private ProcessAuthorityDTO convertToDTO(ProcessAuthorityPO po) {
        if (po == null) return null;
        ProcessAuthorityDTO dto = new ProcessAuthorityDTO();
        dto.setAuthorityId(po.getAuthorityId());
        dto.setFlowId(po.getFlowId());
        dto.setStepId(po.getStepId());
        dto.setAuthorityType(po.getAuthorityType());
        dto.setUserId(po.getUserId());
        dto.setUserName(po.getUserName());
        dto.setDeptId(po.getDeptId());
        dto.setDeptName(po.getDeptName());
        dto.setPostId(po.getPostId());
        dto.setPostName(po.getPostName());
        dto.setRoleId(po.getRoleId());
        dto.setRoleName(po.getRoleName());
        dto.setExpression(po.getExpression());
        return dto;
    }

    /**
     * 把批量查回的业务主键转成内存判重集合。
     *
     * @param rows Mapper 查回的主键，理论上不为 null，这里兜一层避免个别场景返回 null 时 NPE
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
