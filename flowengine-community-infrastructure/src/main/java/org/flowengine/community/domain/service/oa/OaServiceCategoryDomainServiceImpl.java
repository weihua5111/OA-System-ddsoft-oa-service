package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.domain.model.common.PageResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.common.oa.OaConstants;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.flowengine.community.domain.service.oa.OaServiceCategoryDomainService;
import org.flowengine.community.infrastructure.oa.mapper.OaServiceCategoryMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaServiceCategoryPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 服务分类管理服务实现（Infrastructure Domain Service）
 *
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaServiceCategoryDomainServiceImpl implements OaServiceCategoryDomainService {

    private final OaServiceCategoryMapper categoryMapper;
    private final OaCacheService cacheService;

    @Override
    @SuppressWarnings("unchecked")
    public PageResult<Object> findCategoryPage(String keyword, Integer status, String parentId, int pageNo, int pageSize) {
        var page = categoryMapper.selectCategoryPage(new Page<>(pageNo, pageSize), keyword, status, parentId);
        log.info("CategoryPage query, total={}", page.getTotal());
        return OaPageResults.from(page);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findCategoryTree() {
        String cacheKey = "tree";

        var cached = cacheService.getServiceCategoryFromL1(cacheKey);
        if (cached != null) return (List<Object>) cached;

        var cachedL2 = cacheService.getFromL2ServiceCategory(cacheKey);
        if (cachedL2 != null) {
            cacheService.setServiceCategoryToL1(cacheKey, cachedL2);
            return (List<Object>) cachedL2;
        }

        var tree = categoryMapper.selectCategoryTree(1);
        cacheService.setServiceCategoryToL1(cacheKey, tree);
        cacheService.setToL2ServiceCategory(cacheKey, tree);
        return (List<Object>) (List<?>) tree;
    }

    @Override
    public Object findCategoryById(String id) {
        var cached = cacheService.getServiceCategoryFromL1(id);
        if (cached != null) return cached;

        var category = categoryMapper.selectById(id);
        if (category != null) {
            cacheService.setServiceCategoryToL1(id, category);
        }
        return category;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findByParentId(String parentId) {
        return (List<Object>) (List<?>) categoryMapper.selectByParentId(parentId);
    }

    @Override
    @Transactional
    public String createCategory(Map<String, Object> data, String userId) {
        String lockKey = OaConstants.LOCK_SERVICE_CATEGORY_CREATE + userId;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            OaServiceCategoryPO category = new OaServiceCategoryPO();
            category.setCategoryName((String) data.get("categoryName"));
            category.setParentId((String) data.get("parentId"));
            category.setIcon((String) data.get("icon"));
            category.setSort((Integer) data.get("sort"));
            category.setCreateBy(userId);
            category.setCreateTime(LocalDateTime.now());
            category.setUpdateBy(userId);
            category.setUpdateTime(LocalDateTime.now());
            category.setDelFlag("0");
            category.setStatus("1");

            categoryMapper.insert(category);
            cacheService.evictServiceCategoryCache();
            log.info("Category created id={}, name={}", category.getId(), category.getCategoryName());
            return String.valueOf(category.getId());

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void updateCategory(Map<String, Object> data, String userId) {
        String id = String.valueOf(data.get("id"));
        String lockKey = OaConstants.LOCK_SERVICE_CATEGORY_UPDATE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            OaServiceCategoryPO category = categoryMapper.selectById(id);
            if (category == null) throw new ServiceException("分类不存在");

            if (data.containsKey("categoryName")) category.setCategoryName((String) data.get("categoryName"));
            if (data.containsKey("parentId")) category.setParentId((String) data.get("parentId"));
            if (data.containsKey("icon")) category.setIcon((String) data.get("icon"));
            if (data.containsKey("sort")) category.setSort((Integer) data.get("sort"));
            if (data.containsKey("status")) category.setStatus((String) data.get("status"));

            category.setUpdateBy(userId);
            category.setUpdateTime(LocalDateTime.now());
            categoryMapper.updateById(category);
            cacheService.evictServiceCategoryCache(id);
            log.info("Category updated id={}", id);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void deleteCategory(String id, String userId) {
        String lockKey = OaConstants.LOCK_SERVICE_CATEGORY_DELETE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            @SuppressWarnings("unchecked")
            List<OaServiceCategoryPO> children = categoryMapper.selectByParentId(id);
            if (children != null && !children.isEmpty()) {
                throw new ServiceException("该分类下存在子分类，无法删除");
            }

            categoryMapper.deleteById(id);
            cacheService.evictServiceCategoryCache(id);
            log.info("Category deleted id={}", id);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void updateCategoryStatus(String id, String status) {
        OaServiceCategoryPO record = new OaServiceCategoryPO();
        record.setId(id);
        record.setStatus(status);
        categoryMapper.updateById(record);
        cacheService.evictServiceCategoryCache(id);
        cacheService.evictServiceCategoryCache();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> getCategoryStat() {
        var stat = categoryMapper.selectServiceCountByCategory();
        return Map.of(
                "categoryCount", categoryMapper.selectCategoryTree(1).size(),
                "serviceCountByCategory", stat
        );
    }
}
