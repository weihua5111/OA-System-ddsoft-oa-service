package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * Office 在线编辑记录（application 与仓储端口之间传递的领域模型，不含持久化注解）。
 */
@Data
public class OfficeEditRecord {

    private Long fileId;

    private String fileName;

    private String fileExtension;

    private String documentKey;

    private String editMode;

    private String editorType;

    private LocalDateTime editStartTime;

    private LocalDateTime editEndTime;

    private Long userId;

    private String userName;

    private String editStatus;

    private Integer saveStatus;

    private Integer callbackStatus;

    private String errorMsg;
}
