package org.flowengine.community.domain.model.community.aggregate;

import java.util.Objects;

/**
 * 问卷选项聚合根
 * <p>
 * 问卷选项是问卷模块的聚合根，包含选项的完整业务逻辑。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class QsOption {

    private Long id;
    private Long questionId;
    private String optionContent;
    private Integer selectCount;
    private Integer sort;
    private String createBy;
    private String updateBy;
    private String delFlag;
    private String tenantCode;

    public QsOption() {
    }

    public QsOption(Long id) {
        this.id = Objects.requireNonNull(id, "选项ID不能为空");
    }

    public static QsOption create(Long questionId, String optionContent, Integer sort) {
        QsOption option = new QsOption();
        option.questionId = questionId;
        option.optionContent = optionContent;
        option.sort = sort;
        option.selectCount = 0;
        return option;
    }

    public void incrementSelect() {
        if (this.selectCount == null) {
            this.selectCount = 0;
        }
        this.selectCount++;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getQuestionId() { return questionId; }
    public void setQuestionId(Long questionId) { this.questionId = questionId; }
    public String getOptionContent() { return optionContent; }
    public void setOptionContent(String optionContent) { this.optionContent = optionContent; }
    public Integer getSelectCount() { return selectCount; }
    public void setSelectCount(Integer selectCount) { this.selectCount = selectCount; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }
}
