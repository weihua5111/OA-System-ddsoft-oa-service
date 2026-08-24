package org.flowengine.common.core.constant;

/**
 * System-level constants
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class SystemConstants {
    /** Normal status (enabled) */
    public static final String NORMAL = "0";
    /** Disabled status */
    public static final String DISABLE = "1";
    /** Super admin user ID */
    public static final Long SUPER_ADMIN_ID = 1L;
    /** Yes flag */
    public static final String YES = "Y";
    /** Menu type: directory */
    public static final String TYPE_DIR = "M";
    /** Menu type: menu */
    public static final String TYPE_MENU = "C";
    /** Menu type: button */
    public static final String TYPE_BUTTON = "F";
    /** Layout route view */
    public static final String LAYOUT = "Layout";
    /** Inner link (external URL) */
    public static final String INNER_LINK = "InnerLink";
    /** Parent view route */
    public static final String PARENT_VIEW = "ParentView";
    /** No frame (not iframe) */
    public static final String NO_FRAME = "0";
    /** Frame enabled */
    public static final String YES_FRAME = "1";
    /** Root department ancestors */
    public static final String ROOT_DEPT_ANCESTORS = "0";
    /** Default department ID */
    public static final Long DEFAULT_DEPT_ID = 100L;
    /** Properties to exclude from serialization */
    public static final String[] EXCLUDE_PROPERTIES = new String[]{"password", "salt", "token"};
}
