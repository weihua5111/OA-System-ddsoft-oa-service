package org.flowengine.ebook.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.ebook.domain.model.ebook.aggregate.Ebook;
import org.flowengine.ebook.domain.repository.EbookRepository;
import org.springframework.stereotype.Service;

/**
 * 电子书领域服务
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EBookDomainService {

    private final EbookRepository ebookRepository;

    /**
     * 创建电子书
     */
    public Ebook createEBook(String title, String categoryId, String description) {
        Ebook ebook = new Ebook(title, categoryId);
        ebook.setDescription(description);
        ebookRepository.save(ebook);
        log.info("创建电子书成功: {}", ebook.getId());
        return ebook;
    }

    /**
     * 上架电子书
     */
    public void publishEBook(String bookId, String operator) {
        Ebook ebook = ebookRepository.findById(bookId)
                .orElseThrow(() -> new IllegalArgumentException("电子书不存在: " + bookId));

        ebook.setPublic("1", operator);
        ebookRepository.save(ebook);
        log.info("上架电子书成功: {}", bookId);
    }

    /**
     * 下架电子书
     */
    public void unpublishEBook(String bookId, String operator) {
        Ebook ebook = ebookRepository.findById(bookId)
                .orElseThrow(() -> new IllegalArgumentException("电子书不存在: " + bookId));

        ebook.setPublic("0", operator);
        ebookRepository.save(ebook);
        log.info("下架电子书成功: {}", bookId);
    }

    /**
     * 获取电子书详情
     */
    public Ebook getEBookWithFiles(String bookId) {
        return ebookRepository.findById(bookId)
                .orElseThrow(() -> new IllegalArgumentException("电子书不存在: " + bookId));
    }

    /**
     * 搜索电子书
     */
    public java.util.List<Ebook> searchEBooks(String keyword) {
        return ebookRepository.searchByTitle(keyword);
    }
}