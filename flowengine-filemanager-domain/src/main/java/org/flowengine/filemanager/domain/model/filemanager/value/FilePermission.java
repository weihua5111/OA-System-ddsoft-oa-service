package org.flowengine.filemanager.domain.model.filemanager.value;

import lombok.Getter;

/**
 *
 * 定义文件操作的各种权限类型
 * 值对象是不可变的，只能通过工厂方法创建
 *
 */
@Getter
public enum FilePermission {

    // ==================== 基础权限 ====================

    /** 读取权限 */
    READ("read", "读取", 1),

    /** 下载权限 */
    DOWNLOAD("download", "下载", 2),

    /** 编辑权限 */
    EDIT("edit", "编辑", 3),

    /** 删除权限 */
    DELETE("delete", "删除", 4),

    /** 创建权限 */
    CREATE("create", "创建", 5),

    /**
     * 所有者权限。
     * level 同时是掩码位移位（1&lt;&lt;level），必须落在 int 的 0..31 位内且互不撞位：
     * 基础权限占 1..6（LOGGER=6），OWNER 取 7，仍是最高级别。
     * 旧值 99 会被 Java 位移按 mod 32 折叠成 1&lt;&lt;3，与 EDIT(level=3) 撞位。
     */
    OWNER("owner", "所有者", 7),

    /** 日志读取权限 */
    LOGGER("logger", "日志读取", 6);

    /** 权限编码 */
    private final String code;

    /** 权限名称 */
    private final String name;

    /** 权限级别 */
    private final int level;

    FilePermission(String code, String name, int level) {
        this.code = code;
        this.name = name;
        this.level = level;
    }

    /**
     *
     * @param code 权限编码
     * @return 对应的枚举值，如果未找到则返回null
     */
    public static FilePermission fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (FilePermission permission : values()) {
            if (permission.code.equals(code)) {
                return permission;
            }
        }
        return null;
    }

    /**
     *
     * @param flag 权限标志（0-无, 1-有）
     * @return true 表示有权限
     */
    public static boolean hasPermission(String flag) {
        return "1".equals(flag);
    }

    /**
     *
     * @param ownerFlag 所有者标志
     * @return true 表示是所有者
     */
    public static boolean isOwner(String ownerFlag) {
        return hasPermission(ownerFlag);
    }

    /**
     *
     * @param readFlag 读取标志
     * @return true 表示可读取
     */
    public static boolean canRead(String readFlag) {
        return hasPermission(readFlag);
    }

    /**
     *
     * @param downFlag 下载标志
     * @return true 表示可下载
     */
    public static boolean canDownload(String downFlag) {
        return hasPermission(downFlag);
    }

    /**
     *
     * @param editFlag 编辑标志
     * @return true 表示可编辑
     */
    public static boolean canEdit(String editFlag) {
        return hasPermission(editFlag);
    }

    /**
     *
     * @param delFlag 删除标志
     * @return true 表示可删除
     */
    public static boolean canDelete(String delFlag) {
        return hasPermission(delFlag);
    }

    /**
     *
     * @param createFlag 创建标志
     * @return true 表示可创建
     */
    public static boolean canCreate(String createFlag) {
        return hasPermission(createFlag);
    }

    /**
     *
     * @param loggerFlag 日志标志
     * @return true 表示可读取日志
     */
    public static boolean canReadLogger(String loggerFlag) {
        return hasPermission(loggerFlag);
    }

    /**
     * 按具体权限判定级别是否足够。
     * flag 是单个权限的 0/1 标志（见 {@link #getDefaultFlags(boolean)} 的逐位口径），
     * 必须指明是哪个权限，否则无法区分「有读取权」和「有删除权」。
     *
     * @param permission 具体权限（null 视为无权限）
     * @param flag 该权限的标志（0-无, 1-有）
     * @param requiredLevel 所需级别
     * @return true 表示该权限存在且级别足够
     */
    public static boolean hasLevel(FilePermission permission, String flag, int requiredLevel) {
        if (permission == null || !hasPermission(flag)) {
            return false;
        }
        return permission.level >= requiredLevel;
    }

    /**
     *
     * @param readFlag 读取标志
     * @param downFlag 下载标志
     * @param editFlag 编辑标志
     * @param delFlag 删除标志
     * @param createFlag 创建标志
     * @param ownerFlag 所有者标志
     * @return 权限掩码
     */
    public static int getPermissionMask(String readFlag, String downFlag, String editFlag,
                                        String delFlag, String createFlag, String ownerFlag) {
        int mask = 0;
        if (hasPermission(readFlag)) mask |= 1 << READ.level;
        if (hasPermission(downFlag)) mask |= 1 << DOWNLOAD.level;
        if (hasPermission(editFlag)) mask |= 1 << EDIT.level;
        if (hasPermission(delFlag)) mask |= 1 << DELETE.level;
        if (hasPermission(createFlag)) mask |= 1 << CREATE.level;
        if (hasPermission(ownerFlag)) mask |= 1 << OWNER.level;
        return mask;
    }

    /**
     *
     * @param readFlag 读取标志
     * @param downFlag 下载标志
     * @param editFlag 编辑标志
     * @param delFlag 删除标志
     * @param createFlag 创建标志
     * @return true 表示具有所有权限
     */
    public static boolean hasAllPermissions(String readFlag, String downFlag, String editFlag,
                                            String delFlag, String createFlag) {
        return hasPermission(readFlag)
                && hasPermission(downFlag)
                && hasPermission(editFlag)
                && hasPermission(delFlag)
                && hasPermission(createFlag);
    }

    /**
     *
     * @param isOwner 是否为所有者
     * @return 权限标志数组
     */
    public static String[] getDefaultFlags(boolean isOwner) {
        if (isOwner) {
            return new String[]{"1", "1", "1", "1", "1", "1", "1"};
        }
        return new String[]{"0", "0", "0", "0", "0", "0", "0"};
    }
}
