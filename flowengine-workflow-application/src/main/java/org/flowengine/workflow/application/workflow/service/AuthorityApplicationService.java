package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.ProcessAuthorityDTO;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessAuthorityMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessAuthorityPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 权限应用服务 - 提供流程权限管理功能
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class AuthorityApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AuthorityApplicationService.class);

    private final ProcessAuthorityMapper processAuthorityMapper;

    /**
     * 获取用户权限列表
     */
    public List<Map<String, Object>> getUserAuthorities(String flowId) {
        log.info("获取用户权限列表: flowId={}", flowId);
        List<ProcessAuthorityPO> list = processAuthorityMapper.selectByFlowIdAndType(flowId, 1);
        return convertToMapList(list);
    }

    /**
     * 保存用户权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveUserAuthorities(String flowId, List<Map<String, Object>> authorities) {
        log.info("保存用户权限: flowId={}, count={}", flowId, authorities != null ? authorities.size() : 0);
        if (authorities == null || authorities.isEmpty()) {
            return;
        }
        for (Map<String, Object> auth : authorities) {
            ProcessAuthorityPO po = new ProcessAuthorityPO();
            po.setAuthorityId(UUID.randomUUID().toString());
            po.setFlowId(flowId);
            po.setAuthorityType(1);
            po.setUserId((String) auth.get("userId"));
            po.setUserName((String) auth.get("userName"));
            po.setStepId((String) auth.get("stepId"));
            po.setCreateTime(LocalDateTime.now());
            po.setDelFlag(0);
            processAuthorityMapper.insert(po);
        }
    }

    /**
     * 删除用户权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteUserAuthority(String authorityId) {
        log.info("删除用户权限: authorityId={}", authorityId);
        processAuthorityMapper.deleteByAuthorityId(authorityId);
    }

    /**
     * 删除所有用户权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAllUserAuthorities(String flowId) {
        log.info("删除所有用户权限: flowId={}", flowId);
        List<ProcessAuthorityPO> list = processAuthorityMapper.selectByFlowIdAndType(flowId, 1);
        for (ProcessAuthorityPO po : list) {
            processAuthorityMapper.deleteByAuthorityId(po.getAuthorityId());
        }
    }

    /**
     * 获取部门权限列表
     */
    public List<Map<String, Object>> getDeptAuthorities(String flowId) {
        log.info("获取部门权限列表: flowId={}", flowId);
        List<ProcessAuthorityPO> list = processAuthorityMapper.selectByFlowIdAndType(flowId, 2);
        return convertToMapList(list);
    }

    /**
     * 保存部门权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveDeptAuthorities(String flowId, List<Map<String, Object>> authorities) {
        log.info("保存部门权限: flowId={}, count={}", flowId, authorities != null ? authorities.size() : 0);
        if (authorities == null || authorities.isEmpty()) {
            return;
        }
        for (Map<String, Object> auth : authorities) {
            ProcessAuthorityPO po = new ProcessAuthorityPO();
            po.setAuthorityId(UUID.randomUUID().toString());
            po.setFlowId(flowId);
            po.setAuthorityType(2);
            po.setDeptId((String) auth.get("deptId"));
            po.setDeptName((String) auth.get("deptName"));
            po.setStepId((String) auth.get("stepId"));
            po.setCreateTime(LocalDateTime.now());
            po.setDelFlag(0);
            processAuthorityMapper.insert(po);
        }
    }

    /**
     * 删除部门权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteDeptAuthority(String authorityId) {
        log.info("删除部门权限: authorityId={}", authorityId);
        processAuthorityMapper.deleteByAuthorityId(authorityId);
    }

    /**
     * 删除所有部门权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAllDeptAuthorities(String flowId) {
        log.info("删除所有部门权限: flowId={}", flowId);
        List<ProcessAuthorityPO> list = processAuthorityMapper.selectByFlowIdAndType(flowId, 2);
        for (ProcessAuthorityPO po : list) {
            processAuthorityMapper.deleteByAuthorityId(po.getAuthorityId());
        }
    }

    private List<Map<String, Object>> convertToMapList(List<ProcessAuthorityPO> list) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ProcessAuthorityPO po : list) {
            Map<String, Object> map = new HashMap<>();
            map.put("authorityId", po.getAuthorityId());
            map.put("flowId", po.getFlowId());
            map.put("stepId", po.getStepId());
            map.put("authorityType", po.getAuthorityType());
            map.put("userId", po.getUserId());
            map.put("userName", po.getUserName());
            map.put("deptId", po.getDeptId());
            map.put("deptName", po.getDeptName());
            result.add(map);
        }
        return result;
    }
}
