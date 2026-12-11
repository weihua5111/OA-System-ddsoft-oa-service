package org.flowengine.note.domain.model.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * NoteShare entity - note sharing records
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NoteShare {

    private static final long serialVersionUID = 1L;

    public NoteShare() {
    }

    public NoteShare(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** Note ID */
    private Long noteId;

    /** Share target (user ID or group ID) */
    private String noteSharePeople;

    /** Share object type: 0-user, 1-group */
    private String noteShareObjType;

    /** Share auth: 0-read, 1-write, 2-share, 3-download, 4-creator */
    private String noteShareAuth;

    /** Access URL (app) */
    private String noteAccAppUrl;

    /** Access URL (PC) */
    private String noteAccPcUrl;

    /** Share token (unique) */
    private String shareToken;

    /** Expire time */
    private LocalDateTime expireTime;

    /** View count */
    private Integer viewCount;

    /** Create time */
    private LocalDateTime createTime;

    /** Auth type constants */
    public static final String AUTH_READ = "0";
    public static final String AUTH_WRITE = "1";
    public static final String AUTH_SHARE = "2";
    public static final String AUTH_DOWNLOAD = "3";
    public static final String AUTH_CREATOR = "4";

    /** Share object type constants */
    public static final String OBJ_TYPE_USER = "0";
    public static final String OBJ_TYPE_GROUP = "1";

    /**
     * Check if read permission
     */
    public boolean hasReadPermission() {
        return AUTH_READ.equals(noteShareAuth) || AUTH_WRITE.equals(noteShareAuth) 
            || AUTH_SHARE.equals(noteShareAuth) || AUTH_DOWNLOAD.equals(noteShareAuth)
            || AUTH_CREATOR.equals(noteShareAuth);
    }

    /**
     * Check if write permission
     */
    public boolean hasWritePermission() {
        return AUTH_WRITE.equals(noteShareAuth) || AUTH_CREATOR.equals(noteShareAuth);
    }

    /**
     * Check if share permission
     */
    public boolean hasSharePermission() {
        return AUTH_SHARE.equals(noteShareAuth) || AUTH_CREATOR.equals(noteShareAuth);
    }

    /**
     * Check if download permission
     */
    public boolean hasDownloadPermission() {
        return AUTH_DOWNLOAD.equals(noteShareAuth) || AUTH_CREATOR.equals(noteShareAuth);
    }

    /**
     * Check if creator
     */
    public boolean isCreator() {
        return AUTH_CREATOR.equals(noteShareAuth);
    }

    /**
     * Increment view count
     */
    public void incrementViewCount() {
        this.viewCount = (this.viewCount == null ? 0 : this.viewCount) + 1;
    }

    // 20261212-chenweihua 分享创建缺省与令牌生成收进实体；权限/对象类型 null 才落缺省，显式值原样保留
    public void initForCreate(Long noteId, String sharePeople, String shareAuth, String objType) {
        this.noteId = noteId;
        this.noteSharePeople = sharePeople;
        this.noteShareAuth = shareAuth != null ? shareAuth : AUTH_READ;
        this.noteShareObjType = objType != null ? objType : OBJ_TYPE_USER;
        this.shareToken = newShareToken();
        this.viewCount = 0;
        this.createTime = LocalDateTime.now();
    }

    public static String newShareToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
