package org.flowengine.workflow.domain.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 文档编辑器印章领域模型（对应 fe_wf_instinfo_ueditor_stamp 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：InstinfoUeditorService 从直连 infrastructure
 * InstinfoUeditorStampMapper/InstinfoUeditorStampPO 改为走
 * {@code InstinfoUeditorStampRepository} 端口后，PO 不再出 infrastructure。
 * 字段与 {@code InstinfoUeditorStampPO} 逐字同名同序（含 width/height/rotation 等
 * 印章版式字段），因为 {@code getStampList} 的返回值会被 Controller 转 VO 交给前端，
 * 改名即破坏 JSON 契约。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstinfoUeditorStamp {

    /** 主键 */
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 对象ID */
    private String objectId;

    /** 主键ID */
    private String mainKeyId;

    /** 印章类型 */
    private String stampType;

    /** 印章URL */
    private String stampUrl;

    /** 印章X坐标 */
    private Double positionX;

    /** 印章Y坐标 */
    private Double positionY;

    /** 印章宽度 */
    private Double width;

    /** 印章高度 */
    private Double height;

    /** 旋转角度 */
    private Double rotation;

    /** 签署人 */
    private String signer;

    /** 签署时间 */
    private LocalDateTime signTime;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
