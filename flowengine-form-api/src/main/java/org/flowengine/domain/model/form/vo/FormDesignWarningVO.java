package org.flowengine.domain.model.form.vo;

import java.util.Objects;

/**
 * 20260328-陈伟华-表单设计预警值对象
 * 迁移自 jeespring-formdesign/FormDesignWarning.java
 */
public class FormDesignWarningVO {

    /** 预警ID */
    private String id;

    /** 表单设计ID */
    private String formDesignId;

    /** 名称 */
    private String name;

    /** 最小值 */
    private String minNum;

    /** 最大值 */
    private String maxNum;

    /** 人员名称 */
    private String userName;

    /** 人员列表 */
    private String userList;

    /** 颜色 */
    private String color;

    public FormDesignWarningVO() {
    }

    public FormDesignWarningVO(String id, String formDesignId, String name, String minNum,
                               String maxNum, String userName, String userList, String color) {
        this.id = id;
        this.formDesignId = formDesignId;
        this.name = name;
        this.minNum = minNum;
        this.maxNum = maxNum;
        this.userName = userName;
        this.userList = userList;
        this.color = color;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getFormDesignId() {
        return formDesignId;
    }

    public void setFormDesignId(String formDesignId) {
        this.formDesignId = formDesignId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getMinNum() {
        return minNum;
    }

    public void setMinNum(String minNum) {
        this.minNum = minNum;
    }

    public String getMaxNum() {
        return maxNum;
    }

    public void setMaxNum(String maxNum) {
        this.maxNum = maxNum;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserList() {
        return userList;
    }

    public void setUserList(String userList) {
        this.userList = userList;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    /**
     * 20260328-陈伟华-检查数值是否在预警范围内
     * @param value 要检查的数值
     * @return true 表示在范围内（触发预警）
     */
    public boolean isInWarningRange(Double value) {
        if (value == null) {
            return false;
        }
        double min = minNum != null ? Double.parseDouble(minNum) : Double.MIN_VALUE;
        double max = maxNum != null ? Double.parseDouble(maxNum) : Double.MAX_VALUE;
        return value >= min && value <= max;
    }

    /**
     * 20260328-陈伟华-检查数值是否在预警范围内（字符串版本）
     */
    public boolean isInWarningRange(String valueStr) {
        if (valueStr == null || valueStr.isEmpty()) {
            return false;
        }
        try {
            Double value = Double.parseDouble(valueStr);
            return isInWarningRange(value);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FormDesignWarningVO that = (FormDesignWarningVO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "FormDesignWarningVO{" +
                "id='" + id + '\'' +
                ", formDesignId='" + formDesignId + '\'' +
                ", name='" + name + '\'' +
                ", minNum='" + minNum + '\'' +
                ", maxNum='" + maxNum + '\'' +
                ", userName='" + userName + '\'' +
                ", userList='" + userList + '\'' +
                ", color='" + color + '\'' +
                '}';
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String id;
        private String formDesignId;
        private String name;
        private String minNum;
        private String maxNum;
        private String userName;
        private String userList;
        private String color;

        public Builder id(String id) {
            this.id = id;
            return this;
        }

        public Builder formDesignId(String formDesignId) {
            this.formDesignId = formDesignId;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder minNum(String minNum) {
            this.minNum = minNum;
            return this;
        }

        public Builder maxNum(String maxNum) {
            this.maxNum = maxNum;
            return this;
        }

        public Builder userName(String userName) {
            this.userName = userName;
            return this;
        }

        public Builder userList(String userList) {
            this.userList = userList;
            return this;
        }

        public Builder color(String color) {
            this.color = color;
            return this;
        }

        public FormDesignWarningVO build() {
            return new FormDesignWarningVO(id, formDesignId, name, minNum, maxNum, userName, userList, color);
        }
    }
}
