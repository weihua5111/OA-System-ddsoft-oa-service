package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.MarketLibraryBo;
import org.flowengine.market.admin.domain.bo.MarketLibraryDocBo;
import org.flowengine.market.admin.domain.entity.MarketLibrary;
import org.flowengine.market.admin.domain.entity.MarketLibraryDoc;
import org.flowengine.market.admin.mapper.MarketLibraryDocMapper;
import org.flowengine.market.admin.mapper.MarketLibraryMapper;
import org.flowengine.market.admin.service.IMarketLibraryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 文库 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketLibraryServiceImpl implements IMarketLibraryService {

    private final MarketLibraryMapper libraryMapper;
    private final MarketLibraryDocMapper docMapper;

    @Override
    public IPage<MarketLibrary> queryPageList(MarketLibraryBo bo) {
        LambdaQueryWrapper<MarketLibrary> wrapper = new LambdaQueryWrapper<>();
        if (bo.getName() != null && !bo.getName().isBlank()) {
            wrapper.like(MarketLibrary::getName, bo.getName());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(MarketLibrary::getStatus, bo.getStatus());
        }
        wrapper.orderByDesc(MarketLibrary::getCreateTime);
        Page<MarketLibrary> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return libraryMapper.selectPage(page, wrapper);
    }

    @Override
    public MarketLibrary getById(String id) {
        return libraryMapper.selectById(id);
    }

    @Override
    public Boolean insert(MarketLibraryBo bo) {
        MarketLibrary entity = new MarketLibrary();
        entity.setName(bo.getName());
        entity.setDescription(bo.getDescription());
        entity.setCoverImage(bo.getCoverImage());
        entity.setModuleId(bo.getModuleId());
        entity.setColumnId(bo.getColumnId());
        entity.setClassId(bo.getClassId());
        entity.setTags(bo.getTags());
        entity.setStatus(bo.getStatus() != null ? bo.getStatus() : 1);
        entity.setDocCount(0);
        entity.setDownloadCount(0);
        entity.setCreateBy(getUsername());
        return libraryMapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(MarketLibraryBo bo) {
        MarketLibrary entity = libraryMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setName(bo.getName());
        entity.setDescription(bo.getDescription());
        entity.setCoverImage(bo.getCoverImage());
        entity.setModuleId(bo.getModuleId());
        entity.setColumnId(bo.getColumnId());
        entity.setClassId(bo.getClassId());
        entity.setTags(bo.getTags());
        entity.setStatus(bo.getStatus());
        entity.setUpdateBy(getUsername());
        return libraryMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return libraryMapper.deleteById(id) > 0;
    }

    @Override
    public IPage<MarketLibraryDoc> queryDocPageList(String libraryId, MarketLibraryDocBo bo) {
        LambdaQueryWrapper<MarketLibraryDoc> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketLibraryDoc::getLibraryId, libraryId);
        if (bo.getTitle() != null && !bo.getTitle().isBlank()) {
            wrapper.like(MarketLibraryDoc::getTitle, bo.getTitle());
        }
        if (bo.getDocType() != null && !bo.getDocType().isBlank()) {
            wrapper.eq(MarketLibraryDoc::getDocType, bo.getDocType());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(MarketLibraryDoc::getStatus, bo.getStatus());
        }
        wrapper.orderByDesc(MarketLibraryDoc::getCreateTime);
        Page<MarketLibraryDoc> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return docMapper.selectPage(page, wrapper);
    }

    @Override
    public MarketLibraryDoc getDocById(String docId) {
        return docMapper.selectById(docId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean insertDoc(MarketLibraryDocBo bo) {
        MarketLibraryDoc entity = new MarketLibraryDoc();
        entity.setLibraryId(bo.getLibraryId());
        entity.setTitle(bo.getTitle());
        entity.setDescription(bo.getDescription());
        entity.setDocType(bo.getDocType());
        entity.setFilePath(bo.getFilePath());
        entity.setFileSize(bo.getFileSize());
        entity.setPreviewPath(bo.getPreviewPath());
        entity.setDownloadPoints(bo.getDownloadPoints());
        entity.setPageCount(bo.getPageCount());
        entity.setUserId(getUserId());
        entity.setUserName(getUsername());
        entity.setStatus(bo.getStatus() != null ? bo.getStatus() : 1);
        entity.setDownloadCount(0);
        entity.setPreviewCount(0);
        entity.setCreateBy(getUsername());
        boolean result = docMapper.insert(entity) > 0;
        if (result) {
            libraryMapper.incrementDocCount(bo.getLibraryId());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteDocById(String docId) {
        MarketLibraryDoc doc = docMapper.selectById(docId);
        if (doc == null) {
            return false;
        }
        boolean result = docMapper.deleteById(docId) > 0;
        if (result) {
            libraryMapper.decrementDocCount(doc.getLibraryId());
        }
        return result;
    }

    @Override
    public Boolean downloadDoc(String docId) {
        MarketLibraryDoc doc = docMapper.selectById(docId);
        if (doc == null) {
            return false;
        }
        docMapper.incrementDownloadCount(docId);
        libraryMapper.incrementDownloadCount(doc.getLibraryId());
        return true;
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }

    private Long getUserId() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return 1L;
        }
    }
}
