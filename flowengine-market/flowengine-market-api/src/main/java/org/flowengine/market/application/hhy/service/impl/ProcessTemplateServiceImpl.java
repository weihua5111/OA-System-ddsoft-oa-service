package org.flowengine.market.application.hhy.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.application.hhy.service.ProcessTemplateService;
import org.flowengine.market.infrastructure.persistence.ProcessTemplatePO;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 流程模板服务实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
public class ProcessTemplateServiceImpl implements ProcessTemplateService {

    private final Map<String, ProcessTemplatePO> mockData = new LinkedHashMap<>();

    public ProcessTemplateServiceImpl() {
        initMockData();
    }

    private void initMockData() {
        String[] categories = {"leave", "approval", "purchase", "contract"};
        String[] names = {"请假申请流程", "费用报销流程", "采购申请流程", "合同审批流程"};
        String[] descs = {
            "员工提交请假申请，经主管审批后生效，支持多种假期类型",
            "员工提交费用报销，经部门负责人和财务审批后完成报销",
            "各部门提交采购需求，经审批后进入采购环节",
            "合同签订审批流程，从发起申请到最终签署的完整流程"
        };

        for (int i = 0; i < 4; i++) {
            ProcessTemplatePO p = new ProcessTemplatePO();
            p.setId(String.valueOf(i + 1));
            p.setName(names[i]);
            p.setDescription(descs[i]);
            p.setCover("");
            p.setCategory(categories[i]);
            p.setUsageCount(10000 + (i * 5000));
            p.setRating((i + 4) * 10 + 5);
            p.setFavorited(i % 2 == 0);
            p.setNodeCount(3 + i);
            p.setApprovers(2 + (i % 2));
            p.setCreateTime("2024-01-" + (10 + i));
            p.setStatus("1");
            p.setCreateUser("1");
            mockData.put(p.getId(), p);
        }
    }

    @Override
    public List<ProcessTemplatePO> findProcessPage(String keyword, String category, int pageNo, int pageSize) {
        log.info("[ProcessTemplate] 分页查询流程模板, keyword={}, category={}, pageNo={}, pageSize={}",
                keyword, category, pageNo, pageSize);

        List<ProcessTemplatePO> result = new ArrayList<>(mockData.values());

        if (keyword != null && !keyword.isEmpty()) {
            result = result.stream()
                    .filter(p -> p.getName().contains(keyword) || p.getDescription().contains(keyword))
                    .toList();
        }

        if (category != null && !category.isEmpty() && !"all".equals(category)) {
            result = result.stream()
                    .filter(p -> category.equals(p.getCategory()))
                    .toList();
        }

        return result;
    }

    @Override
    public ProcessTemplatePO findProcessDetail(String id) {
        log.info("[ProcessTemplate] 查询流程模板详情, id={}", id);
        ProcessTemplatePO process = mockData.get(id);
        if (process == null) {
            process = mockData.values().stream().findFirst().orElse(null);
        }
        return process;
    }

    @Override
    public String createProcess(ProcessTemplatePO process) {
        log.info("[ProcessTemplate] 创建流程模板, name={}", process.getName());
        String id = String.valueOf(System.currentTimeMillis());
        process.setId(id);
        mockData.put(id, process);
        return id;
    }

    @Override
    public void updateProcess(String id, ProcessTemplatePO process) {
        log.info("[ProcessTemplate] 更新流程模板, id={}", id);
        if (mockData.containsKey(id)) {
            process.setId(id);
            mockData.put(id, process);
        }
    }

    @Override
    public void deleteProcess(String id) {
        log.info("[ProcessTemplate] 删除流程模板, id={}", id);
        mockData.remove(id);
    }
}
