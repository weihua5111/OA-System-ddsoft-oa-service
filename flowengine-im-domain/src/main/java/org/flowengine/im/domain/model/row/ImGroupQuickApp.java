package org.flowengine.im.domain.model.row;

/**
 * 群组快速应用行结构契约（第二十波 im9 R6-9 端口化）。
 *
 * <p>应用层与基础设施层之间的行结构契约；{@code ImGroupQuickAppPO} 实现本接口，
 * 字段与 MyBatis 映射保持不变（与 {@code ImSession} 等第十四批行接口同口径）。
 * 方法集只取 {@code ImGroupQuickAppService} 实际调用到的读写入口：
 * {@code getIsEnabled} 保持 PO 手写的 int 口径（1 启用 / 0 禁用），
 * {@code setIsEnabled} 镜像 PO 的 int / Boolean 两个重载，
 * 应用层两处调用的重载决议在改接前后逐字一致。</p>
 */
public interface ImGroupQuickApp {

    Long getId();

    String getGroupId();

    void setGroupId(String value);

    String getQuickAppId();

    void setQuickAppId(String value);

    String getAppName();

    void setAppName(String value);

    String getAppIcon();

    void setAppIcon(String value);

    String getAppUrl();

    void setAppUrl(String value);

    String getAppType();

    void setAppType(String value);

    String getAppConfig();

    void setAppConfig(String value);

    Integer getDisplayOrder();

    void setDisplayOrder(int value);

    int getIsEnabled();

    /** PO 手写的 int 写入口（1 启用 / 0 禁用），与 Boolean 重载并存、决议不变。 */
    void setIsEnabled(int value);

    void setIsEnabled(Boolean value);

    String getCreateBy();

    void setCreateBy(String value);

    String getUpdateBy();

    void setUpdateBy(String value);
}
