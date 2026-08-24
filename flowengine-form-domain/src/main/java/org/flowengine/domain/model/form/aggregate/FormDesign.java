package org.flowengine.domain.model.form.aggregate;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-表单设计聚合根
 * 迁移自 jeespring-formdesign/FormDesign.java
 * 
 * 表单设计实体，包含表单的基本信息、配置、报表、预警等功能
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FormDesign {

    /**
     * 20260405-表单生命周期状态枚举
     * 草稿(DRAFT) -> 待发布(PENDING) -> 已发布(PUBLISHED) -> 已下线(DEPRECATED)
     */
    public enum Status {
        DRAFT(0, "草稿"),
        PENDING(1, "待发布"),
        PUBLISHED(2, "已发布"),
        DEPRECATED(3, "已下线");

        private final int code;
        private final String desc;

        Status(int code, String desc) {
            this.code = code;
            this.desc = desc;
        }

        public int getCode() {
            return code;
        }

        public String getDesc() {
            return desc;
        }

        public static Status fromCode(int code) {
            for (Status status : values()) {
                if (status.code == code) {
                    return status;
                }
            }
            return DRAFT;
        }
    }

    /** 表单ID */
    private Integer formId;

    /** 表单名称 */
    private String formName;

    /** 内部分类 */
    private String formGroup;

    /** 内部分类名称 */
    private String formGroupName;

    /** 上架市场 */
    private String shelvesMarket;

    /** 市场分类 */
    private String marketGroup;

    /** 定价 */
    private String pricing;

    /** 定价时长 */
    private String pricingTime;

    /** 可试用天数 */
    private Integer canTry;

    /** 表单版本号 */
    private Integer formVersion;

    /** 行业 */
    private String industry;

    /** 类型 */
    private String type;

    /** 预览图 */
    private String preview;

    /** 封面图 */
    private String cover;

    /** 说明介绍 */
    private String introduce;

    /** 小编推荐 */
    private String recommend;

    /** 精品表单 */
    private String boutique;

    /** 行业精选 */
    private String selected;

    /** 使用最多 */
    private String useMost;

    /** 最新上架 */
    private String justIn;

    /** 安装次数 */
    private Integer installnum;

    /** 表单描述 */
    private String description;

    /** 市场配置相关ID */
    private String marketId;

    /** 菜单类型ID */
    private String menuTypeId;

    /** 菜单ID */
    private String menuId;

    /** 创建用户名称 */
    private String createUserName;

    /** 创建用户头像 */
    private String photo;

    /** 数据周期 */
    private String dataPeriod;

    /** 值类型 */
    private String valueType;

    /** 正反向 */
    private String straight;

    /** 第一字段 */
    private String oneField;

    /** 第一单位 */
    private String oneUnit;

    /** 预警字段 */
    private String warningField;

    /** 预警设置 */
    private String warning;

    /** 变化趋势 */
    private String trend;

    /** 统计周期 */
    private String statPeriod;

    /** 组成分析 */
    private String compose;

    /** 启动开关 */
    private Integer startSwitch;

    /** 组成分析类型 */
    private Integer composeType;

    /** 组成分析自定数据 */
    private String specifyData;

    /** 关联指标 */
    private String relevance;

    /** 个人分析 */
    private String personalAnalysis;

    /** 部门分析 */
    private String deptAnalysis;

    /** 单位分析 */
    private String composeUnit;

    /** 标签 */
    private String label;

    /** 亮灯预警设置 */
    private String lightWarningSetting;

    /** 明细数据字段 */
    private String detailedDataFields;

    /** 导出明细数据 */
    private String exportDetailedData;

    /** 关联流程 */
    private String relatedProcess;

    /** 人员效率分析 */
    private String userEfficiencyAnalysis;

    /** 办件分析 */
    private String documentsAnalysis;

    /** 第一字段名称 */
    private String oneFieldName;

    /** 仪表盘数据最大值 */
    private Integer dashboardDataMax;

    /** 预警风险提示 */
    private String riskWarning;

    /** 连续预警周期 */
    private Long warningCycle;

    /** 仪表盘月度累计 */
    private Integer monthlyCumulative;

    /** 仪表盘年度累计 */
    private Integer annualCumulative;

    /** 选择的部门列表 */
    private String selectDeptList;

    /** 选择的部门名称 */
    private String deptName;

    /** 用户列表 */
    private String userList;

    /** 部门列表 */
    private String deptList;

    /** 角色列表 */
    private String roleList;

    /** 提示文本 */
    private String firstPrompt;
    private String warningPrompt;
    private String relatedPrompt;
    private String personPrompt;
    private String unitPrompt;
    private String trendPrompt;
    private String documentsPrompt;

    /** 导出用户列表 */
    private String exportUserList;
    private String exportUserName;

    /** 是否关注 */
    private Boolean ifFollowWithInterest;

    /** 责任人 */
    private String personResponsible;
    private String personResponsibleName;

    /** 责任部门 */
    private String responsibleDepartment;
    private String responsibleDepartmentName;

    /** 达标值 */
    private Integer complianceValue;
    private String percentageComplianceValue;

    /** 累计/当期/同比/环比 */
    private String leiJi;
    private String dangQI;
    private String tongBi;
    private String huanBi;

    /** 是否有关联指标 */
    private Boolean hasChild;

    /** 详情可显示区域 */
    private String onlinFromDisplayArea;

    /** 详情可编辑区域 */
    private String onlinFromUpdateArea;

    /** 固定列宽 */
    private String onlinFromFixedColumnWidth;

    /** 固定列宽开关 */
    private Integer switchAll;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志 */
    private Integer delFlag;

    /** 表单状态：0-草稿(DRAFT), 1-待发布(PENDING), 2-已发布(PUBLISHED), 3-已下线(DEPRECATED) */
    private Integer status;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 发布人ID */
    private String publishBy;

    /** 发布人名称 */
    private String publishByName;

    /** 备注 */
    private String remark;

    /**
     * 20260328-陈伟华-创建新的表单设计
     */
    public static FormDesign create(String formName, String formGroup, String description) {
        return FormDesign.builder()
                .formName(formName)
                .formGroup(formGroup)
                .description(description)
                .formVersion(1)
                .delFlag(0)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 20260328-陈伟华-更新表单基本信息
     */
    public void updateBasicInfo(String formName, String formGroup, String description) {
        if (formName != null) {
            this.formName = formName;
        }
        if (formGroup != null) {
            this.formGroup = formGroup;
        }
        if (description != null) {
            this.description = description;
        }
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260328-陈伟华-递增版本号
     */
    public void incrementVersion() {
        if (this.formVersion == null) {
            this.formVersion = 1;
        } else {
            this.formVersion++;
        }
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260328-陈伟华-检查是否可以删除
     */
    public boolean canDelete() {
        return this.delFlag == null || this.delFlag == 0;
    }

    /**
     * 20260328-陈伟华-标记删除
     */
    public void markDeleted() {
        this.delFlag = 1;
        this.updateTime = LocalDateTime.now();
    }

    // ==================== 生命周期方法 ====================

    /**
     * 20260405-检查是否可以发布
     * 条件：状态为草稿(DRAFT)或已下线(DEPRECATED)状态
     */
    public boolean canPublish() {
        if (this.status == null) {
            return true;
        }
        return this.status == Status.DRAFT.getCode() || this.status == Status.DEPRECATED.getCode();
    }

    /**
     * 20260405-发布表单
     * 将状态设置为已发布(PUBLISHED)，记录发布时间和发布人
     */
    public void publish(String publishBy, String publishByName) {
        if (!canPublish()) {
            String msg = "当前状态[" + Status.fromCode(this.status).getDesc() + "]不允许发布";
            throw new IllegalStateException(msg);
        }
        this.status = Status.PUBLISHED.getCode();
        this.publishTime = LocalDateTime.now();
        this.publishBy = publishBy;
        this.publishByName = publishByName;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260405-检查是否可以下线
     * 条件：状态为已发布(PUBLISHED)
     */
    public boolean canUndeploy() {
        return this.status != null && this.status == Status.PUBLISHED.getCode();
    }

    /**
     * 20260405-下线表单
     * 将状态设置为已下线(DEPRECATED)
     */
    public void undeploy() {
        if (!canUndeploy()) {
            String msg = "当前状态[" + Status.fromCode(this.status).getDesc() + "]不允许下线";
            throw new IllegalStateException(msg);
        }
        this.status = Status.DEPRECATED.getCode();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 20260405-获取当前状态枚举
     */
    public Status getStatusEnum() {
        return status != null ? Status.fromCode(status) : Status.DRAFT;
    }
}
