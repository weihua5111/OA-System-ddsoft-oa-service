package org.flowengine.form.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 应用聚合根
 *
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_app")
public class App implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    /** 唯一标识 */
    private String uuid;

    /** 应用名称 */
    private String appName;

    /** 应用简介 */
    private String appNoun;

    /** 来源 */
    private String source;

    /** 链接类型 */
    private String linkType;

    /** 链接路径 */
    private String linkUrl;

    /** 打开方式 */
    private String openMode;

    /** 表单ID */
    private String tableFormId;

    /** 数据选择器ID */
    private String dataSelectorId;

    /** 业务流程ID */
    private String busFlowId;

    /** 业务流程步骤ID */
    private String busFlowStepId;

    /** Web图标 */
    private String webIcon;

    /** App图标 */
    private String appIcon;

    /** 应用分类ID */
    private String appGroup;

    /** 角标路径 */
    private String subscriptUrl;

    /** App显示状态 */
    private Integer appShowStatus;

    /** 排序号 */
    private Integer sortNo;

    /** 菜单ID */
    private String menuId;

    /** 流程模型ID */
    private String modelId;

    /** 流程打开方式 */
    private String oaOpenType;

    /** 应用说明 */
    private String appDescription;

    /** 价格 */
    private BigDecimal price;

    /** 是否试用 */
    private Integer isTrial;

    /** 试用天数 */
    private Integer trialDay;

    /** 试用版本 */
    private String trialVesion;

    /** 电脑截图 */
    private String computerIcon;

    /** 手机截图 */
    private String phoneIcon;

    /** 平板截图 */
    private String tableIcon;

    /** 弹窗高度 */
    private String popUpHeight;

    /** 弹窗宽度 */
    private String popUpWidth;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;

    private String remark;

    /** 角标数（非数据库字段） */
    @TableField(exist = false)
    private Integer num;

    // 20261212-chenweihua 角标判定收进实体：原先三处同构「bussProcess + busFlowId 非空白」谓词收成单一真源。
    // 空白口径逐字复刻 hutool 5.8.48 StrUtil.isBlank（CharUtil.isBlankChar 的 9 个判据），
    // 不引 hutool 进领域层；AppTest 用全字符表对照 StrUtil 锁住等价性，hutool 升级时该测试会先红。
    /**
     * 是否参与流程待办角标统计：链接类型为 bussProcess 且业务流程 ID 非空白。
     */
    public boolean hasProcessBadge() {
        return "bussProcess".equals(this.linkType) && !isBlank(this.busFlowId);
    }

    /**
     * 按批量待办数落角标：参与统计的取对应流程计数（缺失落 0），其余恒 0。
     * 计数按 intValue() 截断（存量语义，前端角标只展示 int）。
     */
    public void applyBadgeCount(Map<String, Long> badgeCounts) {
        if (hasProcessBadge()) {
            this.num = badgeCounts.getOrDefault(this.busFlowId, 0L).intValue();
        } else {
            this.num = 0;
        }
    }

    private static boolean isBlank(String text) {
        if (text == null || text.isEmpty()) {
            return true;
        }
        for (int i = 0; i < text.length(); i++) {
            if (!isBlankChar(text.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isBlankChar(char c) {
        return Character.isWhitespace(c)
                || Character.isSpaceChar(c)
                || c == '\ufeff'
                || c == '\u202a'
                || c == '\0'
                || c == '\u3164'
                || c == '\u2800'
                || c == '\u200c'
                || c == '\u180e';
    }
}
