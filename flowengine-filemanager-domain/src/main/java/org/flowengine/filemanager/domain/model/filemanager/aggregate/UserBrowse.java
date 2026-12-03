package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/**
 * UserBrowse（domain 模型）。
 *
 * <p>字段严格对齐 infrastructure 的 FeUserBrowsePO，保证直接序列化时 JSON 形状不变。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserBrowse {

    public static final String BROWSE_TYPE_FILE = "file";
    public static final String BROWSE_TYPE_FOLDER = "folder";
    public static final String BROWSE_TYPE_LIBRARY = "library";
    public static final String DEVICE_TYPE_PC = "pc";
    public static final String DEVICE_TYPE_MOBILE = "mobile";
    public static final String DEVICE_TYPE_TABLET = "tablet";

    private Long id;
    private String userId;
    private String browseType;
    private Long browseId;
    private LocalDateTime browseTime;
    private String ipAddress;
    private String deviceType;
    private String userAgent;
    private Integer browseDuration;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}
