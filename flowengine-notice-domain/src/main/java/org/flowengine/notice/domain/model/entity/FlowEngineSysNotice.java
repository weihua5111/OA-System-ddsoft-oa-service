package org.flowengine.notice.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 站内信/消息通知实体
 * 表名 fe_oa_notice（独立于 RuoYi sys_notice，避免冲突）
 */
@Data
@Accessors(chain = true)
@TableName("fe_oa_notice")
public class FlowEngineSysNotice implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String userId;
    private String toUserId;
    private String content;
    private String moduleCode;
    private String functionCode;
    private String readFlag;
    private LocalDateTime readDate;
    private String contentUrl;
    private String appContentUrl;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;

    // --- 非持久化字段（用于 join 查询） ---
    private String userName;
    private String userPhoto;
    private String toUserName;
    private String moduleName;
    private String functionName;

    public Long getId() {
        return id;
    }

    /**
     * 20261212-chenweihua
     * 从消息 Map 构建待落库实体。刻意保留 String.valueOf 口径：
     * 缺键会落字符串 "null"（调用方须保证键齐全，见 SysNoticeChannelService 的 appContentUrl 注释）。
     */
    public static FlowEngineSysNotice fromMessage(Map<String, Object> msg, String userId) {
        FlowEngineSysNotice n = new FlowEngineSysNotice();
        n.setUserId(userId);
        n.setToUserId(String.valueOf(msg.get("toUserId")));
        n.setContent(String.valueOf(msg.get("content")));
        n.setModuleCode(String.valueOf(msg.get("moduleCode")));
        n.setFunctionCode(String.valueOf(msg.get("functionCode")));
        n.setReadFlag("0");
        n.setContentUrl(String.valueOf(msg.get("contentUrl")));
        n.setAppContentUrl(String.valueOf(msg.get("appContentUrl")));
        n.setCreateBy(userId);
        n.setCreateTime(LocalDateTime.now());
        n.setDelFlag("0");
        return n;
    }

    /** 已读补丁：只写 readFlag/readDate，其余字段保持 null 以免 updateById 覆盖 */
    public void markRead() {
        this.readFlag = "1";
        this.readDate = LocalDateTime.now();
    }

    /** 实时推送收件人判据：非 null 且非空串（空白串仍进入推送，由 Long.valueOf 拦截） */
    public boolean hasPushRecipient() {
        return toUserId != null && !toUserId.isEmpty();
    }

    /** IM 投递收件人判据：比推送多拦空白串与缺键落库的 "null" 串 */
    public boolean hasImRecipient() {
        return toUserId != null && !toUserId.isBlank() && !"null".equals(toUserId);
    }

    /** IM 标题缺省「系统通知」；msg 为 null 或 title 缺键/显式 null 都走缺省 */
    public static String resolveImTitle(Map<String, Object> msg) {
        Object titleObj = msg == null ? null : msg.get("title");
        return titleObj == null ? "系统通知" : String.valueOf(titleObj);
    }
}
