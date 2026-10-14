package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.ProcessAuthorityDTO;
import org.flowengine.workflow.domain.model.definition.ProcessAuthority;
import org.flowengine.workflow.domain.repository.ProcessAuthorityRepository;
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

    private final ProcessAuthorityRepository processAuthorityRepository;

    /**
     * 获取用户权限列表
     */
    public List<Map<String, Object>> getUserAuthorities(String flowId) {
        log.info("获取用户权限列表: flowId={}", flowId);
        List<ProcessAuthority> list = processAuthorityRepository.findByFlowIdAndType(flowId, 1);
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
            ProcessAuthority authority = new ProcessAuthority();
            authority.setAuthorityId(UUID.randomUUID().toString());
            authority.setFlowId(flowId);
            authority.setAuthorityType(1);
            authority.setUserId((String) auth.get("userId"));
            authority.setUserName((String) auth.get("userName"));
            authority.setStepId((String) auth.get("stepId"));
            authority.setCreateTime(LocalDateTime.now());
            authority.setDelFlag(0);
            processAuthorityRepository.insert(authority);
        }
    }

    /**
     * 删除用户权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteUserAuthority(String authorityId) {
        log.info("删除用户权限: authorityId={}", authorityId);
        processAuthorityRepository.deleteByAuthorityId(authorityId);
    }

    /**
     * 删除所有用户权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAllUserAuthorities(String flowId) {
        log.info("删除所有用户权限: flowId={}", flowId);
        List<ProcessAuthority> list = processAuthorityRepository.findByFlowIdAndType(flowId, 1);
        for (ProcessAuthority authority : list) {
            processAuthorityRepository.deleteByAuthorityId(authority.getAuthorityId());
        }
    }

    /**
     * 获取部门权限列表
     */
    public List<Map<String, Object>> getDeptAuthorities(String flowId) {
        log.info("获取部门权限列表: flowId={}", flowId);
        List<ProcessAuthority> list = processAuthorityRepository.findByFlowIdAndType(flowId, 2);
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
            ProcessAuthority authority = new ProcessAuthority();
            authority.setAuthorityId(UUID.randomUUID().toString());
            authority.setFlowId(flowId);
            authority.setAuthorityType(2);
            authority.setDeptId((String) auth.get("deptId"));
            authority.setDeptName((String) auth.get("deptName"));
            authority.setStepId((String) auth.get("stepId"));
            authority.setCreateTime(LocalDateTime.now());
            authority.setDelFlag(0);
            processAuthorityRepository.insert(authority);
        }
    }

    /**
     * 删除部门权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteDeptAuthority(String authorityId) {
        log.info("删除部门权限: authorityId={}", authorityId);
        processAuthorityRepository.deleteByAuthorityId(authorityId);
    }

    /**
     * 删除所有部门权限
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAllDeptAuthorities(String flowId) {
        log.info("删除所有部门权限: flowId={}", flowId);
        List<ProcessAuthority> list = processAuthorityRepository.findByFlowIdAndType(flowId, 2);
        for (ProcessAuthority authority : list) {
            processAuthorityRepository.deleteByAuthorityId(authority.getAuthorityId());
        }
    }

    private List<Map<String, Object>> convertToMapList(List<ProcessAuthority> list) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ProcessAuthority authority : list) {
            Map<String, Object> map = new HashMap<>();
            map.put("authorityId", authority.getAuthorityId());
            map.put("flowId", authority.getFlowId());
            map.put("stepId", authority.getStepId());
            map.put("authorityType", authority.getAuthorityType());
            map.put("userId", authority.getUserId());
            map.put("userName", authority.getUserName());
            map.put("deptId", authority.getDeptId());
            map.put("deptName", authority.getDeptName());
            result.add(map);
        }
        return result;
    }
}
