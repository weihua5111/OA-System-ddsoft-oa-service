package org.flowengine.community.infrastructure.testpaper.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.testpaper.TestpaperWarehouseRepository;
import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperWarehouse;
import org.flowengine.community.infrastructure.community.mapper.TestpaperWarehouseMapper;
import org.flowengine.community.infrastructure.community.persistence.TestpaperWarehousePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 试卷仓库仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class TestpaperWarehouseRepositoryImpl implements TestpaperWarehouseRepository {

    private final TestpaperWarehouseMapper warehouseMapper;

    @Override
    public Optional<TestpaperWarehouse> findById(Long id) {
        TestpaperWarehousePO po = warehouseMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<TestpaperWarehouse> findList(String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return warehouseMapper.selectWarehouseList(keyword, offset, pageSize)
            .stream().map(this::mapToDomain)
            .collect(Collectors.toList());
    }

    @Override
    public int count(String keyword) {
        return warehouseMapper.selectWarehouseCount(keyword);
    }

    @Override
    public Object findDetail(Long id) {
        return warehouseMapper.selectWarehouseDetail(id);
    }

    @Override
    public TestpaperWarehouse save(TestpaperWarehouse warehouse) {
        TestpaperWarehousePO po = toPO(warehouse);
        if (warehouse.getId() == null) {
            warehouseMapper.insert(po);
        } else {
            warehouseMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public TestpaperWarehouse update(TestpaperWarehouse warehouse) {
        return save(warehouse);
    }

    @Override
    public void deleteById(Long id, String updateBy) {
        warehouseMapper.deleteWarehouse(id, updateBy, LocalDateTime.now());
    }

    @Override
    public int batchDelete(List<Long> ids, String updateBy) {
        int count = 0;
        for (Long id : ids) {
            warehouseMapper.deleteWarehouse(id, updateBy, LocalDateTime.now());
            count++;
        }
        return count;
    }

    @Override
    public boolean hasManagePermission(String warehouseId, String userId) {
        return warehouseMapper.checkUserAccess(warehouseId, userId) > 0;
    }

    @Override
    public void updateQuestionCount(String warehouseId, Integer questionCount,
                                     Integer singleChoice, Integer multipleChoice, String updateBy) {
        warehouseMapper.updateQuestionCount(warehouseId, questionCount, singleChoice, multipleChoice, updateBy, LocalDateTime.now());
    }

    @Override
    public List<TestpaperWarehouse> findAccessibleList(String userId, int pageNo, int pageSize) {
        return findList(null, pageNo, pageSize);
    }

    @Override
    public int countAccessible(String userId) {
        return count(null);
    }

    @Override
    public List<TestpaperWarehouse> findManagedList(String userId, int pageNo, int pageSize) {
        return findList(null, pageNo, pageSize);
    }

    @Override
    public int countManaged(String userId) {
        return count(null);
    }

    private TestpaperWarehouse toDomain(TestpaperWarehousePO po) {
        TestpaperWarehouse warehouse = new TestpaperWarehouse();
        warehouse.setId(po.getId());
        warehouse.setName(po.getName());
        warehouse.setDescription(po.getDescription());
        warehouse.setAuthAllUser(po.getAuthAllUser());
        warehouse.setAuthUserIds(po.getAuthUserIds());
        warehouse.setQuestionCount(po.getQuestionCount());
        warehouse.setSingleChoice(po.getSingleChoice());
        warehouse.setMultipleChoice(po.getMultipleChoice());
        warehouse.setCreateBy(po.getCreateBy());
        warehouse.setCreateTime(po.getCreateTime());
        warehouse.setUpdateBy(po.getUpdateBy());
        warehouse.setUpdateTime(po.getUpdateTime());
        warehouse.setDelFlag(po.getDelFlag());
        return warehouse;
    }

    private TestpaperWarehousePO toPO(TestpaperWarehouse warehouse) {
        TestpaperWarehousePO po = new TestpaperWarehousePO();
        po.setId(warehouse.getId());
        po.setName(warehouse.getName());
        po.setDescription(warehouse.getDescription());
        po.setAuthAllUser(warehouse.getAuthAllUser());
        po.setAuthUserIds(warehouse.getAuthUserIds());
        po.setQuestionCount(warehouse.getQuestionCount());
        po.setSingleChoice(warehouse.getSingleChoice());
        po.setMultipleChoice(warehouse.getMultipleChoice());
        po.setCreateBy(warehouse.getCreateBy());
        po.setCreateTime(warehouse.getCreateTime());
        po.setUpdateBy(warehouse.getUpdateBy());
        po.setUpdateTime(warehouse.getUpdateTime());
        po.setDelFlag(warehouse.getDelFlag());
        return po;
    }

    private TestpaperWarehouse mapToDomain(Map<String, Object> map) {
        TestpaperWarehouse warehouse = new TestpaperWarehouse();
        warehouse.setId(Long.valueOf(String.valueOf(map.get("id"))));
        warehouse.setName(String.valueOf(map.get("name")));
        Object description = map.get("description");
        if (description != null) {
            warehouse.setDescription(String.valueOf(description));
        }
        Object authAllUser = map.get("authAllUser");
        if (authAllUser != null) {
            warehouse.setAuthAllUser(Integer.valueOf(String.valueOf(authAllUser)));
        }
        Object authUserIds = map.get("authUserIds");
        if (authUserIds != null) {
            warehouse.setAuthUserIds(String.valueOf(authUserIds));
        }
        Object questionCount = map.get("questionCount");
        if (questionCount != null) {
            warehouse.setQuestionCount(Integer.valueOf(String.valueOf(questionCount)));
        }
        Object singleChoice = map.get("singleChoice");
        if (singleChoice != null) {
            warehouse.setSingleChoice(Integer.valueOf(String.valueOf(singleChoice)));
        }
        Object multipleChoice = map.get("multipleChoice");
        if (multipleChoice != null) {
            warehouse.setMultipleChoice(Integer.valueOf(String.valueOf(multipleChoice)));
        }
        return warehouse;
    }
}
