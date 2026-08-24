package org.flowengine.notice.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统通知模块配置
 * type: 1模块分类 2功能分类
 * status: 0开启 1关闭
 * packupMode: 1独立显示 2收进系统
 * displayMode: 1数标 2点标
 * optionType: 1PC 2APP
 */
@Data
@Accessors(chain = true)
@TableName("fe_oa_notice_module")
public class SysNoticeModule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String code;
    private String name;
    private String type;
    private Integer sortNo;
    private String status;
    private String packupMode;
    private String displayMode;
    private String ring;
    private String optionType;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;

    // --- 非持久化字段 ---
    private Long count;  // 未读数统计用

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public SysNoticeModule setCode(String code) {
        this.code = code;
        return this;
    }

    public SysNoticeModule setName(String name) {
        this.name = name;
        return this;
    }

    public SysNoticeModule setType(String type) {
        this.type = type;
        return this;
    }

    public SysNoticeModule setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
        return this;
    }

    public SysNoticeModule setStatus(String status) {
        this.status = status;
        return this;
    }

    public SysNoticeModule setPackupMode(String packupMode) {
        this.packupMode = packupMode;
        return this;
    }

    public SysNoticeModule setDisplayMode(String displayMode) {
        this.displayMode = displayMode;
        return this;
    }

    public SysNoticeModule setRing(String ring) {
        this.ring = ring;
        return this;
    }

    public SysNoticeModule setOptionType(String optionType) {
        this.optionType = optionType;
        return this;
    }
}
