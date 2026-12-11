package org.flowengine.home.domain.model.home.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 首页面板聚合根（领域模型）。
 *
 * <p>DDD 视角：首页面板是用户偏好的入口布局，独立聚合，不与其他聚合产生强引用关系。
 * 本聚合根是基础设施层 {@code FeHomePanelPO} 的领域对应物，
 * 字段结构与 PO 完全对齐，由 {@code HomePanelRepositoryImpl} 负责互相转换。
 * 领域层不依赖任何 MyBatis/MySQL 注解，保证可在测试中以纯 POJO 形态装配。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HomePanel {

    /** 主键，新建时为 null，由持久化层回填 */
    private Long id;

    /** 面板编码，全局唯一 */
    private String panelCode;

    /** 面板名称 */
    private String panelName;

    /** 面板配置 JSON 字符串 */
    private String panelConfig;

    /** 是否默认面板：1=默认 0=非默认 */
    private String isDefault;

    /** 所属用户 ID；空串视为全局默认面板 */
    private String userId;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除标志（0=正常 1=删除） */
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;

    /**
     * 是否默认面板。
     *
     * @return true=默认
     */
    public boolean isDefaultPanel() {
        return "1".equals(isDefault);
    }

    // 20261212-chenweihua 创建缺省与更新补丁收进聚合根，落库/缓存编排留应用层；
    // now 由调用方传入，保证创建与更新共用同一时间戳（存量行为）
    public static HomePanel initForCreate(String panelCode, String panelName, String panelConfig,
                                          boolean isDefault, String userId, LocalDateTime now) {
        return HomePanel.builder()
                .panelCode(panelCode)
                .panelName(panelName)
                .panelConfig(panelConfig)
                .isDefault(isDefault ? "1" : "0")
                .userId(userId)
                .delFlag("0")
                .createBy(userId)
                .createTime(now)
                .updateBy(userId)
                .updateTime(now)
                .tenantCode("")
                .build();
    }

    /** 更新覆盖名称/配置（null 同样覆盖，沿用存量口径）；默认标记只升不降；写的是 patch 新值而非旧值 */
    public void applyUpdate(String panelName, String panelConfig, boolean isDefault,
                            String updateBy, LocalDateTime now) {
        this.panelName = panelName;
        this.panelConfig = panelConfig;
        if (isDefault) {
            this.isDefault = "1";
        }
        this.updateBy = updateBy;
        this.updateTime = now;
    }
}
