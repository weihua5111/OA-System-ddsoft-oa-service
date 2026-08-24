package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 电子书章节PO
 */
@EqualsAndHashCode(callSuper = true)
@TableName("qs_ebook_chapter")
@KeySequence("qs_ebook_chapter_seq")
public class EbookChapterPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableField("ebook_id")
    private Long ebookId;

    @TableField("chapter_no")
    private Integer chapterNo;

    @TableField("title")
    private String title;

    @TableField("chapter_title")
    private String chapterTitle;

    @TableField("content")
    private String content;

    @TableField("chapter_content")
    private String chapterContent;

    @TableField("word_count")
    private Integer wordCount;

    @TableField("sort")
    private Integer sort;

    @TableField("file_path")
    private String filePath;

    @TableField("file_size")
    private String fileSize;

    @TableField("duration")
    private String duration;

    @TableField("chapter_order")
    private Integer chapterOrder;

    public Long getEbookId() {
        return ebookId;
    }

    public void setEbookId(Long ebookId) {
        this.ebookId = ebookId;
    }

    public Integer getChapterNo() {
        return chapterNo;
    }

    public void setChapterNo(Integer chapterNo) {
        this.chapterNo = chapterNo;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getChapterTitle() {
        return chapterTitle;
    }

    public void setChapterTitle(String chapterTitle) {
        this.chapterTitle = chapterTitle;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getChapterContent() {
        return chapterContent;
    }

    public void setChapterContent(String chapterContent) {
        this.chapterContent = chapterContent;
    }

    public Integer getWordCount() {
        return wordCount;
    }

    public void setWordCount(Integer wordCount) {
        this.wordCount = wordCount;
    }

    public Integer getSort() {
        return sort;
    }

    public void setSort(Integer sort) {
        this.sort = sort;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public String getFileSize() {
        return fileSize;
    }

    public void setFileSize(String fileSize) {
        this.fileSize = fileSize;
    }

    public String getDuration() {
        return duration;
    }

    public void setDuration(String duration) {
        this.duration = duration;
    }

    public Integer getChapterOrder() {
        return chapterOrder;
    }

    public void setChapterOrder(Integer chapterOrder) {
        this.chapterOrder = chapterOrder;
    }
}
