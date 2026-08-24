package org.flowengine.community.application.testpaper.service.impl;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.application.testpaper.dto.WarehouseQueryDTO;
import org.flowengine.community.application.testpaper.dto.WarehouseSaveDTO;
import org.flowengine.community.application.testpaper.service.TestpaperWarehouseService;
import org.flowengine.community.common.exception.CommunityBusinessException;
import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperWarehouse;
import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperWarehouseItem;
import org.flowengine.community.domain.repository.testpaper.TestpaperWarehouseRepository;
import org.flowengine.community.domain.repository.testpaper.TestpaperWarehouseItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 题库服务实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TestpaperWarehouseServiceImpl implements TestpaperWarehouseService {

    private final TestpaperWarehouseRepository warehouseRepository;
    private final TestpaperWarehouseItemRepository itemRepository;
    private final ObjectMapper objectMapper;

    @Override
    public Map<String, Object> findWarehousePage(WarehouseQueryDTO query) {
        List<TestpaperWarehouse> list = warehouseRepository.findList(
                query.keyword(), query.pageNo(), query.pageSize());
        int count = warehouseRepository.count(query.keyword());

        Map<String, Object> result = new HashMap<>();
        result.put("list", list.stream().map(this::toWarehouseMap).collect(Collectors.toList()));
        result.put("total", count);
        result.put("pageNo", query.pageNo());
        result.put("pageSize", query.pageSize());
        return result;
    }

    private Map<String, Object> toWarehouseMap(TestpaperWarehouse warehouse) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", warehouse.getId());
        map.put("name", warehouse.getName());
        map.put("description", warehouse.getDescription());
        map.put("authAllUser", warehouse.getAuthAllUser());
        map.put("authUserIds", warehouse.getAuthUserIds());
        map.put("questionCount", warehouse.getQuestionCount());
        map.put("singleChoice", warehouse.getSingleChoice());
        map.put("multipleChoice", warehouse.getMultipleChoice());
        map.put("createBy", warehouse.getCreateBy());
        map.put("createTime", warehouse.getCreateTime());
        return map;
    }

    @Override
    public Map<String, Object> getWarehouseDetail(Long id) {
        Map<String, Object> detail = (Map<String, Object>) warehouseRepository.findDetail(id);
        if (detail == null) {
            throw new CommunityBusinessException("题库不存在");
        }

        List<TestpaperWarehouseItem> questions = itemRepository.findByWarehouseIdOrderBySort(id.toString());

        // 解析题目选项
        List<Map<String, Object>> questionList = questions.stream()
                .map(q -> {
                    Map<String, Object> question = new HashMap<>();
                    question.put("id", q.getId());
                    question.put("warehouseId", q.getWarehouseId());
                    question.put("questionName", q.getQuestionName());
                    question.put("questionType", q.getQuestionType());
                    question.put("rightAnswer", q.getRightAnswer());
                    question.put("score", q.getScore());
                    question.put("difficulty", q.getDifficulty());
                    question.put("sort", q.getSort());
                    question.put("optionContent", parseOptions(q.getOptionContent()));
                    return question;
                })
                .collect(Collectors.toList());

        detail.put("questionList", questionList);
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveWarehouse(WarehouseSaveDTO dto, String userId, String userName) {
        LocalDateTime now = LocalDateTime.now();
        TestpaperWarehouse warehouse = new TestpaperWarehouse();
        warehouse.setName(dto.name());
        warehouse.setDescription(dto.description());
        warehouse.setAuthAllUser(dto.authAllUser() != null ? dto.authAllUser() : 1);

        // 处理权限用户列表
        if (dto.authUsers() != null && !dto.authUsers().isEmpty()) {
            try {
                warehouse.setAuthUserIds(objectMapper.writeValueAsString(dto.authUsers()));
            } catch (JsonProcessingException e) {
                log.error("序列化权限用户失败", e);
            }
        }

        if (dto.id() != null) {
            // 更新已有题库
            TestpaperWarehouse existing = warehouseRepository.findById(dto.id())
                .orElseThrow(() -> new CommunityBusinessException("题库不存在"));
            warehouse.setId(dto.id());
            warehouse.setCreateBy(existing.getCreateBy());
            warehouse.setCreateTime(existing.getCreateTime());
            warehouse.setUpdateBy(userId);
            warehouse.setUpdateTime(now);
            warehouse.setDelFlag(existing.getDelFlag());
            warehouseRepository.update(warehouse);

            // 删除题目
            if (dto.deletedQuestionIds() != null && !dto.deletedQuestionIds().isEmpty()) {
                itemRepository.batchDelete(dto.deletedQuestionIds(), userId);
            }
        } else {
            // 新建题库
            warehouse.setCreateBy(userId);
            warehouse.setCreateTime(now);
            warehouse.setUpdateBy(userId);
            warehouse.setUpdateTime(now);
            warehouse.setDelFlag("0");
            warehouseRepository.save(warehouse);
        }

        // 保存题目
        int singleChoice = 0;
        int multipleChoice = 0;

        if (dto.questions() != null && !dto.questions().isEmpty()) {
            List<TestpaperWarehouseItem> items = new ArrayList<>();
            for (int i = 0; i < dto.questions().size(); i++) {
                WarehouseSaveDTO.WarehouseQuestionDTO qdto = dto.questions().get(i);
                TestpaperWarehouseItem item = new TestpaperWarehouseItem();
                item.setWarehouseId(warehouse.getId().toString());
                item.setQuestionName(qdto.questionName());
                item.setQuestionType(qdto.questionType());
                item.setRightAnswer(qdto.rightAnswer());
                item.setOptionContent(serializeOptions(qdto.optionContent()));
                item.setScore(qdto.score() != null ? qdto.score() : 10);
                item.setSort(qdto.sort() != null ? qdto.sort() : i + 1);
                item.setCreateBy(userId);
                item.setCreateTime(now);
                items.add(item);

                // 统计题型
                if (qdto.questionType() != null) {
                    if (qdto.questionType() == 1) {
                        singleChoice++;
                    } else if (qdto.questionType() == 2) {
                        multipleChoice++;
                    }
                }
            }
            itemRepository.batchSave(items);
        }

        // 更新题库题目统计
        int totalCount = singleChoice + multipleChoice;
        warehouseRepository.updateQuestionCount(
                warehouse.getId().toString(), totalCount, singleChoice, multipleChoice, userId);

        return warehouse.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteWarehouse(Long id, String userId) {
        if (!hasAccess(id, userId)) {
            throw new CommunityBusinessException("您没有权限删除此题库");
        }

        itemRepository.deleteByWarehouseId(id.toString(), userId);
        warehouseRepository.deleteById(id, userId);
    }

    @Override
    public boolean hasAccess(Long warehouseId, String userId) {
        if ("1".equals(userId)) {
            return true; // 管理员
        }
        return warehouseRepository.hasManagePermission(warehouseId.toString(), userId);
    }

    // ==================== 私有方法 ====================

    private List<String> parseOptions(String optionContent) {
        if (StrUtil.isBlank(optionContent)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(optionContent,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
        } catch (JsonProcessingException e) {
            log.error("解析选项失败: {}", optionContent, e);
            return List.of();
        }
    }

    private String serializeOptions(List<String> options) {
        if (options == null || options.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(options);
        } catch (JsonProcessingException e) {
            log.error("序列化选项失败", e);
            return "[]";
        }
    }
}
