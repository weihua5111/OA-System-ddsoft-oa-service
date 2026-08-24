package org.flowengine.infrastructure.report.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.report.entity.ReportCategory;
import org.flowengine.domain.repository.report.ReportCategoryRepository;
import org.flowengine.infrastructure.report.persistence.converter.ReportCategoryConverter;
import org.flowengine.infrastructure.report.persistence.mapper.ReportCategoryMapper;
import org.flowengine.infrastructure.report.persistence.po.ReportCategoryPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 报表分类仓储实现
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ReportCategoryRepositoryImpl implements ReportCategoryRepository {

    private final ReportCategoryMapper reportCategoryMapper;
    private final ReportCategoryConverter converter;

    @Override
    public Optional<ReportCategory> findById(Long categoryId) {
        ReportCategoryPO po = reportCategoryMapper.selectById(categoryId);
        return Optional.ofNullable(po).map(converter::toDomain);
    }

    @Override
    public Optional<ReportCategory> findByCode(String categoryCode) {
        ReportCategoryPO po = reportCategoryMapper.selectByCode(categoryCode);
        return Optional.ofNullable(po).map(converter::toDomain);
    }

    @Override
    public List<ReportCategory> findRootCategories() {
        List<ReportCategoryPO> poList = reportCategoryMapper.selectRootCategories();
        return converter.toDomainList(poList);
    }

    @Override
    public List<ReportCategory> findByParentId(Long parentId) {
        List<ReportCategoryPO> poList = reportCategoryMapper.selectByParentId(parentId);
        return converter.toDomainList(poList);
    }

    @Override
    public List<ReportCategory> findAll() {
        List<ReportCategoryPO> poList = reportCategoryMapper.selectList(null);
        return converter.toDomainList(poList);
    }

    @Override
    public List<ReportCategory> findTree() {
        List<ReportCategoryPO> poList = reportCategoryMapper.selectTree();
        return converter.toDomainList(poList);
    }

    @Override
    public ReportCategory save(ReportCategory category) {
        ReportCategoryPO po = converter.toPO(category);
        reportCategoryMapper.insert(po);
        log.debug("保存分类成功: id={}", po.getCategoryId());
        return converter.toDomain(po);
    }

    @Override
    public ReportCategory update(ReportCategory category) {
        ReportCategoryPO po = converter.toPO(category);
        reportCategoryMapper.updateById(po);
        log.debug("更新分类成功: id={}", po.getCategoryId());
        return converter.toDomain(po);
    }

    @Override
    public boolean deleteById(Long categoryId) {
        int rows = reportCategoryMapper.deleteById(categoryId);
        log.debug("删除分类: id={}, rows={}", categoryId, rows);
        return rows > 0;
    }

    @Override
    public boolean existsByName(String categoryName, Long parentId, Long excludeId) {
        int count = reportCategoryMapper.existsByName(categoryName, parentId, excludeId);
        return count > 0;
    }

    @Override
    public void updateReportCount(Long categoryId, Integer count) {
        ReportCategoryPO po = reportCategoryMapper.selectById(categoryId);
        if (po != null) {
            po.setReportCount(count);
            reportCategoryMapper.updateById(po);
        }
    }

    @Override
    public String getCategoryPath(Long categoryId) {
        return reportCategoryMapper.selectTreePathById(categoryId);
    }

    @Override
    public int getCategoryLevel(Long categoryId) {
        Integer level = reportCategoryMapper.selectLevelById(categoryId);
        return level != null ? level : 0;
    }
}