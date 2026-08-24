package org.flowengine.ebook.infrastructure.persistence.converter;

import org.flowengine.ebook.domain.model.ebook.aggregate.*;
import org.flowengine.ebook.infrastructure.persistence.po.*;

/**
 * 电子书领域转换器
 */
public class EbookConverter {

    public static Ebook toDomain(EbookPO po) {
        if (po == null) return null;
        Ebook domain = new Ebook();
        domain.setId(Long.parseLong(po.getId()));
        domain.setTitle(po.getTitle());
        domain.setSubTitle(po.getSubTitle());
        domain.setCoverPath(po.getCoverPath());
        domain.setModuleId(po.getModuleId());
        domain.setColumnId(po.getColumnId());
        domain.setCategoryId(po.getCategoryId());
        domain.setDescription(po.getDescription());
        domain.setUrl(po.getUrl());
        domain.setReadCount(po.getReadCount());
        domain.setPublicFlag(po.getPublicFlag());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    public static EbookPO toPO(Ebook domain) {
        if (domain == null) return null;
        EbookPO po = new EbookPO();
        if (domain.getId() != null) {
            po.setId(domain.getId().toString());
        }
        po.setTitle(domain.getTitle());
        po.setSubTitle(domain.getSubTitle());
        po.setCoverPath(domain.getCoverPath());
        po.setModuleId(domain.getModuleId());
        po.setColumnId(domain.getColumnId());
        po.setCategoryId(domain.getCategoryId());
        po.setDescription(domain.getDescription());
        po.setUrl(domain.getUrl());
        po.setReadCount(domain.getReadCount());
        po.setPublicFlag(domain.getPublicFlag());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }

    public static EbookFile toDomain(EbookFilePO po) {
        if (po == null) return null;
        EbookFile domain = new EbookFile();
        domain.setId(Long.parseLong(po.getId()));
        domain.setBookId(po.getBookId());
        domain.setFileName(po.getFileName());
        domain.setFilePath(po.getFilePath());
        domain.setFileSize(po.getFileSize());
        domain.setFileType(po.getFileType());
        domain.setSortOrder(po.getSortOrder());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    public static EbookFilePO toPO(EbookFile domain) {
        if (domain == null) return null;
        EbookFilePO po = new EbookFilePO();
        if (domain.getId() != null) {
            po.setId(domain.getId().toString());
        }
        po.setBookId(domain.getBookId());
        po.setFileName(domain.getFileName());
        po.setFilePath(domain.getFilePath());
        po.setFileSize(domain.getFileSize());
        po.setFileType(domain.getFileType());
        po.setSortOrder(domain.getSortOrder());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }

    public static EbookRead toDomain(EbookReadPO po) {
        if (po == null) return null;
        EbookRead domain = new EbookRead();
        domain.setId(Long.parseLong(po.getId()));
        domain.setBookId(po.getBookId());
        domain.setUserId(po.getUserId());
        domain.setReadTime(po.getReadTime());
        domain.setProgress(po.getProgress());
        domain.setDuration(po.getDuration());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    public static EbookReadPO toPO(EbookRead domain) {
        if (domain == null) return null;
        EbookReadPO po = new EbookReadPO();
        if (domain.getId() != null) {
            po.setId(domain.getId().toString());
        }
        po.setBookId(domain.getBookId());
        po.setUserId(domain.getUserId());
        po.setReadTime(domain.getReadTime());
        po.setProgress(domain.getProgress());
        po.setDuration(domain.getDuration());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }

    public static EbookReview toDomain(EbookReviewPO po) {
        if (po == null) return null;
        EbookReview domain = new EbookReview();
        domain.setId(Long.parseLong(po.getId()));
        domain.setBookId(po.getBookId());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setRating(po.getRating());
        domain.setContent(po.getContent());
        domain.setLikeCount(po.getLikeCount());
        domain.setAnonymous(po.getAnonymous());
        domain.setReplyCount(po.getReplyCount());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    public static EbookReviewPO toPO(EbookReview domain) {
        if (domain == null) return null;
        EbookReviewPO po = new EbookReviewPO();
        if (domain.getId() != null) {
            po.setId(domain.getId().toString());
        }
        po.setBookId(domain.getBookId());
        po.setUserId(domain.getUserId());
        po.setUserName(domain.getUserName());
        po.setRating(domain.getRating());
        po.setContent(domain.getContent());
        po.setLikeCount(domain.getLikeCount());
        po.setAnonymous(domain.getAnonymous());
        po.setReplyCount(domain.getReplyCount());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }
}