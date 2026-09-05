package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程分类树服务
 * 职责：流程分类树构建和查询
 * 开发时间：2026-09-05
 * 作者：chenweihua
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含流程分类树构建查询，用于UI展示，不适合简单的Repository端口抽象")
public class ProcessCategoryTreeService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessCategoryTreeService.class);

    private final ProcInfoMapper procInfoMapper;

    /**
     * 获取流程分类树
     */
    public List<Map<String, Object>> getCategoryTree() {
        log.info("获取流程分类树");
        List<ProcInfoPO> procList = procInfoMapper.selectAllActive();
        return buildCategoryTree(procList, false);
    }

    /**
     * 获取监控分类树
     */
    public List<Map<String, Object>> getMonitorCategoryTree() {
        log.info("获取监控分类树");
        List<ProcInfoPO> procList = procInfoMapper.selectAllActive();
        return buildCategoryTree(procList, true);
    }

    /**
     * 获取分类实例树
     */
    public List<Map<String, Object>> getCategoryInstTree(String categoryId) {
        log.info("获取分类实例树: categoryId={}", categoryId);
        List<ProcInfoPO> procList = filterByCategory(procInfoMapper.selectAllActive(), categoryId);
        return buildInstTree(procList);
    }

    /**
     * 获取分类申请树
     */
    public List<Map<String, Object>> getCategoryApplyTree(String categoryId) {
        log.info("获取分类申请树: categoryId={}", categoryId);
        List<ProcInfoPO> procList = filterByCategory(procInfoMapper.selectAllActive(), categoryId);
        return buildInstTree(procList);
    }

    /**
     * 获取分类部署树
     */
    public List<Map<String, Object>> getCategoryDeployTree(String categoryId) {
        log.info("获取分类部署树: categoryId={}", categoryId);
        List<ProcInfoPO> procList = filterByCategory(procInfoMapper.selectAllActive(), categoryId);
        return buildCategoryTree(procList, false);
    }

    /**
     * 获取所有流程分类树
     */
    public List<Map<String, Object>> getCategoryAllFlowTree() {
        log.info("获取所有流程分类树");
        return buildCategoryTree(procInfoMapper.selectAllActive(), false);
    }

    /**
     * 按分类过滤
     */
    private List<ProcInfoPO> filterByCategory(List<ProcInfoPO> procList, String categoryId) {
        if (categoryId == null || categoryId.isBlank()) {
            return procList;
        }
        return procList.stream()
                .filter(proc -> proc.getCateid() != null && categoryId.equals(String.valueOf(proc.getCateid())))
                .toList();
    }

    /**
     * 构建分类树
     */
    private List<Map<String, Object>> buildCategoryTree(List<ProcInfoPO> procList, boolean includeCount) {
        Map<Long, List<ProcInfoPO>> grouped = procList.stream()
                .collect(Collectors.groupingBy(proc -> proc.getCateid() == null ? 0L : proc.getCateid()));

        List<Map<String, Object>> tree = new ArrayList<>();
        for (Map.Entry<Long, List<ProcInfoPO>> entry : grouped.entrySet()) {
            Map<String, Object> node = new HashMap<>();
            Long cateId = entry.getKey();
            String cateName = cateId == 0L ? "未分类" : "分类" + cateId;

            node.put("id", String.valueOf(cateId));
            node.put("cateId", cateId);
            node.put("name", cateName);
            node.put("label", cateName);
            if (includeCount) {
                node.put("count", entry.getValue().size());
            }

            List<Map<String, Object>> children = entry.getValue().stream().map(proc -> {
                Map<String, Object> child = new HashMap<>();
                child.put("id", proc.getProcId());
                child.put("procId", proc.getProcId());
                child.put("procKey", proc.getProcKey());
                child.put("name", proc.getName());
                child.put("label", proc.getName());
                child.put("version", proc.getVersion());
                return child;
            }).toList();
            node.put("children", children);
            tree.add(node);
        }

        return tree;
    }

    /**
     * 构建实例树
     */
    private List<Map<String, Object>> buildInstTree(List<ProcInfoPO> procList) {
        return procList.stream().map(proc -> {
            Map<String, Object> node = new HashMap<>();
            node.put("id", proc.getProcId());
            node.put("procId", proc.getProcId());
            node.put("procKey", proc.getProcKey());
            node.put("name", proc.getName());
            node.put("label", proc.getName());
            node.put("version", proc.getVersion());
            node.put("leaf", true);
            return node;
        }).toList();
    }
}