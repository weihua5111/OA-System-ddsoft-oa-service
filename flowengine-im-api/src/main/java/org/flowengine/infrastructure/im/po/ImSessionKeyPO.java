package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.im.domain.BaseEntity;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM Session Key PO for session key management
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("im_session_key")
public class ImSessionKeyPO extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** Session ID */
    private String sessionId;

    /** Session type */
    private String sessionType;

    /** User ID */
    private String userId;

    /** Peer user ID */
    private String peerUserId;

    /** Encrypted shared key for session */
    private String encryptedSharedKey;

    /** Key version */
    private Integer keyVersion;

    /** Is valid flag */
    private Boolean isValid;

    /** Expire time for key */
    private LocalDateTime expireTime;
}