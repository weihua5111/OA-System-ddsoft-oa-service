package org.flowengine.ebook.domain.model.ebook.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 电子书聚合根
 * <p>
 * 管理电子书的整体信息和文件列表
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Getter
@Setter
public class Ebook extends AggregateRoot<Ebook> {

    /**
     * 书名
     */
    private String title;

    /**
     * 副标题
     */
    private String subTitle;

    /**
     * 封面图路径
     */
    private String coverPath;

    /**
     * 模块ID
     */
    private String moduleId;

    /**
     * 栏目ID
     */
    private String columnId;

    /**
     * 分类ID
     */
    private String categoryId;

    /**
     * 电子书内容简介
     */
    private String description;

    /**
     * 阅读链接
     */
    private String url;

    /**
     * 阅读量
     */
    private Integer readCount;

    /**
     * 是否公开（0-不公开 1-公开）
     */
    private String publicFlag;

    /**
     * 电子书文件列表
     */
    private List<EbookFile> files = new ArrayList<>();

    /**
     * 创建者
     */
    private String createBy;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    private String updateBy;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    public Ebook() {
        super();
        this.readCount = 0;
        this.publicFlag = "1";
    }

    public Ebook(String title, String categoryId) {
        this();
        this.title = title;
        this.categoryId = categoryId;
    }

    /**
     * 增加阅读量
     */
    public void incrementReadCount() {
        this.readCount = (this.readCount == null ? 0 : this.readCount) + 1;
    }

    /**
     * 设置公开状态
     */
    public void setPublic(String publicFlag, String operator) {
        this.publicFlag = publicFlag;
        this.updateAggregate(operator);
    }

    /**
     * 添加文件
     */
    public void addFile(EbookFile file) {
        file.setSortOrder(files.size() + 1);
        this.files.add(file);
    }

    /**
     * 移除文件
     */
    public void removeFile(String fileId) {
        this.files.removeIf(f -> f.getId().equals(fileId));
        reindexFiles();
    }

    private void reindexFiles() {
        for (int i = 0; i < files.size(); i++) {
            files.get(i).setSortOrder(i + 1);
        }
    }

    /**
     * 是否可被游客访问
     */
    public boolean isPublicAccessible() {
        return "1".equals(this.publicFlag);
    }

    @Override
    public void applyEvent(DomainEvent event) {
    }

    @Override
    protected Class<Ebook> getType() {
        return Ebook.class;
    }
}