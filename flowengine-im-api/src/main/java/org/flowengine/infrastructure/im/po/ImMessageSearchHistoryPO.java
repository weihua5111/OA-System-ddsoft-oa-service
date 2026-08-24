package org.flowengine.infrastructure.im.po;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImMessageSearchHistoryPO {
    private Long id;
    private String searchId;
    private String userId;
    private String keyword;
    private String searchKeyword;
    private String searchType;
    private Integer resultCount;
    private Long searchDuration;
    private LocalDateTime searchTime;
    private LocalDateTime createTime;
    private String createBy;
    private String updateBy;

    public String getKeyword() {
        return keyword;
    }
}
