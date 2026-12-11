package org.flowengine.domain.model.form.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.domain.model.form.value.FormStatus;

import java.time.LocalDateTime;

/**
 * 表单设计聚合根
 *
 * 作为 DDD 聚合根存在，封装表单设计相关的业务行为
 * 字段与持久化对象 FormDesignPO 保持一致，便于仓储层互转
 *
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormDesign {

    private Integer formId;

    private String formName;

    private String formGroup;

    private String formGroupName;

    private String shelvesMarket;

    private String marketGroup;

    private String pricing;

    private String pricingTime;

    private Integer canTry;

    private Integer formVersion;

    private String industry;

    private String type;

    private String preview;

    private String cover;

    private String introduce;

    private String recommend;

    private String boutique;

    private String selected;

    private String useMost;

    private String justIn;

    private Integer installnum;

    private String description;

    private String marketId;

    private String menuTypeId;

    private String menuId;

    private String createUserName;

    private String photo;

    private String dataPeriod;

    private String valueType;

    private String straight;

    private String oneField;

    private String oneUnit;

    private String warningField;

    private String warning;

    private String trend;

    private String statPeriod;

    private String compose;

    private Integer startSwitch;

    private Integer composeType;

    private String specifyData;

    private String relevance;

    private String personalAnalysis;

    private String deptAnalysis;

    private String composeUnit;

    private String label;

    private String lightWarningSetting;

    private String detailedDataFields;

    private String exportDetailedData;

    private String relatedProcess;

    private String userEfficiencyAnalysis;

    private String documentsAnalysis;

    private String oneFieldName;

    private Integer dashboardDataMax;

    private String riskWarning;

    private Long warningCycle;

    private Integer monthlyCumulative;

    private Integer annualCumulative;

    private String selectDeptList;

    private String deptName;

    private String userList;

    private String deptList;

    private String roleList;

    private String firstPrompt;

    private String warningPrompt;

    private String relatedPrompt;

    private String personPrompt;

    private String unitPrompt;

    private String trendPrompt;

    private String documentsPrompt;

    private String exportUserList;

    private String exportUserName;

    private Boolean ifFollowWithInterest;

    private String personResponsible;

    private String personResponsibleName;

    private String responsibleDepartment;

    private String responsibleDepartmentName;

    private Integer complianceValue;

    private String percentageComplianceValue;

    private String leiJi;

    private String dangQI;

    private String tongBi;

    private String huanBi;

    private Boolean hasChild;

    private String onlinFromDisplayArea;

    private String onlinFromUpdateArea;

    private String onlinFromFixedColumnWidth;

    private Integer switchAll;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private Integer delFlag;

    private Integer status;

    private LocalDateTime publishTime;

    private String publishBy;

    private String publishByName;

    private String remark;

    // ==================== 业务行为方法 ====================

    /**
     * 工厂方法：创建新表单
     */
    public static FormDesign create(String formName, String formGroup, String description) {
        LocalDateTime now = LocalDateTime.now();
        return FormDesign.builder()
                .formName(formName)
                .formGroup(formGroup)
                .description(description)
                .formVersion(1)
                .status(FormStatus.DRAFT.ordinal())
                .delFlag(0)
                .createTime(now)
                .updateTime(now)
                .build();
    }

    /**
     * 更新基本信息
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
     * 标记删除（逻辑删除）
     */
    public void markDeleted() {
        this.delFlag = 1;
        this.status = FormStatus.DELETED.ordinal();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 增加版本号
     */
    public void incrementVersion() {
        this.formVersion = (this.formVersion == null ? 0 : this.formVersion) + 1;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 发布表单
     */
    public void publish(String userId, String userName) {
        this.status = FormStatus.PUBLISHED.ordinal();
        this.publishBy = userId;
        this.publishByName = userName;
        this.publishTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 下线表单
     */
    public void undeploy() {
        this.status = FormStatus.DISABLED.ordinal();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 获取状态枚举（status 字段是 Integer，转换为 FormStatus）
     */
    public FormStatus getStatusEnum() {
        return FormStatus.fromInt(this.status);
    }

    /**
     * 是否可以下线
     */
    public boolean canUndeploy() {
        FormStatus s = getStatusEnum();
        return s == FormStatus.PUBLISHED || s == FormStatus.DISABLED;
    }

    /**
     * 是否可以发布（仅草稿可发布）
     */
    public boolean canPublish() {
        return getStatusEnum() == FormStatus.DRAFT;
    }

    // 20261212-chenweihua 发布/下线准入与版本口径收进实体：拒绝文案含状态描述，前端按文案提示，逐字保持
    /**
     * 发布准入：非草稿拒绝，文案含当前状态描述。
     */
    public void requirePublishable() {
        if (!canPublish()) {
            throw new IllegalStateException("当前状态[" + getStatusEnum().getDesc() + "]不允许发布");
        }
    }

    /**
     * 下线准入：仅已发布/已禁用可下线（已禁用允许重复下线），文案含当前状态描述。
     */
    public void requireUndeployable() {
        if (!canUndeploy()) {
            throw new IllegalStateException("当前状态[" + getStatusEnum().getDesc() + "]不允许下线");
        }
    }

    /**
     * 版本只升不降：当前未写过版本或新版本更大才抬升，保存旧版本内容不得把表单版本拉回去。
     */
    public void advanceVersionTo(Integer version) {
        if (this.formVersion == null || version > this.formVersion) {
            this.formVersion = version;
        }
    }

    /**
     * 建表钩子用的最新版本：未写过版本按 1 处理（与首版内容缺省口径一致）。
     */
    public Integer resolveLatestVersion() {
        return this.formVersion == null ? 1 : this.formVersion;
    }

    /**
     * 市场五属性一起写：新增与更新两条路径原先各写一遍，收成单一写入口，避免漏写其中一个。
     */
    public void applyMarketAttributes(String recommend, String boutique, String selected, String useMost, String justIn) {
        this.recommend = recommend;
        this.boutique = boutique;
        this.selected = selected;
        this.useMost = useMost;
        this.justIn = justIn;
    }
}