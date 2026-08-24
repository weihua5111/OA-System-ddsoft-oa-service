package org.flowengine.community.infrastructure.testpaper.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.testpaper.TestpaperWarehouseItemRepository;
import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperWarehouseItem;
import org.flowengine.community.infrastructure.community.mapper.TestpaperWarehouseQuestionMapper;
import org.flowengine.community.infrastructure.community.persistence.TestpaperWarehouseQuestionPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 试卷仓库条目仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class TestpaperWarehouseItemRepositoryImpl implements TestpaperWarehouseItemRepository {

    private final TestpaperWarehouseQuestionMapper itemMapper;

    @Override
    public Optional<TestpaperWarehouseItem> findById(Long id) {
        TestpaperWarehouseQuestionPO po = itemMapper.selectById(String.valueOf(id));
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<TestpaperWarehouseItem> findByWarehouseId(String warehouseId) {
        return itemMapper.selectQuestionsByWarehouseId(warehouseId)
            .stream().map(this::mapToDomain)
            .toList();
    }

    @Override
    public List<TestpaperWarehouseItem> findByWarehouseIdOrderBySort(String warehouseId) {
        return findByWarehouseId(warehouseId);
    }

    @Override
    public List<TestpaperWarehouseItem> findByWarehouseIdAndType(String warehouseId, Integer questionType) {
        return findByWarehouseId(warehouseId);
    }

    @Override
    public List<TestpaperWarehouseItem> findList(String warehouseId, String keyword, Integer questionType,
                                                 int pageNo, int pageSize) {
        return findByWarehouseId(warehouseId);
    }

    @Override
    public int count(String warehouseId, String keyword, Integer questionType) {
        return itemMapper.countQuestionsByType(warehouseId, questionType);
    }

    @Override
    public TestpaperWarehouseItem save(TestpaperWarehouseItem item) {
        TestpaperWarehouseQuestionPO po = toPO(item);
        if (item.getId() == null) {
            itemMapper.insert(po);
        } else {
            itemMapper.updateQuestion(po);
        }
        return toDomain(po);
    }

    @Override
    public int batchSave(List<TestpaperWarehouseItem> items) {
        List<TestpaperWarehouseQuestionPO> pos = items.stream().map(this::toPO).toList();
        return itemMapper.batchInsertQuestions(pos);
    }

    @Override
    public TestpaperWarehouseItem update(TestpaperWarehouseItem item) {
        return save(item);
    }

    @Override
    public void deleteById(Long id, String updateBy) {
        TestpaperWarehouseQuestionPO po = new TestpaperWarehouseQuestionPO();
        po.setId(id);
        if (updateBy != null && !updateBy.isEmpty()) {
            po.setUpdateBy(updateBy);
        }
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("1");
        itemMapper.updateQuestion(po);
    }

    @Override
    public int deleteByWarehouseId(String warehouseId, String updateBy) {
        return itemMapper.deleteQuestionsByWarehouseId(warehouseId, updateBy, LocalDateTime.now());
    }

    @Override
    public int batchDelete(List<Long> ids, String updateBy) {
        List<String> idStrings = ids.stream().map(String::valueOf).toList();
        return itemMapper.batchDeleteQuestions(idStrings, updateBy, LocalDateTime.now());
    }

    @Override
    public int countByType(String warehouseId, Integer questionType) {
        return itemMapper.countQuestionsByType(warehouseId, questionType);
    }

    @Override
    public void updateSorts(List<Object> itemSorts) {
    }

    @Override
    public boolean belongsTo(String itemId, String warehouseId) {
        return findByWarehouseId(warehouseId).stream()
            .anyMatch(item -> itemId.equals(String.valueOf(item.getId())));
    }

    @Override
    public TestpaperWarehouseItem createFromQuestion(String warehouseId, String sourceQuestionId, String operatorId) {
        TestpaperWarehouseQuestionPO po = itemMapper.selectById(sourceQuestionId);
        if (po == null) {
            return new TestpaperWarehouseItem();
        }
        TestpaperWarehouseItem item = toDomain(po);
        item.setId(null);
        item.setWarehouseId(warehouseId);
        item.setCreateBy(operatorId);
        item.setCreateTime(LocalDateTime.now());
        return save(item);
    }

    @Override
    public int batchImportFromQuestions(String warehouseId, List<String> questionIds, String operatorId) {
        return 0;
    }

    private TestpaperWarehouseItem toDomain(TestpaperWarehouseQuestionPO po) {
        if (po == null) return null;
        TestpaperWarehouseItem item = new TestpaperWarehouseItem();
        if (po.getId() != null) {
            item.setId(po.getId());
        }
        item.setWarehouseId(po.getWarehouseId());
        item.setQuestionName(po.getQuestionName());
        item.setQuestionType(po.getQuestionType());
        item.setRightAnswer(po.getRightAnswer());
        item.setOptionContent(po.getOptionContent());
        item.setScore(po.getScore());
        item.setSort(po.getSort());
        item.setCreateBy(po.getCreateBy());
        item.setCreateTime(po.getCreateTime());
        item.setUpdateBy(po.getUpdateBy());
        item.setUpdateTime(po.getUpdateTime());
        item.setDelFlag(po.getDelFlag());
        return item;
    }

    private TestpaperWarehouseQuestionPO toPO(TestpaperWarehouseItem item) {
        if (item == null) return null;
        TestpaperWarehouseQuestionPO po = new TestpaperWarehouseQuestionPO();
        if (item.getId() != null) {
            po.setId(item.getId());
        }
        po.setWarehouseId(item.getWarehouseId());
        po.setQuestionName(item.getQuestionName());
        po.setQuestionType(item.getQuestionType());
        po.setRightAnswer(item.getRightAnswer());
        po.setOptionContent(item.getOptionContent());
        po.setScore(item.getScore());
        po.setSort(item.getSort());
        po.setCreateBy(item.getCreateBy());
        po.setCreateTime(item.getCreateTime());
        po.setUpdateBy(item.getUpdateBy());
        po.setUpdateTime(item.getUpdateTime());
        po.setDelFlag(item.getDelFlag());
        return po;
    }

    private TestpaperWarehouseItem mapToDomain(Map<String, Object> map) {
        if (map == null) return null;
        TestpaperWarehouseItem item = new TestpaperWarehouseItem();
        Object idVal = map.get("id");
        if (idVal != null) {
            item.setId(Long.valueOf(String.valueOf(idVal)));
        }
        item.setWarehouseId(String.valueOf(map.get("warehouseId")));
        item.setQuestionName(String.valueOf(map.get("questionName")));
        Object questionType = map.get("questionType");
        if (questionType != null) {
            item.setQuestionType(Integer.valueOf(String.valueOf(questionType)));
        }
        item.setRightAnswer(String.valueOf(map.getOrDefault("rightAnswer", "")));
        item.setOptionContent(String.valueOf(map.getOrDefault("optionContent", "")));
        Object score = map.get("score");
        if (score != null) {
            item.setScore(Integer.valueOf(String.valueOf(score)));
        }
        Object sort = map.get("sort");
        if (sort != null) {
            item.setSort(Integer.valueOf(String.valueOf(sort)));
        }
        return item;
    }
}