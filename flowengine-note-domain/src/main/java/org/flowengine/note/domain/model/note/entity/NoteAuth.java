package org.flowengine.note.domain.model.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteAuth entity - note access permissions
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NoteAuth {

    private static final long serialVersionUID = 1L;

    public NoteAuth() {
    }

    public NoteAuth(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** Note ID */
    private Long noteId;

    /** Access user ID */
    private Long accUserId;

    /** Access type: 0-read, 1-write, 2-share, 3-download */
    private String accType;

    /** Auth user ID (who grants permission) */
    private Long authUserId;

    /** Auth type: 0-grant, 1-revoke */
    private String authType;

    /** Create time */
    private LocalDateTime createTime;

    /** Access type constants */
    public static final String ACC_TYPE_READ = "0";
    public static final String ACC_TYPE_WRITE = "1";
    public static final String ACC_TYPE_SHARE = "2";
    public static final String ACC_TYPE_DOWNLOAD = "3";

    /** Auth type constants */
    public static final String AUTH_TYPE_GRANT = "0";
    public static final String AUTH_TYPE_REVOKE = "1";

    // 20261212-chenweihua 授权创建缺省收进实体：授权类型恒为授予，accType 原样透传不做白名单
    public void initForCreate(Long noteId, Long accUserId, String accType, Long authUserId) {
        this.noteId = noteId;
        this.accUserId = accUserId;
        this.accType = accType;
        this.authUserId = authUserId;
        this.authType = AUTH_TYPE_GRANT;
        this.createTime = LocalDateTime.now();
    }
}
