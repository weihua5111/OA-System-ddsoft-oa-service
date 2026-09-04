package org.flowengine.admin.infrastructure.library.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.admin.domain.model.library.entity.EbookPO;
import org.flowengine.admin.domain.model.library.repository.EbookRepository;
import org.flowengine.admin.infrastructure.library.mapper.EbookMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 电子书仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class EbookRepositoryAdapter implements EbookRepository {

    private final EbookMapper ebookMapper;

    @Override
    public Optional<EbookPO> findById(Long id) {
        EbookPO entity = ebookMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public Optional<EbookPO> findByEbookCode(String ebookCode) {
        LambdaQueryWrapper<EbookPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookPO::getEbookCode, ebookCode);
        EbookPO entity = ebookMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<EbookPO> findAll() {
        LambdaQueryWrapper<EbookPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(EbookPO::getCreateTime);
        return ebookMapper.selectList(wrapper);
    }

    @Override
    public List<EbookPO> findAllPublished() {
        LambdaQueryWrapper<EbookPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookPO::getStatus, EbookPO.STATUS_PUBLISHED);
        wrapper.orderByDesc(EbookPO::getCreateTime);
        return ebookMapper.selectList(wrapper);
    }

    @Override
    public List<EbookPO> findByCategory(String category) {
        LambdaQueryWrapper<EbookPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookPO::getCategory, category);
        wrapper.orderByDesc(EbookPO::getCreateTime);
        return ebookMapper.selectList(wrapper);
    }

    @Override
    public Long save(EbookPO entity) {
        ebookMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean updateById(EbookPO entity) {
        return ebookMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return ebookMapper.deleteById(id) > 0;
    }

    @Override
    public boolean incrementViewCount(Long id) {
        EbookPO entity = ebookMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setViewCount(entity.getViewCount() == null ? 1 : entity.getViewCount() + 1);
        return ebookMapper.updateById(entity) > 0;
    }

    @Override
    public boolean incrementReadCount(Long id) {
        EbookPO entity = ebookMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setReadCount(entity.getReadCount() == null ? 1 : entity.getReadCount() + 1);
        return ebookMapper.updateById(entity) > 0;
    }

    @Override
    public boolean incrementDownloadCount(Long id) {
        EbookPO entity = ebookMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setDownloadCount(entity.getDownloadCount() == null ? 1 : entity.getDownloadCount() + 1);
        return ebookMapper.updateById(entity) > 0;
    }

    @Override
    public boolean updateScore(Long id, Double score, Integer scoreCount) {
        EbookPO entity = ebookMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setScore(score);
        entity.setScoreCount(scoreCount);
        return ebookMapper.updateById(entity) > 0;
    }

    @Override
    public boolean updateChapterCount(Long id, Integer chapterCount) {
        EbookPO entity = ebookMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setChapterCount(chapterCount);
        return ebookMapper.updateById(entity) > 0;
    }

    @Override
    public IPage<EbookPO> queryPage(Page<EbookPO> page, String ebookCode, String ebookName, String author,
                                     String category, String status, String accessLevel, Integer isFree,
                                     LocalDateTime startTime, LocalDateTime endTime) {
        LambdaQueryWrapper<EbookPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StringUtils.isNotBlank(ebookCode), EbookPO::getEbookCode, ebookCode)
               .like(StringUtils.isNotBlank(ebookName), EbookPO::getEbookName, ebookName)
               .like(StringUtils.isNotBlank(author), EbookPO::getAuthor, author)
               .eq(StringUtils.isNotBlank(category), EbookPO::getCategory, category)
               .eq(StringUtils.isNotBlank(status), EbookPO::getStatus, status)
               .eq(StringUtils.isNotBlank(accessLevel), EbookPO::getAccessLevel, accessLevel)
               .eq(isFree != null, EbookPO::getIsFree, isFree)
               .ge(startTime != null, EbookPO::getCreateTime, startTime)
               .le(endTime != null, EbookPO::getCreateTime, endTime)
               .orderByDesc(EbookPO::getCreateTime);
        return ebookMapper.selectPage(page, wrapper);
    }

    @Override
    public boolean checkCodeUnique(String ebookCode, Long excludeId) {
        LambdaQueryWrapper<EbookPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookPO::getEbookCode, ebookCode)
               .ne(excludeId != null, EbookPO::getId, excludeId);
        return ebookMapper.selectCount(wrapper) == 0;
    }
}
