package org.flowengine.ebook.domain.model.ebook.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 电子书文件
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Getter
@Setter
public class EbookFile extends AggregateRoot<EbookFile> {

    /**
     * 电子书ID
     */
    private String bookId;

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 文件路径
     */
    private String filePath;

    /**
     * 文件大小
     */
    private Long fileSize;

    /**
     * 文件类型（pdf/epub/mobi等）
     */
    private String fileType;

    /**
     * 排序号
     */
    private Integer sortOrder;

    public EbookFile() {
        super();
        initAggregate(null);
        this.sortOrder = 0;
    }

    public EbookFile(String fileName, String filePath, String fileType) {
        this();
        this.fileName = fileName;
        this.filePath = filePath;
        this.fileType = fileType;
    }

    @Override
    public void applyEvent(DomainEvent event) {
    }

    @Override
    protected Class<EbookFile> getType() {
        return EbookFile.class;
    }
}