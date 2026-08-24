package org.flowengine.ebook.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.ebook.domain.model.ebook.aggregate.EbookRead;
import org.flowengine.ebook.domain.repository.EbookReadRepository;
import org.flowengine.ebook.domain.repository.EbookRepository;
import org.springframework.stereotype.Service;

/**
 * 阅读记录领域服务
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EBookReadDomainService {

    private final EbookReadRepository readRepository;
    private final EbookRepository ebookRepository;

    /**
     * 记录阅读
     */
    public EbookRead recordRead(String bookId, String userId) {
        EbookRead read = new EbookRead(bookId, userId);
        readRepository.save(read);

        // 增加电子书的阅读量
        var ebook = ebookRepository.findById(bookId);
        ebook.ifPresent(book -> {
            book.incrementReadCount();
            ebookRepository.save(book);
        });

        log.info("记录阅读成功: {} 用户: {}", bookId, userId);
        return read;
    }

    /**
     * 更新阅读进度
     */
    public void updateReadProgress(String readId, Integer progress, String operator) {
        EbookRead read = readRepository.findById(readId)
                .orElseThrow(() -> new IllegalArgumentException("阅读记录不存在"));

        read.updateProgress(progress, operator);
        readRepository.save(read);
        log.info("更新阅读进度成功: {}", readId);
    }

    /**
     * 获取用户的阅读历史
     */
    public java.util.List<EbookRead> getUserReadHistory(String userId) {
        return readRepository.findByUserId(userId);
    }
}