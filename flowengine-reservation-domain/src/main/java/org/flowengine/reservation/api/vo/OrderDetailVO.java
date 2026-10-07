package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 预约单详情出参（进度 + 时间轴 + 表单快照 + 可执行动作）。
 * 20261007-chenweihua：字段与前端 {@code Api.Reservation.OrderDetail} 对应。
 *
 * <p><b>actions 由后端算好而不是前端判断</b>：能不能受理、能不能改约取决于
 * 服务配置（九项开关 + 规则表）与当前状态，前端若自己判就得把整套配置拉下来再实现一遍规则，
 * 两边迟早不一致；表现为「按钮显示了但点了报错」。
 *
 * <p>内部类放在本类里而不各建文件：它们只服务于详情页，
 * 拆出去会让「详情页改一个字段要开四个文件」，而它们的生命周期与详情页完全一致。
 */
@Data
@Accessors(chain = true)
@Schema(description = "预约单详情")
public class OrderDetailVO extends OrderVO {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "进度节点，已按服务开关裁剪")
    private List<Step> steps;

    @Schema(description = "全链路轨迹")
    private List<Trace> traces;

    @Schema(description = "当前可执行动作")
    private List<Action> actions;

    @Schema(description = "申请表单快照")
    private FormSnapshot applyFormSnapshot;

    @Schema(description = "服务表单快照")
    private FormSnapshot serviceFormSnapshot;

    @Schema(description = "凭证信息，qrMode 决定渲染方式")
    private Map<String, Object> credential;

    @Schema(description = "取消原因")
    private String cancelReason;

    @Schema(description = "驳回原因")
    private String rejectReason;

    @Schema(description = "服务记录与结果")
    private FulfillVO fulfill;

    /** 进度节点 */
    @Data
    @Accessors(chain = true)
    @Schema(description = "进度节点")
    public static class Step implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "节点键")
        private String key;

        @Schema(description = "节点名称")
        private String label;

        @Schema(description = "done 已完成 / current 进行中 / pending 未开始")
        private String status;

        @Schema(description = "完成时间")
        private String time;
    }

    /** 轨迹条目 */
    @Data
    @Accessors(chain = true)
    @Schema(description = "轨迹条目")
    public static class Trace implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "动作码")
        private String action;

        @Schema(description = "状态名")
        private String statusLabel;

        @Schema(description = "操作人")
        private String operator;

        @Schema(description = "发生时间")
        private String time;

        @Schema(description = "备注/原因")
        private String remark;
    }

    /** 可执行动作 */
    @Data
    @Accessors(chain = true)
    @Schema(description = "可执行动作")
    public static class Action implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "动作码")
        private String action;

        @Schema(description = "按钮文案")
        private String label;

        @Schema(description = "是否主按钮")
        private Boolean primary;
    }

    /** 表单快照 */
    @Data
    @Accessors(chain = true)
    @Schema(description = "表单快照")
    public static class FormSnapshot implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "form-create rule 数组")
        private List<Object> rules;

        @Schema(description = "表单值")
        private Map<String, Object> values;
    }
}
