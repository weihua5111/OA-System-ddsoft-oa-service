package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 草稿保存结果VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "草稿保存结果VO")
@Data
public class SaveDraftResultVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 是否成功
     */
    @Schema(description = "是否成功")
    private Boolean success;

    /**
     * 流程实例ID
     */
    @Schema(description = "流程实例ID")
    private String instId;

    /**
     * 草稿版本号
     */
    @Schema(description = "草稿版本号")
    private Integer draftVersion;

    /**
     * 消息
     */
    @Schema(description = "消息")
    private String message;

    /**
     * 保存时间
     */
    @Schema(description = "保存时间戳")
    private Long saveTime;

    public static SaveDraftResultVO success(String instId, Integer draftVersion) {
        SaveDraftResultVO vo = new SaveDraftResultVO();
        vo.setSuccess(true);
        vo.setInstId(instId);
        vo.setDraftVersion(draftVersion);
        vo.setMessage("草稿保存成功");
        vo.setSaveTime(System.currentTimeMillis());
        return vo;
    }

    public static SaveDraftResultVO fail(String message) {
        SaveDraftResultVO vo = new SaveDraftResultVO();
        vo.setSuccess(false);
        vo.setMessage(message);
        vo.setSaveTime(System.currentTimeMillis());
        return vo;
    }

    /**
     * 20260724-新增：部分成功（Flowable 变量写失败，但草稿整体可接受）
     *
     * 典型场景：草稿实例的 execution 已被 Flowable 引擎级联清理（流程结束 / 驳回到起点），
     *          但 fe_wf_inst_info 记录还在。此时 setVariable 失败是预期的，不影响业务。
     *
     * @param instId       流程实例 ID
     * @param written      成功写入的变量数
     * @param failed       失败的变量数
     */
    public static SaveDraftResultVO partial(String instId, Integer written, Integer failed) {
        SaveDraftResultVO vo = new SaveDraftResultVO();
        vo.setSuccess(true);   // 整体算成功（主数据已在业务表）
        vo.setInstId(instId);
        vo.setDraftVersion(written);
        vo.setMessage(String.format("草稿保存完成（部分成功：变量写入 %d/%d 失败，可能是流程已结束或实例不存在，属正常降级）", failed, written + failed));
        vo.setSaveTime(System.currentTimeMillis());
        return vo;
    }
}
