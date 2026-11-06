package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息文章操作日志 VO
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息文章操作日志")
public class InfoArticleLogVO {

    /** 日志ID */
    private Long id;

    /** 操作类型：publish 新建 / update 编辑 / audit 审核 / delete 删除 */
    private String operation;

    /** 操作人ID */
    private String operatorId;

    /** 操作人姓名 */
    private String operatorName;

    /** 操作时间（yyyy-MM-dd HH:mm:ss） */
    private String operateTime;

    /** 审核结果：1 通过 / 2 不通过，仅审核日志有值 */
    private String auditStatus;

    /** 审核意见，仅审核日志有值 */
    private String auditRemark;

    /** 操作补充说明 */
    private String detail;
}
