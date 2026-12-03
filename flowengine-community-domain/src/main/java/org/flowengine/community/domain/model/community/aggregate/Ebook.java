package org.flowengine.community.domain.model.community.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/** Ebook（domain 模型，字段严格对齐 EbookPO）。 */

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Ebook {

    private Long id;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    private String title;
    private String author;
    private String publisher;
    private LocalDateTime publishDate;
    private String isbn;
    private String coverUrl;
    private String summary;
    private String category;
    private String tags;
    private Integer viewCount;
    private Integer favoriteCount;
    private Integer readCount;
    private String fileUrl;
    private Long fileSize;
    private String status;
    private String publicFlag;
    private String columnId;
    private String classId;
    private String subtitle;
    private String coverImage;
    private String moduleId;
    private String userId;
    private String userName;

    /** 兼容原 EbookPO 的 description 别名（实际持久化到 summary 列）。 */
    public String getDescription() {
        return summary;
    }

    public void setDescription(String description) {
        this.summary = description;
    }
}
