package org.flowengine.note.domain.model.note.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * NoteRecord entity - note operation records
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class NoteRecord {

    private static final long serialVersionUID = 1L;

    public NoteRecord() {
    }

    public NoteRecord(Long id) {
        this.id = id;
    }

    /** Primary key */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** Note ID */
    private Long noteId;

    /** Access driver (app, pc, etc.) */
    private String accDriver;

    /** Access IP */
    private String accIp;

    /** Record type: 1-create, 2-view, 3-share, 4-download, 5-modify, 6-add-auth, 7-delete-auth, 8-update-auth, 9-add-tag, 10-delete-tag */
    private String recordType;

    /** Record info/description */
    private String recordInfo;

    /** User ID */
    private Long userId;

    /** Create time */
    private LocalDateTime createTime;

    /** Record type constants */
    public static final String TYPE_CREATE = "1";
    public static final String TYPE_VIEW = "2";
    public static final String TYPE_SHARE = "3";
    public static final String TYPE_DOWNLOAD = "4";
    public static final String TYPE_MODIFY = "5";
    public static final String TYPE_ADD_AUTH = "6";
    public static final String TYPE_DELETE_AUTH = "7";
    public static final String TYPE_UPDATE_AUTH = "8";
    public static final String TYPE_ADD_TAG = "9";
    public static final String TYPE_DELETE_TAG = "10";

    /** Access driver constants */
    public static final String DRIVER_APP = "app";
    public static final String DRIVER_PC = "pc";
    public static final String DRIVER_WEB = "web";
}
